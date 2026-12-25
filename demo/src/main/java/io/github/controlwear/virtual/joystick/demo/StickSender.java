package io.github.controlwear.virtual.joystick.demo;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Sends the state of both joysticks to the receiver over UDP, about 60 times per second.
 * <p>
 * Packet: "VJ1 sequence leftAngle leftStrength rightAngle rightStrength"
 */
class StickSender {

    static final int PORT = 45455;
    private static final int INTERVAL = 16; // in milliseconds

    interface OnErrorListener {
        /** Called from the sending thread. */
        void onError(Exception e);
    }

    private int leftAngle, leftStrength, rightAngle, rightStrength;
    private Thread thread;

    synchronized void setLeft(int angle, int strength) {
        leftAngle = angle;
        leftStrength = strength;
    }

    synchronized void setRight(int angle, int strength) {
        rightAngle = angle;
        rightStrength = strength;
    }

    void start(String host, OnErrorListener listener) {
        stop();
        thread = new Thread(() -> send(host, listener), "stick-sender");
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
            // leave the receiver with both sticks released
            send(socket, address, "VJ1 " + sequence + " 0 0 0 0");
        } catch (IOException e) {
            listener.onError(e);
        }
    }

    private synchronized String packet(long sequence) {
        return String.format(Locale.US, "VJ1 %d %d %d %d %d",
                sequence, leftAngle, leftStrength, rightAngle, rightStrength);
    }

    private static void send(DatagramSocket socket, InetAddress address, String text) throws IOException {
        byte[] data = text.getBytes(StandardCharsets.US_ASCII);
        socket.send(new DatagramPacket(data, data.length, address, PORT));
    }
}
