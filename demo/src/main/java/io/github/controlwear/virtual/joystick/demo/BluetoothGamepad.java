package io.github.controlwear.virtual.joystick.demo;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * This phone as a Bluetooth gamepad of another device, which needs nothing installed.
 * <p>
 * Android keeps a gamepad registered only while its app is in front, so it is opened and closed
 * with the screen. Only {@link #send} and {@link #release} may be called from another thread than
 * the main one, and the listener is called on that one.
 * <p>
 * The permissions are checked before it is opened.
 */
@TargetApi(Build.VERSION_CODES.P)
@SuppressLint("MissingPermission")
class BluetoothGamepad implements GamepadSender.Output {

    interface Listener {
        /** The gamepad is registered, no device is connected to it yet. */
        void onReady();

        void onConnected(String name, String address);

        void onDisconnected();

        /** Nothing more will happen, it is closed. */
        void onFailed(String message);
    }

    /** Between attempts to connect to the chosen device. */
    private static final int RETRY_DELAY = 5000; // in milliseconds

    private final Context context;
    private final BluetoothAdapter adapter;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable retry = this::keepTrying;

    private Session session; // from one opening, null while closed
    private boolean ready; // registered
    private String chosen; // the address of the device to connect to, or null
    private BluetoothHidDevice hid; // guarded by this, as the following
    private BluetoothDevice host; // the connected device
    private byte[] sent;

    BluetoothGamepad(Context context, BluetoothAdapter adapter, Listener listener) {
        this.context = context;
        this.adapter = adapter;
        this.listener = listener;
    }

    /** @param address of the device to connect to, or null to wait for one */
    void open(String address) {
        close();
        chosen = address;
        session = new Session();
        if (!adapter.getProfileProxy(context, session.service, BluetoothProfile.HID_DEVICE)) {
            fail("This phone cannot be a Bluetooth gamepad");
        }
    }

    void close() {
        handler.removeCallbacks(retry);
        session = null; // what still arrives for it is ignored
        ready = false;
        BluetoothHidDevice closing;
        synchronized (this) {
            if (host != null) {
                write(HidReport.released());
                hid.disconnect(host);
            }
            closing = hid;
            hid = null;
            host = null;
        }
        if (closing != null) {
            closing.unregisterApp();
            adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, closing);
        }
    }

    boolean isReady() {
        return ready;
    }

    /** What other devices see this phone as. */
    String ownName() {
        return adapter.getName();
    }

    List<BluetoothDevice> pairedDevices() {
        return new ArrayList<>(adapter.getBondedDevices());
    }

    static String name(BluetoothDevice device) {
        String name = device.getName();
        return name != null ? name : device.getAddress();
    }

    /** Connects to a paired device, leaving the connected one. */
    void choose(BluetoothDevice device) {
        chosen = device.getAddress();
        if (host == null) {
            connectChosen();
        } else if (!host.equals(device)) {
            hid.disconnect(host); // the chosen one is connected when this one is gone
        }
    }

    @Override
    public synchronized void send(byte[] report) {
        // a thread which is being stopped must not undo what release() did
        if (!Thread.currentThread().isInterrupted()) {
            write(report);
        }
    }

    synchronized void release() {
        write(HidReport.released());
    }

    /** Sends the report if it has changed. */
    private synchronized void write(byte[] report) {
        if (host != null && !Arrays.equals(report, sent)
                && hid.sendReport(host, HidReport.ID, report)) {
            sent = report;
        }
    }

    private void fail(String message) {
        close();
        listener.onFailed(message);
    }

    private void connectChosen() {
        if (!ready || host != null || chosen == null) {
            return;
        }
        BluetoothDevice device = adapter.getRemoteDevice(chosen);
        if (device.getBondState() == BluetoothDevice.BOND_BONDED
                && hid.getConnectionState(device) == BluetoothProfile.STATE_DISCONNECTED) {
            hid.connect(device);
        }
    }

    private void keepTrying() {
        connectChosen();
        handler.removeCallbacks(retry);
        handler.postDelayed(retry, RETRY_DELAY);
    }

    private void connected(BluetoothDevice device) {
        synchronized (this) {
            host = device;
            sent = null; // the new one has not heard anything yet
        }
        chosen = device.getAddress();
        listener.onConnected(name(device), chosen);
    }

    private class Session extends BluetoothHidDevice.Callback {

        final BluetoothProfile.ServiceListener service = new BluetoothProfile.ServiceListener() {
            @Override
            public void onServiceConnected(int profile, BluetoothProfile proxy) {
                if (session != Session.this) {
                    adapter.closeProfileProxy(profile, proxy);
                    return;
                }
                BluetoothHidDevice device = (BluetoothHidDevice) proxy;
                synchronized (BluetoothGamepad.this) {
                    hid = device;
                }
                BluetoothHidDeviceAppSdpSettings settings = new BluetoothHidDeviceAppSdpSettings(
                        "Virtual Joystick", "Virtual gamepad", "Virtual Joystick",
                        BluetoothHidDevice.SUBCLASS2_GAMEPAD, HidReport.DESCRIPTOR);
                if (!device.registerApp(settings, null, null, context.getMainExecutor(),
                        Session.this)) {
                    fail("Bluetooth refused the gamepad, close other gamepad apps and try again");
                }
            }

            @Override
            public void onServiceDisconnected(int profile) {
                if (session == Session.this) {
                    fail("Bluetooth stopped");
                }
            }
        };

        @Override
        public void onAppStatusChanged(BluetoothDevice pluggedDevice, boolean registered) {
            if (session != this) {
                return;
            }
            if (!registered) {
                if (ready) {
                    fail("Bluetooth stopped the gamepad");
                }
                return;
            }
            ready = true;
            List<BluetoothDevice> devices = hid.getConnectedDevices();
            if (!devices.isEmpty()) {
                connected(devices.get(0));
            } else {
                if (chosen == null && pluggedDevice != null) {
                    chosen = pluggedDevice.getAddress();
                }
                listener.onReady();
            }
            if (session == this) {
                keepTrying();
            }
        }

        @Override
        public void onConnectionStateChanged(BluetoothDevice device, int state) {
            if (session != this) {
                return;
            }
            if (state == BluetoothProfile.STATE_CONNECTED) {
                connected(device);
            } else if (state == BluetoothProfile.STATE_DISCONNECTED && device.equals(host)) {
                synchronized (BluetoothGamepad.this) {
                    host = null;
                }
                listener.onDisconnected();
                if (!device.getAddress().equals(chosen)) {
                    connectChosen(); // the one chosen instead
                }
            }
        }

        @Override
        public void onGetReport(BluetoothDevice device, byte type, byte id, int bufferSize) {
            if (session != this) {
                return;
            }
            if (type == BluetoothHidDevice.REPORT_TYPE_INPUT && id == HidReport.ID) {
                hid.replyReport(device, type, id, sent != null ? sent : HidReport.released());
            } else {
                hid.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID);
            }
        }

        @Override
        public void onSetReport(BluetoothDevice device, byte type, byte id, byte[] data) {
            if (session == this) {
                // there is nothing to set, vibration is not part of this gamepad
                hid.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ);
            }
        }
    }
}
