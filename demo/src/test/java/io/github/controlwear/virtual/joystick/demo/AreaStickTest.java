package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AreaStickTest {

    @Test
    public void theKnobIsUnderTheThumbInsideTheCircle() {
        assertArrayEquals(new float[]{100, 100, 130, 60},
                AreaStickView.move(100, 100, 130, 60, 50, false), 0.01f);
    }

    @Test
    public void pastTheEdgeTheKnobStops() {
        assertArrayEquals(new float[]{100, 100, 150, 100},
                AreaStickView.move(100, 100, 300, 100, 50, false), 0.01f);
    }

    @Test
    public void pastTheEdgeTheCircleFollows() {
        assertArrayEquals(new float[]{250, 100, 300, 100},
                AreaStickView.move(100, 100, 300, 100, 50, true), 0.01f);
    }

    @Test
    public void reportsLikeAFixedStick() {
        assertEquals(0, AreaStickView.angle(10, 0));
        assertEquals(90, AreaStickView.angle(0, -10));
        assertEquals(180, AreaStickView.angle(-10, 0));
        assertEquals(270, AreaStickView.angle(0, 10));
        assertEquals(50, AreaStickView.strength(0, 25, 50));
        assertEquals(100, AreaStickView.strength(60, 60, 50));
        assertEquals(0, AreaStickView.strength(0, 0, 50));
    }
}
