package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import io.github.controlwear.virtual.joystick.demo.ControlLayout.Control;

public class LookTest {

    private static final int RED = 0xFFE53935, BLUE = 0xFF1E88E5;

    @Test
    public void aSavedLookComesBack() {
        Look look = new Look();
        look.setColor(Control.A, RED);
        look.setSecondColor(Control.A, BLUE);
        look.setTransparency(Control.A, 40);
        look.setText(Control.A, "a,b;c");
        look.setColor(Control.DPAD, BLUE);

        Look saved = Look.decode(look.encode());
        assertEquals(RED, saved.color(Control.A));
        assertEquals(BLUE, saved.secondColor(Control.A));
        assertEquals(40, saved.transparency(Control.A));
        assertEquals("a,b;c", saved.text(Control.A));
        assertEquals(BLUE, saved.color(Control.DPAD));
        assertEquals(Look.ORIGINAL, saved.color(Control.B));
    }

    @Test
    public void whatIsOutOfRangeIsBroughtIn() {
        Look look = new Look();
        look.setTransparency(Control.A, 100);
        assertEquals(Look.MAX_TRANSPARENCY, look.transparency(Control.A));
        look.setText(Control.A, "  a very long\ttext ");
        assertEquals("a very l", look.text(Control.A));
        look.setText(Control.DPAD, "no text there");
        assertEquals("", look.text(Control.DPAD));
    }

    @Test
    public void theSameForAllKeepsKnobsAndTextApart() {
        Look look = new Look();
        look.setColor(Control.A, RED);
        look.setSecondColor(Control.A, BLUE);
        look.setText(Control.A, "Jump");
        look.copyToAll(Control.A);
        assertEquals(RED, look.color(Control.LEFT_STICK));
        assertEquals(BLUE, look.secondColor(Control.SETTINGS));
        assertEquals(Look.ORIGINAL, look.secondColor(Control.LEFT_STICK));
        assertEquals("", look.text(Control.B));

        look.setSecondColor(Control.LEFT_STICK, RED);
        look.copyToAll(Control.LEFT_STICK);
        assertEquals(RED, look.secondColor(Control.RIGHT_STICK));
        assertEquals(BLUE, look.secondColor(Control.B));
    }

    @Test
    public void aPressedButtonDiffersFromAReleasedOne() {
        assertNotEquals(0xFFFFFFFF, Look.pressed(0xFFFFFFFF));
        assertNotEquals(0xFF000000, Look.pressed(0xFF000000));
    }

    @Test
    public void whatCannotBeReadIsLeftOriginal() {
        Look look = Look.decode("GONE\t1\t1\t1\t\nA\tx\nB\t-1\t0\t0\t\n");
        assertEquals(Look.ORIGINAL, look.color(Control.A));
        assertEquals(-1, look.color(Control.B));
    }
}
