package io.github.controlwear.virtual.joystick.demo;

import android.os.SystemClock;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Sends the state of the joysticks and buttons to the receiver over UDP, about 60 times per second.
 * The receiver answers with the vibration asked by the game.
 * <p>
 * Packet sent: "VJ2 sequence leftAngle leftStrength rightAngle rightStrength buttons"
 * <p>
 * Packet received: "VJR largeMotor smallMotor", repeated while the receiver is running
 */
class GamepadSender {

    static final int PORT = 45455;
    private static final int INTERVAL = 16; // in milliseconds

    /** The vibration stops if the receiver is silent for this long. */
    private static final int VIBRATION_TIMEOUT = 400; // in milliseconds

    /** A tap is reported for at least this long, so it is not lost between two packets. */
    private static final int MIN_PRESS = 50; // in milliseconds

    /** The position in this list is the bit in the packet, the receiver uses the same order. */
    enum Key { A, B, X, Y, LB, RB, LT, RT, BACK, START, UP, DOWN, LEFT, RIGHT, L3, R3 }

    interface Listener {
        /** Called from the sending thread. */
        void onError(Exception e);

        /** Called from the receiving thread, with motor speeds from 0 to 255. */
        void onVibration(int largeMotor, int smallMotor);
    }

    private int leftAngle, leftStrength, rightAngle, rightStrength;
    private int heldKeys;
    private final long[] reportUntil = new long[Key.values().length];
    private Thread thread;

    synchronized void setLeft(int angle, int strength) {
        leftAngle = angle;
        leftStrength = strength;
    }

    synchronized void setRight(int angle, int strength) {
        rightAngle = angle;
        rightStrength = strength;
    }

    synchronized void setKey(Key key, boolean down) {
        if (down) {
            heldKeys |= 1 << key.ordinal();
            reportUntil[key.ordinal()] = SystemClock.uptimeMillis() + MIN_PRESS;
        } else {
            heldKeys &= ~(1 << key.ordinal());
        }
    }

    void start(String host, Listener listener) {
        stop();
        thread = new Thread(() -> send(host, listener), "gamepad-sender");
        thread.start();
    }

    void stop() {
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
    }

    private void send(String host, Listener listener) {
        try (DatagramSocket socket = new DatagramSocket()) {
            InetAddress address = InetAddress.getByName(host);
            // ends when the socket is closed, at the end of this block
            new Thread(() -> receive(socket, address, listener), "gamepad-receiver").start();
            long sequence = 0;
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    send(socket, address, packet(sequence++));
                    Thread.sleep(INTERVAL);
                }
            } catch (InterruptedException e) {
                // stop() was called
            }
            // leave the receiver with everything released
            send(socket, address, "VJ2 " + sequence + " 0 0 0 0 0");
        } catch (IOException e) {
            listener.onError(e);
        }
    }

    private static void receive(DatagramSocket socket, InetAddress receiver, Listener listener) {
        DatagramPacket packet = new DatagramPacket(new byte[32], 32);
        try {
            socket.setSoTimeout(VIBRATION_TIMEOUT);
            while (!socket.isClosed()) {
                packet.setLength(32);
                try {
                    socket.receive(packet);
                } catch (SocketTimeoutException e) {
                    listener.onVibration(0, 0);
                    continue;
                }
                if (!packet.getAddress().equals(receiver)) {
                    continue;
                }
                String[] parts = new String(packet.getData(), 0, packet.getLength(),
                        StandardCharsets.US_ASCII).split(" ");
                if (parts.length == 3 && parts[0].equals("VJR")) {
                    listener.onVibration(motorSpeed(parts[1]), motorSpeed(parts[2]));
                }
            }
        } catch (IOException | NumberFormatException e) {
            // the socket was closed, or this is not our receiver
        } finally {
            listener.onVibration(0, 0);
        }
    }

    private static int motorSpeed(String text) {
        return Math.max(0, Math.min(255, Integer.parseInt(text)));
    }

    private synchronized String packet(long sequence) {
        long now = SystemClock.uptimeMillis();
        int keys = heldKeys;
        for (int i = 0; i < reportUntil.length; i++) {
            if (now < reportUntil[i]) {
                keys |= 1 << i;
            }
        }
        return String.format(Locale.US, "VJ2 %d %d %d %d %d %d",
                sequence, leftAngle, leftStrength, rightAngle, rightStrength, keys);
    }

    private static void send(DatagramSocket socket, InetAddress address, String text) throws IOException {
        byte[] data = text.getBytes(StandardCharsets.US_ASCII);
        socket.send(new DatagramPacket(data, data.length, address, PORT));
    }
}
