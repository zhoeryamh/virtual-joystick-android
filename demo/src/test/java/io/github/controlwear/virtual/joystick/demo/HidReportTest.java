package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HidReportTest {

    private static final int[] CENTRE = {0, 0};

    private static int keys(GamepadSender.Key... held) {
        int keys = 0;
        for (GamepadSender.Key key : held) {
            keys |= 1 << key.ordinal();
        }
        return keys;
    }

    @Test
    public void descriptorDescribesAsManyBytesAsAreSent() {
        byte[] d = HidReport.DESCRIPTOR;
        int size = 0, count = 0, bits = 0;
        for (int i = 0; i < d.length; ) {
            int prefix = d[i] & 0xFF;
            int length = prefix & 3; // no item here is 4 bytes long
            if (prefix == 0x75) {
                size = d[i + 1] & 0xFF;
            } else if (prefix == 0x95) {
                count = d[i + 1] & 0xFF;
            } else if (prefix == 0x81) {
                bits += size * count;
            }
            i += 1 + length;
        }
        assertEquals(HidReport.SIZE * 8, bits);
        assertEquals(HidReport.SIZE, HidReport.released().length);
    }

    @Test
    public void released() {
        assertArrayEquals(new byte[]{0, 0, 0, 0, 0, 0, 8, 0, 0}, HidReport.released());
    }

    @Test
    public void sticksGoDownAsPositive() {
        byte[] report = HidReport.of(new int[]{90, 100}, new int[]{0, 100}, 0, 0, 0);
        assertEquals(0, report[0]);
        assertEquals(-127, report[1]);
        assertEquals(127, report[2]);
        assertEquals(0, report[3]);
    }

    @Test
    public void eachKeyHasItsButton() {
        GamepadSender.Key[] keys = {GamepadSender.Key.A, GamepadSender.Key.B, GamepadSender.Key.X,
                GamepadSender.Key.Y, GamepadSender.Key.LB, GamepadSender.Key.RB,
                GamepadSender.Key.LT, GamepadSender.Key.RT, GamepadSender.Key.BACK,
                GamepadSender.Key.START, GamepadSender.Key.L3, GamepadSender.Key.R3};
        int[] buttons = {0, 1, 3, 4, 6, 7, 8, 9, 10, 11, 13, 14};
        for (int i = 0; i < keys.length; i++) {
            byte[] report = HidReport.of(CENTRE, CENTRE, keys(keys[i]), 0, 0);
            int pressed = (report[7] & 0xFF) | (report[8] & 0xFF) << 8;
            assertEquals(keys[i].name(), 1 << buttons[i], pressed);
        }
    }

    @Test
    public void triggersTakeTheSensorOrTheButton() {
        byte[] report = HidReport.of(CENTRE, CENTRE, keys(GamepadSender.Key.LT), 10, 200);
        assertEquals((byte) 255, report[4]);
        assertEquals((byte) 200, report[5]);
    }

    @Test
    public void directionsAreTheHatSwitch() {
        assertEquals(0, HidReport.of(CENTRE, CENTRE, keys(GamepadSender.Key.UP), 0, 0)[6]);
        assertEquals(3, HidReport.of(CENTRE, CENTRE,
                keys(GamepadSender.Key.DOWN, GamepadSender.Key.RIGHT), 0, 0)[6]);
        assertEquals(7, HidReport.of(CENTRE, CENTRE,
                keys(GamepadSender.Key.UP, GamepadSender.Key.LEFT), 0, 0)[6]);
    }
}
