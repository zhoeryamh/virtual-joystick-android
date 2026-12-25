package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import android.view.Surface;

import org.junit.Test;

public class MotionControlsTest {

    /** Up, as the sensor reports it in landscape when the screen is turned like a wheel. */
    private static double rollWhenTurned(double clockwise, int rotation) {
        double screenX = -9.81 * Math.sin(Math.toRadians(clockwise));
        double screenY = 9.81 * Math.cos(Math.toRadians(clockwise));
        // from the axes of the screen back to those of the phone
        float x = (float) (rotation == Surface.ROTATION_90 ? screenY : -screenY);
        float y = (float) (rotation == Surface.ROTATION_90 ? -screenX : screenX);
        return MotionControls.roll(x, y, 0, rotation);
    }

    @Test
    public void turningClockwiseIsPositive_inBothLandscapes() {
        assertEquals(20, rollWhenTurned(20, Surface.ROTATION_90), 0.01);
        assertEquals(20, rollWhenTurned(20, Surface.ROTATION_270), 0.01);
        assertEquals(-20, rollWhenTurned(-20, Surface.ROTATION_90), 0.01);
    }

    /** Up, with the screen tilted back by some angle and then turned like a wheel. */
    private static float[] held(double back, double turned) {
        double up = Math.cos(Math.toRadians(back)) * 9.81;
        double screenX = -up * Math.sin(Math.toRadians(turned));
        double screenY = up * Math.cos(Math.toRadians(turned));
        double z = Math.sin(Math.toRadians(back)) * 9.81;
        // ROTATION_90
        return new float[]{(float) screenY, (float) -screenX, (float) z};
    }

    private static double pitchWhenHeld(double back, double turned) {
        float[] up = held(back, turned);
        return MotionControls.pitch(up[0], up[1], up[2], Surface.ROTATION_90);
    }

    @Test
    public void tiltingTheTopAwayIncreasesPitch_inBothLandscapes() {
        assertEquals(40, pitchWhenHeld(40, 0), 0.01);
        assertEquals(40, MotionControls.pitch(-7.515f, 0, 6.306f, Surface.ROTATION_270), 0.01);
    }

    @Test
    public void steeringAloneDoesNotPressATrigger() {
        double turnedPitch = pitchWhenHeld(45, 30);
        assertEquals(0, MotionControls.pedal(turnedPitch - 45));
    }

    @Test
    public void triggersHaveDeadZoneAndGrowWithTheTilt() {
        assertEquals(0, MotionControls.pedal(4));
        assertEquals(0, MotionControls.pedal(-20));
        assertEquals(128, MotionControls.pedal(15));
        assertEquals(255, MotionControls.pedal(40));
    }

    @Test
    public void flatPhoneDoesNotSteer() {
        assertEquals(0, MotionControls.roll(0, 0, 9.81f, Surface.ROTATION_90), 0.01);
    }

    @Test
    public void steeringHasDeadZoneAndFullLock() {
        assertEquals(0, MotionControls.steering(0.8));
        assertEquals(50, MotionControls.steering(15.5));
        assertEquals(-100, MotionControls.steering(-45));
    }

    @Test
    public void tiltIsAddedToTheLeftStick() {
        // {angle, strength}
        assertArrayEquals(new int[]{137, 62}, GamepadSender.addToStick(137, 62, 0, 0));
        assertArrayEquals(new int[]{0, 40}, GamepadSender.addToStick(0, 0, 40, 0));
        assertArrayEquals(new int[]{180, 40}, GamepadSender.addToStick(0, 0, -40, 0));
        assertArrayEquals(new int[]{45, 71}, GamepadSender.addToStick(90, 50, 50, 0));
        assertArrayEquals(new int[]{0, 100}, GamepadSender.addToStick(0, 80, 80, 0));
    }

    // the phone upright in ROTATION_90: its x axis points up, its -y axis to the right
    private static final float[] UPRIGHT = {9.81f, 0, 0};

    /** Aim for a turning speed in degrees per second, around the axes of the screen. */
    private static int[] aim(double aroundRight, double aroundTop, double aroundOut, float[] up,
                             boolean steering, boolean pedals) {
        return MotionControls.aim((float) Math.toRadians(aroundTop), (float) Math.toRadians(-aroundRight),
                (float) Math.toRadians(aroundOut), up, Surface.ROTATION_90, steering, pedals);
    }

    @Test
    public void aimFollowsTheTurn() {
        assertArrayEquals(new int[]{100, 0}, aim(0, -200, 0, UPRIGHT, false, false)); // to the right
        assertArrayEquals(new int[]{-100, 0}, aim(0, 200, 0, UPRIGHT, false, false));
        assertArrayEquals(new int[]{0, 100}, aim(200, 0, 0, UPRIGHT, false, false)); // top towards player
        // flat on its back, turning it on the table aims left and right
        assertArrayEquals(new int[]{100, 0}, aim(0, 0, -200, new float[]{0, 0, 9.81f}, false, false));
    }

    @Test
    public void aimIgnoresShakeAndStartsAboveTheGameDeadZone() {
        assertArrayEquals(new int[]{0, 0}, aim(2, 0, 0, UPRIGHT, false, false));
        assertArrayEquals(new int[]{0, 26}, aim(5, 0, 0, UPRIGHT, false, false));
    }

    @Test
    public void aimLeavesTheMovementsOfSteeringAndPedalsAlone() {
        float[] tiltedBack = {6.94f, 0, 6.94f};
        assertArrayEquals(new int[]{0, 0}, aim(0, 0, 100, tiltedBack, true, false)); // steering
        assertArrayEquals(new int[]{0, 0}, aim(100, 0, 0, UPRIGHT, false, true)); // pedals
        assertEquals(0, aim(100, -100, 0, UPRIGHT, false, true)[1]);
    }
}
