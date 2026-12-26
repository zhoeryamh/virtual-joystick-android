package io.github.controlwear.virtual.joystick.demo;

/**
 * The state of the gamepad as it goes over Bluetooth HID, and its description for the other
 * device.
 * <p>
 * The axes and button numbers are the ones Android reads as a gamepad: the right stick on Z and RZ,
 * the triggers on brake and accelerator, the d-pad as a hat switch.
 */
class HidReport {

    static final int ID = 1;
    static final int SIZE = 9;

    static final byte[] DESCRIPTOR = bytes(
            0x05, 0x01,         // Usage Page (Generic Desktop)
            0x09, 0x05,         // Usage (Game Pad)
            0xA1, 0x01,         // Collection (Application)
            0x85, ID,           //   Report ID
            0x09, 0x30,         //   Usage (X)
            0x09, 0x31,         //   Usage (Y)
            0x09, 0x32,         //   Usage (Z)
            0x09, 0x35,         //   Usage (Rz)
            0x15, 0x81,         //   Logical Minimum (-127)
            0x25, 0x7F,         //   Logical Maximum (127)
            0x75, 0x08,         //   Report Size (8)
            0x95, 0x04,         //   Report Count (4)
            0x81, 0x02,         //   Input (Data, Variable, Absolute)
            0x05, 0x02,         //   Usage Page (Simulation Controls)
            0x09, 0xC5,         //   Usage (Brake), the left trigger
            0x09, 0xC4,         //   Usage (Accelerator), the right trigger
            0x15, 0x00,         //   Logical Minimum (0)
            0x26, 0xFF, 0x00,   //   Logical Maximum (255)
            0x95, 0x02,         //   Report Count (2)
            0x81, 0x02,         //   Input (Data, Variable, Absolute)
            0x05, 0x01,         //   Usage Page (Generic Desktop)
            0x09, 0x39,         //   Usage (Hat switch)
            0x25, 0x07,         //   Logical Maximum (7)
            0x35, 0x00,         //   Physical Minimum (0)
            0x46, 0x3B, 0x01,   //   Physical Maximum (315)
            0x65, 0x14,         //   Unit (degrees)
            0x75, 0x04,         //   Report Size (4)
            0x95, 0x01,         //   Report Count (1)
            0x81, 0x42,         //   Input (Data, Variable, Absolute, Null State)
            0x65, 0x00,         //   Unit (none)
            0x45, 0x00,         //   Physical Maximum (0)
            0x81, 0x03,         //   Input (Constant), the other half of the byte
            0x05, 0x09,         //   Usage Page (Button)
            0x19, 0x01,         //   Usage Minimum (1)
            0x29, 0x0F,         //   Usage Maximum (15)
            0x25, 0x01,         //   Logical Maximum (1)
            0x75, 0x01,         //   Report Size (1)
            0x95, 0x0F,         //   Report Count (15)
            0x81, 0x02,         //   Input (Data, Variable, Absolute)
            0x95, 0x01,         //   Report Count (1)
            0x81, 0x03,         //   Input (Constant)
            0xC0);              // End Collection

    /**
     * The button number, from 0, of each {@link GamepadSender.Key} in its order, or -1 for the
     * directions, which are the hat switch.
     */
    private static final int[] BUTTONS = {0, 1, 3, 4, 6, 7, 8, 9, 10, 11, -1, -1, -1, -1, 13, 14};

    /**
     * The report without its ID, which is given separately when sending.
     *
     * @param left         {angle, strength} of the stick, counter-clockwise from the right, 0 to 100
     * @param keys         a bit for each {@link GamepadSender.Key}
     * @param leftTrigger  the analog part, 0 to 255, the LT key comes on top
     */
    static byte[] of(int[] left, int[] right, int keys, int leftTrigger, int rightTrigger) {
        int buttons = 0;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (BUTTONS[i] >= 0 && held(keys, i)) {
                buttons |= 1 << BUTTONS[i];
            }
        }
        return bytes(x(left), y(left), x(right), y(right),
                held(keys, GamepadSender.Key.LT.ordinal()) ? 255 : leftTrigger,
                held(keys, GamepadSender.Key.RT.ordinal()) ? 255 : rightTrigger,
                hat(keys),
                buttons, buttons >> 8);
    }

    /** Everything released. */
    static byte[] released() {
        return of(new int[2], new int[2], 0, 0, 0);
    }

    private static boolean held(int keys, int key) {
        return (keys & 1 << key) != 0;
    }

    /** 0 to 7 clockwise from up, 8 when nothing is pressed. */
    private static int hat(int keys) {
        int x = (held(keys, GamepadSender.Key.RIGHT.ordinal()) ? 1 : 0)
                - (held(keys, GamepadSender.Key.LEFT.ordinal()) ? 1 : 0);
        int y = (held(keys, GamepadSender.Key.DOWN.ordinal()) ? 1 : 0)
                - (held(keys, GamepadSender.Key.UP.ordinal()) ? 1 : 0);
        int[][] values = {
                {7, 0, 1},
                {6, 8, 2},
                {5, 4, 3}};
        return values[y + 1][x + 1];
    }

    private static int x(int[] stick) {
        return axis(Math.cos(Math.toRadians(stick[0])) * stick[1]);
    }

    private static int y(int[] stick) {
        return axis(-Math.sin(Math.toRadians(stick[0])) * stick[1]); // down is positive
    }

    private static int axis(double percent) {
        return (int) Math.max(-127, Math.min(127, Math.round(percent * 127 / 100)));
    }

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }
}
