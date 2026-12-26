package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.EnumSet;

import io.github.controlwear.virtual.joystick.demo.ControlLayout.Control;

public class ControlLayoutTest {

    /** Sizes of screens in dp, from a small phone to a large tablet. */
    private static final float[][] SCREENS = {
            {640, 360}, {732, 412}, {890, 411}, {980, 432}, {960, 600}, {1280, 800}};

    private static ControlLayout layout(String name) {
        return ControlLayout.preset(name, 890, 411);
    }

    private static float half(ControlLayout layout, Control control, boolean horizontal) {
        return (horizontal ? layout.widthOf(control) : layout.heightOf(control)) / 2;
    }

    private static boolean overlap(ControlLayout layout, Control one, Control other) {
        // buttons are meant to lie on the area of a floating joystick
        if ((layout.isArea(one) && !other.isStick()) || (layout.isArea(other) && !one.isStick())) {
            return false;
        }
        if (one.isStick() || other.isStick()) {
            // only the circle drawn matters, buttons may lie on the corners of its view
            Control stick = one.isStick() ? one : other, button = one.isStick() ? other : one;
            float dx = Math.max(0, Math.abs(layout.x(stick) - layout.x(button)) - half(layout, button, true));
            float dy = Math.max(0, Math.abs(layout.y(stick) - layout.y(button)) - half(layout, button, false));
            float radius = layout.baseWidth(stick) * layout.scale(stick) * ControlLayout.STICK_CIRCLE;
            return Math.hypot(dx, dy) < radius - 0.5f;
        }
        return Math.abs(layout.x(one) - layout.x(other))
                < half(layout, one, true) + half(layout, other, true) - 0.5f
                && Math.abs(layout.y(one) - layout.y(other))
                < half(layout, one, false) + half(layout, other, false) - 0.5f;
    }

    @Test
    public void presetsFitOnTheScreenWithoutOverlaps() {
        for (String name : ControlLayout.PRESETS) {
            for (float[] screen : SCREENS) {
                ControlLayout layout = ControlLayout.preset(name, screen[0], screen[1]);
                String where = name + " on " + Arrays.toString(screen) + ": ";
                for (Control control : Control.values()) {
                    if (layout.isHidden(control)) {
                        continue;
                    }
                    assertTrue(where + control, layout.x(control) - half(layout, control, true) > -0.5f
                            && layout.x(control) + half(layout, control, true) < screen[0] + 0.5f
                            && layout.y(control) - half(layout, control, false) > -0.5f
                            && layout.y(control) + half(layout, control, false) < screen[1] + 0.5f);
                    for (Control other : Control.values()) {
                        if (other.ordinal() > control.ordinal() && !layout.isHidden(other)) {
                            assertFalse(where + control + " and " + other,
                                    overlap(layout, control, other));
                        }
                    }
                }
            }
        }
    }

    @Test
    public void faceButtonsMoveTogetherWhileGrouped() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        assertTrue(layout.isFaceGrouped());
        float y = layout.y(Control.Y);
        layout.move(Control.A, -20, 10);
        assertEquals(y + 10, layout.y(Control.Y), 0.01);

        layout.setFaceGrouped(false);
        layout.move(Control.A, 0, 10);
        assertEquals(y + 10, layout.y(Control.Y), 0.01);
        assertEquals(1, layout.members(Control.A).size());

        layout.setFaceGrouped(true);
        assertEquals(4, layout.members(Control.A).size());
    }

    @Test
    public void controlsCanBeGroupedAndTakenOut() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        layout.toggleGrouped(Control.LT, Control.LB);
        assertEquals(Arrays.asList(Control.LT, Control.LB), layout.members(Control.LB));
        // a group joins as a whole
        layout.toggleGrouped(Control.LT, Control.A);
        assertEquals(6, layout.members(Control.LT).size());
        layout.toggleGrouped(Control.LT, Control.A);
        assertEquals(5, layout.members(Control.LT).size());
        assertFalse(layout.isFaceGrouped());
        layout.toggleGrouped(Control.LT, Control.LT);
        assertEquals(5, layout.members(Control.LT).size());

        layout.ungroup(Control.LB);
        assertFalse(layout.isGrouped(Control.LT));
    }

    @Test
    public void aGroupOfOneIsNone() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        layout.group(EnumSet.of(Control.Y, Control.X, Control.B));
        assertFalse(layout.isGrouped(Control.A));
        layout.group(EnumSet.of(Control.Y, Control.X));
        assertFalse(layout.isGrouped(Control.B));
    }

    @Test
    public void controlsStayOnTheScreen() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        layout.move(Control.A, 5000, 5000);
        assertEquals(890, layout.x(Control.B) + 26, 0.01);
        assertEquals(411, layout.y(Control.A) + 26, 0.01);
        // the others kept their places in the group
        assertEquals(56, layout.x(Control.B) - layout.x(Control.A), 0.01);
    }

    @Test
    public void resizingAGroupKeepsItsShape() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        float middle = layout.y(Control.X);
        layout.resize(Control.A, 1.5f);
        assertEquals(1.5f, layout.scale(Control.Y), 0.001);
        assertEquals(84, layout.x(Control.B) - layout.x(Control.A), 0.01);
        assertEquals(middle, layout.y(Control.X), 0.01);

        layout.resize(Control.A, 9);
        assertEquals(ControlLayout.MAX_SCALE, layout.scale(Control.B), 0.001);
    }

    @Test
    public void theSettingsButtonCannotBeHidden() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        layout.toggleGrouped(Control.SETTINGS, Control.RECENTER);
        layout.setHidden(Control.RECENTER, true);
        assertTrue(layout.isHidden(Control.RECENTER));
        assertFalse(layout.isHidden(Control.SETTINGS));
    }

    @Test
    public void aSavedLayoutComesBack() {
        ControlLayout layout = layout(ControlLayout.RACING);
        layout.move(Control.DPAD, 10, 20);
        layout.resize(Control.DPAD, 1.2f);
        layout.toggleGrouped(Control.LT, Control.RT);
        layout.setArea(Control.LEFT_STICK, true);
        layout.setAreaSize(Control.LEFT_STICK, 300, 200);
        layout.setFollow(Control.LEFT_STICK, true);
        ControlLayout saved = ControlLayout.decode(layout.encode(), 890, 411);
        for (Control control : Control.values()) {
            assertEquals(layout.x(control), saved.x(control), 0.01);
            assertEquals(layout.y(control), saved.y(control), 0.01);
            assertEquals(layout.scale(control), saved.scale(control), 0.001);
            assertEquals(layout.isHidden(control), saved.isHidden(control));
            assertEquals(layout.members(control), saved.members(control));
            assertEquals(layout.isArea(control), saved.isArea(control));
            assertEquals(layout.follows(control), saved.follows(control));
            assertEquals(layout.widthOf(control), saved.widthOf(control), 0.01);
            assertEquals(layout.heightOf(control), saved.heightOf(control), 0.01);
        }
    }

    @Test
    public void onlyShooterFloatsItsRightStick() {
        assertTrue(layout(ControlLayout.SHOOTER).isArea(Control.RIGHT_STICK));
        assertFalse(layout(ControlLayout.SHOOTER).isArea(Control.LEFT_STICK));
        assertFalse(layout(ControlLayout.DEFAULT).isArea(Control.RIGHT_STICK));
        assertFalse(layout(ControlLayout.RACING).isArea(Control.LEFT_STICK));
    }

    @Test
    public void aStickFloatsInAnAreaOnTheScreen() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        float fixed = layout.widthOf(Control.LEFT_STICK);
        layout.setArea(Control.LEFT_STICK, true);
        assertTrue(layout.widthOf(Control.LEFT_STICK) > fixed);
        assertTrue(layout.x(Control.LEFT_STICK) - layout.widthOf(Control.LEFT_STICK) / 2 > -0.5f);
        assertTrue(layout.y(Control.LEFT_STICK) + layout.heightOf(Control.LEFT_STICK) / 2 < 411.5f);

        layout.setAreaSize(Control.LEFT_STICK, 5000, 1);
        assertEquals(890, layout.widthOf(Control.LEFT_STICK), 0.01);
        assertEquals(ControlLayout.MIN_AREA, layout.heightOf(Control.LEFT_STICK), 0.01);

        // the size is that of the stick in the area
        layout.resize(Control.LEFT_STICK, 1.5f);
        assertEquals(890, layout.widthOf(Control.LEFT_STICK), 0.01);
        assertEquals(1.5f, layout.scale(Control.LEFT_STICK), 0.001);

        layout.setArea(Control.LEFT_STICK, false);
        assertEquals(fixed * 1.5f, layout.widthOf(Control.LEFT_STICK), 0.01);
    }

    @Test
    public void onlySticksCanFloat() {
        ControlLayout layout = layout(ControlLayout.DEFAULT);
        layout.setArea(Control.A, true);
        layout.setFollow(Control.A, true);
        assertFalse(layout.isArea(Control.A));
        assertFalse(layout.follows(Control.A));
    }

    @Test
    public void aLayoutSavedBeforeSticksCouldFloatStillLoads() {
        ControlLayout saved = ControlLayout.decode("RIGHT_STICK,0.5,0.5,1.2,0,0;", 890, 411);
        assertEquals(445, saved.x(Control.RIGHT_STICK), 0.01);
        assertEquals(1.2f, saved.scale(Control.RIGHT_STICK), 0.001);
        assertFalse(saved.isArea(Control.RIGHT_STICK));
    }

    @Test
    public void aSavedLayoutStretchesToAnotherScreen() {
        ControlLayout saved = ControlLayout.decode(layout(ControlLayout.DEFAULT).encode(), 1780, 822);
        assertEquals(2 * layout(ControlLayout.DEFAULT).x(Control.DPAD), saved.x(Control.DPAD), 0.01);
    }

    @Test
    public void whatCannotBeReadIsLeftAsInTheDefault() {
        ControlLayout saved = ControlLayout.decode("GONE,1,1,1,0,0;LT,x;;LB,0.5,0.5,1,0,0;", 890, 411);
        assertEquals(445, saved.x(Control.LB), 0.01);
        assertEquals(60, saved.x(Control.LT), 0.01);
    }
}
