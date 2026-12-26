package io.github.controlwear.virtual.joystick.demo;

/**
 * The time to the PC receiver and back: whether it is high, and the line of the live values
 * showing it.
 */
class LatencyLine {

    /** The last 5 seconds, at two measurements a second. */
    private static final int SAMPLES = 10;

    /** An average from this is high, and stays so until it is below the second. */
    private static final int HIGH = 50, RECOVERED = 40; // in milliseconds

    /** So that one slow measurement right after connecting is not taken as high latency. */
    private static final int MIN_SAMPLES = 3;

    private static final String UNKNOWN = "Ping –";

    /** The last measurements, in milliseconds. */
    static class Recent {
        private final double[] samples;
        private int count, next;

        Recent(int size) {
            samples = new double[size];
        }

        void add(double sample) {
            samples[next] = sample;
            next = (next + 1) % samples.length;
            count = Math.min(count + 1, samples.length);
        }

        void clear() {
            count = 0;
            next = 0;
        }

        int count() {
            return count;
        }

        /** 0 without measurements. */
        double average() {
            double sum = 0;
            for (int i = 0; i < count; i++) {
                sum += samples[i];
            }
            return count == 0 ? 0 : sum / count;
        }

        /** 0 without measurements. */
        double longest() {
            double longest = 0;
            for (int i = 0; i < count; i++) {
                longest = Math.max(longest, samples[i]);
            }
            return longest;
        }
    }

    private final LiveValuesView values;
    private final Recent recent = new Recent(SAMPLES);
    private int player = GamepadSender.NO_ANSWER;
    private boolean on; // the line is switched on
    private boolean available = true; // there is a receiver to measure to
    private boolean high;

    LatencyLine(LiveValuesView values) {
        this.values = values;
    }

    static boolean isHigh(Recent recent, boolean wasHigh) {
        return recent.count() >= MIN_SAMPLES && recent.average() >= (wasHigh ? RECOVERED : HIGH);
    }

    boolean isHigh() {
        return high;
    }

    /** Shows or hides the line, the measuring goes on either way. */
    void setOn(boolean on) {
        this.on = on;
        show(UNKNOWN); // until the next measurement
    }

    /** Without a receiver, as over Bluetooth, the line is hidden. */
    void setAvailable(boolean available) {
        if (available != this.available) {
            this.available = available;
            show(UNKNOWN);
        }
    }

    void setPlayer(int player) {
        this.player = player;
        if (player <= 0) {
            forget();
        }
    }

    void disconnected() {
        setPlayer(GamepadSender.NO_ANSWER);
    }

    private void forget() {
        recent.clear();
        high = false;
        show(UNKNOWN);
    }

    /** @param nanos time there and back, or -1 while there is no answer */
    void add(long nanos) {
        if (nanos < 0) {
            recent.clear();
            high = false;
            // a receiver which gives a player number but no answer is from before this
            show(player > 0 ? "Ping: update the PC receiver" : UNKNOWN);
            return;
        }
        recent.add(nanos / 1e6);
        high = isHigh(recent, high);
        show("Ping " + Math.round(recent.average()) + " ms   max " + Math.round(recent.longest()) + " ms");
    }

    private void show(String text) {
        values.setLatency(on && available ? text : null);
    }
}
