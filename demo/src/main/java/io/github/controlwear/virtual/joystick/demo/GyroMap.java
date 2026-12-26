package io.github.controlwear.virtual.joystick.demo;

/** What the gyroscope moves: one of the sticks, or a button for each direction. */
class GyroMap {

    enum Target { RIGHT_STICK, LEFT_STICK, BUTTONS }

    /** The directions, the position is the index in {@link #buttons}. */
    static final int LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3;

    /** A button is pressed once the movement reaches this part of the stick. */
    private static final int PRESS = 40; // in percent

    /** Lower than for pressing, so a movement near the limit does not repeat the button. */
    private static final int RELEASE = 30; // in percent

    Target target = Target.RIGHT_STICK;

    final GamepadSender.Key[] buttons = {GamepadSender.Key.LEFT, GamepadSender.Key.RIGHT,
            GamepadSender.Key.UP, GamepadSender.Key.DOWN};

    private final boolean[] held = new boolean[4];

    /** Passes a position of the aim stick, from -100 to 100, to what it is mapped to. */
    void apply(int x, int y, GamepadSender sender) {
        int keys = keys(x, y);
        if (target == Target.RIGHT_STICK) {
            sender.setGyro(0, 0, x, y, 0);
        } else if (target == Target.LEFT_STICK) {
            sender.setGyro(x, y, 0, 0, 0);
        } else {
            sender.setGyro(0, 0, 0, 0, keys);
        }
    }

    /** The buttons held by this movement, as the bits of the packet. */
    int keys(int x, int y) {
        int[] amounts = {-x, x, y, -y};
        int keys = 0;
        for (int i = 0; i < held.length; i++) {
            held[i] = amounts[i] >= (held[i] ? RELEASE : PRESS);
            if (held[i]) {
                keys |= 1 << buttons[i].ordinal();
            }
        }
        return keys;
    }
}
