package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LatencyLineTest {

    private static LatencyLine.Recent samples(int count, double each) {
        LatencyLine.Recent recent = new LatencyLine.Recent(10);
        for (int i = 0; i < count; i++) {
            recent.add(each);
        }
        return recent;
    }

    @Test
    public void highLatencyNeedsSeveralSamplesAndRecoversLower() {
        assertFalse(LatencyLine.isHigh(samples(2, 200), false));
        assertTrue(LatencyLine.isHigh(samples(3, 50), false));
        assertFalse(LatencyLine.isHigh(samples(3, 45), false));
        assertTrue(LatencyLine.isHigh(samples(3, 45), true));
        assertFalse(LatencyLine.isHigh(samples(3, 39), true));
    }

    @Test
    public void averageAndLongestAreOfTheLastSamples() {
        LatencyLine.Recent recent = new LatencyLine.Recent(3);
        assertEquals(0, recent.average(), 0);
        recent.add(90);
        recent.add(2);
        recent.add(4);
        recent.add(6); // the 90 drops out
        assertEquals(4, recent.average(), 0.001);
        assertEquals(6, recent.longest(), 0.001);
        recent.clear();
        assertEquals(0, recent.longest(), 0);
    }
}
