package io.github.controlwear.virtual.joystick.demo;

import android.os.SystemClock;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Sends the state of the joysticks and buttons to the receiver about 60 times per second, over UDP
 * on Wi-Fi, or over TCP through a USB cable. The receiver answers with the vibration asked by the
 * game. Over Bluetooth there is no receiver, the state goes to an {@link Output} as a
 * {@link HidReport}.
 * <p>
 * Over USB, "adb reverse" (run by the receiver) takes the connection from the phone to the PC, and
 * every message ends with a new line.
 * <p>
 * Packet sent: "VJ3 sequence leftAngle leftStrength rightAngle rightStrength buttons
 * leftTrigger rightTrigger id", the triggers being the analog part, from 0 to 255, and the id
 * telling the receiver which phone this is, so that it gets the same player back
 * <p>
 * Packets received, repeated while the receiver is running: "VJR largeMotor smallMotor", and
 * "VJP player" with 1 to 4, or 0 when all the players are taken
 * <p>
 * To measure the latency, "VJQ time" is also sent twice a second, and the receiver answers "VJA
 * time" at once. Older receivers ignore it.
 */
class GamepadSender {

    static final int PORT = 45455;
    /** Instead of a player number, when the receiver does not answer. */
    static final int NO_ANSWER = -1;
    private static final int INTERVAL = 16; // in milliseconds

    /** The vibration stops if the receiver is silent for this long. */
    private static final int VIBRATION_TIMEOUT = 400; // in milliseconds

    /** Over USB, the wait before looking for the receiver again. */
    private static final int RETRY_DELAY = 500; // in milliseconds

    /** Between two measurements of the latency. */
    private static final int PING_INTERVAL = 500; // in milliseconds

    /** Without an answer for this long, the latency is unknown. */
    private static final int PING_TIMEOUT = 2000; // in milliseconds

    /** A tap is reported for at least this long, so it is not lost between two packets. */
    private static final int MIN_PRESS = 50; // in milliseconds

    /** The position in this list is the bit in the packet, the receiver uses the same order. */
    enum Key { A, B, X, Y, LB, RB, LT, RT, BACK, START, UP, DOWN, LEFT, RIGHT, L3, R3 }

    interface Listener {
        /** Called from the sending thread. */
        void onError(Exception e);

        /** Called from a background thread, with motor speeds from 0 to 255. */
        void onVibration(int largeMotor, int smallMotor);

        /**
         * Called from a background thread when the answer changes: 1 to 4, 0 when all the players
         * are taken, or {@link #NO_ANSWER}.
         */
        void onPlayer(int player);

        /**
         * Called from a background thread with each measurement of the latency, the time there
         * and back in nanoseconds, or -1 while there is no answer.
         */
        void onLatency(long nanos);
    }

    /** Where the reports go over Bluetooth. */
    interface Output {
        /** Called from the sending thread, also when nothing has changed. */
        void send(byte[] report);
    }

    /** Reads what the receiver says, used by one thread only. */
    private class Replies {
        private final Listener listener;
        private int player = NO_ANSWER;

        Replies(Listener listener) {
            this.listener = listener;
        }

        /** Returns false if the message is not from a receiver. */
        boolean read(String message) {
            String[] parts = message.split(" ");
            try {
                if (parts.length == 3 && parts[0].equals("VJR")) {
                    listener.onVibration(motorSpeed(parts[1]), motorSpeed(parts[2]));
                    return true;
                }
                if (parts.length == 2 && parts[0].equals("VJP")) {
                    setPlayer(Integer.parseInt(parts[1]));
                    return true;
                }
                if (parts.length == 2 && parts[0].equals("VJA")) {
                    long nanos = SystemClock.elapsedRealtimeNanos() - Long.parseLong(parts[1]);
                    lastAnswer = SystemClock.uptimeMillis();
                    listener.onLatency(Math.max(0, nanos));
                    return true;
                }
            } catch (NumberFormatException e) {
                // not from our receiver
            }
            return false;
        }

        void silent() {
            listener.onVibration(0, 0);
            setPlayer(NO_ANSWER);
        }

        private void setPlayer(int number) {
            if (number != player) {
                player = number;
                listener.onPlayer(number);
            }
        }
    }

    private final String id;
    private int leftAngle, leftStrength, rightAngle, rightStrength;
    private int heldKeys;
    private int tilt; // steering from the sensor, -100 to 100
    private int leftTrigger, rightTrigger; // from the sensor, the LT and RT keys come on top
    // from the gyroscope, added to the sticks and buttons
    private int gyroLeftX, gyroLeftY, gyroRightX, gyroRightY, gyroKeys;
    private final long[] reportUntil = new long[Key.values().length];
    private Thread thread;
    private volatile long lastAnswer; // to a measurement, or when they started
    private volatile long lastPing;

    /** @param id letters and digits, up to 32, which stay the same for this phone */
    GamepadSender(String id) {
        this.id = id;
    }

    synchronized void setLeft(int angle, int strength) {
        leftAngle = angle;
        leftStrength = strength;
    }

    synchronized void setRight(int angle, int strength) {
        rightAngle = angle;
        rightStrength = strength;
    }

    synchronized void setTilt(int percent) {
        tilt = percent;
    }

    synchronized void setTriggers(int left, int right) {
        leftTrigger = left;
        rightTrigger = right;
    }

    /** What the gyroscope moves. Its keys are separate from the held ones, so neither releases the other. */
    synchronized void setGyro(int leftX, int leftY, int rightX, int rightY, int keys) {
        gyroLeftX = leftX;
        gyroLeftY = leftY;
        gyroRightX = rightX;
        gyroRightY = rightY;
        for (int i = 0; i < reportUntil.length; i++) {
            if ((keys & ~gyroKeys & 1 << i) != 0) { // just pressed
                reportUntil[i] = SystemClock.uptimeMillis() + MIN_PRESS;
            }
        }
        gyroKeys = keys;
    }

    synchronized void setKey(Key key, boolean down) {
        if (down) {
            heldKeys |= 1 << key.ordinal();
            reportUntil[key.ordinal()] = SystemClock.uptimeMillis() + MIN_PRESS;
        } else {
            heldKeys &= ~(1 << key.ordinal());
        }
    }

    /** The message to send when it is time to measure the latency, otherwise null. */
    private String ping(Listener listener) {
        long now = SystemClock.uptimeMillis();
        if (now - lastPing < PING_INTERVAL) {
            return null;
        }
        lastPing = now;
        if (now - lastAnswer > PING_TIMEOUT) {
            listener.onLatency(-1);
        }
        return "VJQ " + SystemClock.elapsedRealtimeNanos();
    }

    void start(String host, Listener listener) {
        start(() -> send(host, listener));
    }

    void startUsb(Listener listener) {
        start(() -> sendUsb(listener));
    }

    void startBluetooth(Output output) {
        start(() -> {
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    output.send(report());
                    Thread.sleep(INTERVAL);
                }
            } catch (InterruptedException e) {
                // stop() was called
            }
        });
    }

    private void start(Runnable sending) {
        stop();
        lastAnswer = SystemClock.uptimeMillis();
        thread = new Thread(sending, "gamepad-sender");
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
                    String ping = ping(listener);
                    if (ping != null) {
                        send(socket, address, ping);
                    }
                    Thread.sleep(INTERVAL);
                }
            } catch (InterruptedException e) {
                // stop() was called
            }
            // leave the receiver with everything released
            send(socket, address, release(sequence));
        } catch (IOException e) {
            listener.onError(e);
        }
    }

    private void sendUsb(Listener listener) {
        long sequence = 0;
        Replies replies = new Replies(listener);
        try {
            while (!Thread.currentThread().isInterrupted()) {
                try (Socket socket = new Socket()) {
                    // the phone end of "adb reverse"
                    socket.connect(new InetSocketAddress("127.0.0.1", PORT), RETRY_DELAY);
                    socket.setTcpNoDelay(true);
                    InputStream in = socket.getInputStream();
                    OutputStream out = socket.getOutputStream();
                    StringBuilder line = new StringBuilder();
                    long lastReply = SystemClock.uptimeMillis();

                    while (!Thread.currentThread().isInterrupted()) {
                        write(out, packet(sequence++));
                        String ping = ping(listener);
                        if (ping != null) {
                            write(out, ping);
                        }
                        if (readReplies(in, line, replies)) {
                            lastReply = SystemClock.uptimeMillis();
                        }
                        // without a receiver, adb accepts the connection and closes it right away
                        if (SystemClock.uptimeMillis() - lastReply > VIBRATION_TIMEOUT) {
                            replies.silent();
                        }
                        try {
                            long next = SystemClock.uptimeMillis() + INTERVAL;
                            // after a ping, look for the answer often, not to add to its time
                            while (ping != null && SystemClock.uptimeMillis() < next) {
                                Thread.sleep(1);
                                if (readReplies(in, line, replies)) {
                                    lastReply = SystemClock.uptimeMillis();
                                }
                            }
                            Thread.sleep(Math.max(0, next - SystemClock.uptimeMillis()));
                        } catch (InterruptedException e) {
                            // stop() was called, leave the receiver with everything released
                            write(out, release(sequence));
                            return;
                        }
                    }
                } catch (IOException e) {
                    // no cable or no receiver yet, or it went away
                }

                if (!Thread.currentThread().isInterrupted()) {
                    replies.silent();
                }
                try {
                    Thread.sleep(RETRY_DELAY);
                } catch (InterruptedException e) {
                    return;
                }
            }
        } finally {
            listener.onVibration(0, 0);
        }
    }

    /**
     * Reads what has arrived without waiting, the start of an unfinished message stays in line.
     * Returns true if there was a message from the receiver.
     */
    private static boolean readReplies(InputStream in, StringBuilder line, Replies replies)
            throws IOException {
        boolean answered = false;
        while (in.available() > 0) {
            int next = in.read();
            if (next != '\n') {
                line.append((char) next);
                continue;
            }
            answered |= replies.read(line.toString());
            line.setLength(0);
        }
        return answered;
    }

    private static void write(OutputStream out, String text) throws IOException {
        out.write((text + "\n").getBytes(StandardCharsets.US_ASCII));
    }

    private void receive(DatagramSocket socket, InetAddress receiver, Listener listener) {
        DatagramPacket packet = new DatagramPacket(new byte[32], 32);
        Replies replies = new Replies(listener);
        try {
            socket.setSoTimeout(VIBRATION_TIMEOUT);
            while (!socket.isClosed()) {
                packet.setLength(32);
                try {
                    socket.receive(packet);
                } catch (SocketTimeoutException e) {
                    if (!socket.isClosed()) {
                        replies.silent();
                    }
                    continue;
                }
                if (!packet.getAddress().equals(receiver)) {
                    continue;
                }
                replies.read(new String(packet.getData(), 0, packet.getLength(),
                        StandardCharsets.US_ASCII));
            }
        } catch (IOException e) {
            // the socket was closed
        } finally {
            listener.onVibration(0, 0);
        }
    }

    private static int motorSpeed(String text) {
        return Math.max(0, Math.min(255, Integer.parseInt(text)));
    }

    private synchronized String packet(long sequence) {
        int[] left = leftStick();
        int[] right = rightStick();
        return String.format(Locale.US, "VJ3 %d %d %d %d %d %d %d %d %s",
                sequence, left[0], left[1], right[0], right[1], keys(), leftTrigger, rightTrigger, id);
    }

    private synchronized byte[] report() {
        return HidReport.of(leftStick(), rightStick(), keys(), leftTrigger, rightTrigger);
    }

    /** The held keys, and those tapped too shortly to have been sent. */
    private int keys() {
        long now = SystemClock.uptimeMillis();
        int keys = heldKeys | gyroKeys;
        for (int i = 0; i < reportUntil.length; i++) {
            if (now < reportUntil[i]) {
                keys |= 1 << i;
            }
        }
        return keys;
    }

    private int[] leftStick() {
        return addToStick(leftAngle, leftStrength, tilt + gyroLeftX, gyroLeftY);
    }

    private int[] rightStick() {
        return addToStick(rightAngle, rightStrength, gyroRightX, gyroRightY);
    }

    /** Everything released. */
    private String release(long sequence) {
        return "VJ3 " + sequence + " 0 0 0 0 0 0 0 " + id;
    }

    /** Adds a movement of the phone to the position of a stick, returns {angle, strength}. */
    static int[] addToStick(int angle, int strength, int moveX, int moveY) {
        double x = Math.cos(Math.toRadians(angle)) * strength + moveX;
        double y = Math.sin(Math.toRadians(angle)) * strength + moveY;
        x = Math.max(-100, Math.min(100, x));
        y = Math.max(-100, Math.min(100, y));
        int newStrength = (int) Math.min(100, Math.round(Math.hypot(x, y)));
        int newAngle = newStrength == 0 ? 0 : (int) ((Math.round(Math.toDegrees(Math.atan2(y, x))) + 360) % 360);
        return new int[]{newAngle, newStrength};
    }

    private static void send(DatagramSocket socket, InetAddress address, String text) throws IOException {
        byte[] data = text.getBytes(StandardCharsets.US_ASCII);
        socket.send(new DatagramPacket(data, data.length, address, PORT));
    }
}
