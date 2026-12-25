package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import android.view.Surface;

import org.junit.Test;

public class TiltControlsTest {

    /** Up, as the sensor reports it in landscape when the screen is turned like a wheel. */
    private static double rollWhenTurned(double clockwise, int rotation) {
        double screenX = -9.81 * Math.sin(Math.toRadians(clockwise));
        double screenY = 9.81 * Math.cos(Math.toRadians(clockwise));
        // from the axes of the screen back to those of the phone
        float x = (float) (rotation == Surface.ROTATION_90 ? screenY : -screenY);
        float y = (float) (rotation == Surface.ROTATION_90 ? -screenX : screenX);
        return TiltControls.roll(x, y, 0, rotation);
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
        return TiltControls.pitch(up[0], up[1], up[2], Surface.ROTATION_90);
    }

    @Test
    public void tiltingTheTopAwayIncreasesPitch_inBothLandscapes() {
        assertEquals(40, pitchWhenHeld(40, 0), 0.01);
        assertEquals(40, TiltControls.pitch(-7.515f, 0, 6.306f, Surface.ROTATION_270), 0.01);
    }

    @Test
    public void steeringAloneDoesNotPressATrigger() {
        double turnedPitch = pitchWhenHeld(45, 30);
        assertEquals(0, TiltControls.pedal(turnedPitch - 45));
    }

    @Test
    public void triggersHaveDeadZoneAndGrowWithTheTilt() {
        assertEquals(0, TiltControls.pedal(4));
        assertEquals(0, TiltControls.pedal(-20));
        assertEquals(128, TiltControls.pedal(15));
        assertEquals(255, TiltControls.pedal(40));
    }

    @Test
    public void flatPhoneDoesNotSteer() {
        assertEquals(0, TiltControls.roll(0, 0, 9.81f, Surface.ROTATION_90), 0.01);
    }

    @Test
    public void steeringHasDeadZoneAndFullLock() {
        assertEquals(0, TiltControls.steering(0.8));
        assertEquals(50, TiltControls.steering(15.5));
        assertEquals(-100, TiltControls.steering(-45));
    }

    @Test
    public void tiltIsAddedToTheLeftStick() {
        // {angle, strength}
        assertArrayEquals(new int[]{137, 62}, GamepadSender.addTilt(137, 62, 0));
        assertArrayEquals(new int[]{0, 40}, GamepadSender.addTilt(0, 0, 40));
        assertArrayEquals(new int[]{180, 40}, GamepadSender.addTilt(0, 0, -40));
        assertArrayEquals(new int[]{45, 71}, GamepadSender.addTilt(90, 50, 50));
        assertArrayEquals(new int[]{0, 100}, GamepadSender.addTilt(0, 80, 80));
    }
}
