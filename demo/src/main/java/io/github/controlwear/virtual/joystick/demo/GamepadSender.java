package io.github.controlwear.virtual.joystick.demo;

import android.os.SystemClock;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Sends the state of the joysticks and buttons to the receiver over UDP, about 60 times per second.
 * <p>
 * Packet: "VJ2 sequence leftAngle leftStrength rightAngle rightStrength buttons"
 */
class GamepadSender {

    static final int PORT = 45455;
    private static final int INTERVAL = 16; // in milliseconds

    /** A tap is reported for at least this long, so it is not lost between two packets. */
    private static final int MIN_PRESS = 50; // in milliseconds

    /** The position in this list is the bit in the packet, the receiver uses the same order. */
    enum Key { A, B, X, Y, LB, RB, LT, RT, BACK, START, UP, DOWN, LEFT, RIGHT }

    interface OnErrorListener {
        /** Called from the sending thread. */
        void onError(Exception e);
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

    void start(String host, OnErrorListener listener) {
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

    private void send(String host, OnErrorListener listener) {
        try (DatagramSocket socket = new DatagramSocket()) {
            InetAddress address = InetAddress.getByName(host);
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
