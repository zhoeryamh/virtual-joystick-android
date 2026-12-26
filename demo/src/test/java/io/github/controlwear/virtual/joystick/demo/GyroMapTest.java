package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GyroMapTest {

    private static int bit(GamepadSender.Key key) {
        return 1 << key.ordinal();
    }

    @Test
    public void eachDirectionPressesItsButton() {
        GyroMap map = new GyroMap();
        map.buttons[GyroMap.UP] = GamepadSender.Key.Y;
        assertEquals(bit(GamepadSender.Key.LEFT), map.keys(-80, 0));
        assertEquals(bit(GamepadSender.Key.RIGHT), map.keys(80, 0));
        assertEquals(bit(GamepadSender.Key.Y), map.keys(0, 80));
        assertEquals(bit(GamepadSender.Key.DOWN), map.keys(0, -80));
        assertEquals(bit(GamepadSender.Key.RIGHT) | bit(GamepadSender.Key.Y), map.keys(60, 60));
        assertEquals(0, map.keys(0, 0));
    }

    @Test
    public void buttonIsReleasedLowerThanItIsPressed() {
        GyroMap map = new GyroMap();
        assertEquals(0, map.keys(35, 0));
        assertEquals(bit(GamepadSender.Key.RIGHT), map.keys(40, 0));
        assertEquals(bit(GamepadSender.Key.RIGHT), map.keys(35, 0));
        assertEquals(0, map.keys(29, 0));
    }
}
