package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.Surface;

/**
 * Drives with the tilt of the phone. Turning it like a steering wheel steers, and tilting the
 * top of the screen away from or towards the player works the right or left trigger. Both can
 * be switched on separately, and the way the phone is held at that moment is the centre.
 */
class TiltControls implements SensorEventListener {

    /** Turn from the centre which gives full steering. */
    private static final double FULL_LOCK = 30; // in degrees

    /** Smaller turns are ignored, so it is possible to drive straight. */
    private static final double STEERING_DEAD_ZONE = 1; // in degrees

    /** Tilt from the centre which presses a trigger fully. */
    private static final double FULL_PEDAL = 25; // in degrees

    /** Larger than for steering, so the car does not creep, nor move when only steering. */
    private static final double PEDAL_DEAD_ZONE = 5; // in degrees

    interface Listener {
        /** Steering from -100 (full left) to 100 (full right). */
        void onSteer(int percent);

        /** Triggers from 0 (released) to 255 (fully pressed). */
        void onPedals(int leftTrigger, int rightTrigger);
    }

    private final Activity activity;
    private final SensorManager sensors;
    private final Sensor sensor;
    private final Listener listener;
    private boolean steeringOn, pedalsOn;
    private double steeringCentre, pedalCentre;

    TiltControls(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        sensors = (SensorManager) activity.getSystemService(Context.SENSOR_SERVICE);
        Sensor gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        sensor = gravity != null ? gravity : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
    }

    boolean isAvailable() {
        return sensor != null;
    }

    boolean isSteeringOn() {
        return steeringOn;
    }

    boolean isPedalsOn() {
        return pedalsOn;
    }

    /** Switches steering on, taking the current position as the centre, or off. */
    void setSteeringOn(boolean on) {
        steeringOn = on;
        steeringCentre = Double.NaN;
        listener.onSteer(0);
        register();
    }

    /** Switches the pedals on, taking the current position as the centre, or off. */
    void setPedalsOn(boolean on) {
        pedalsOn = on;
        pedalCentre = Double.NaN;
        listener.onPedals(0, 0);
        register();
    }

    void resume() {
        register();
    }

    void pause() {
        sensors.unregisterListener(this);
        listener.onSteer(0);
        listener.onPedals(0, 0);
    }

    /** Reads the sensor only while something uses it. */
    private void register() {
        sensors.unregisterListener(this);
        if (steeringOn || pedalsOn) {
            sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];
        int rotation = activity.getWindowManager().getDefaultDisplay().getRotation();

        if (steeringOn) {
            double roll = roll(x, y, z, rotation);
            if (Double.isNaN(steeringCentre)) {
                steeringCentre = roll;
            }
            listener.onSteer(steering(roll - steeringCentre));
        }
        if (pedalsOn) {
            double pitch = pitch(x, y, z, rotation);
            if (Double.isNaN(pedalCentre)) {
                pedalCentre = pitch;
            }
            // the shortest way round from the centre
            double tilt = Math.IEEEremainder(pitch - pedalCentre, 360);
            listener.onPedals(pedal(-tilt), pedal(tilt));
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    /**
     * How far the right side of the screen is below the left side, in degrees. It works both
     * with the phone held upright and held flat.
     *
     * @param x,y,z the direction of up, in the axes of the phone (held in portrait)
     * @param rotation rotation of the screen, one of the Surface.ROTATION constants
     */
    static double roll(float x, float y, float z, int rotation) {
        float screenX; // the part of "up" along the screen, towards its right side
        switch (rotation) {
            case Surface.ROTATION_90:
                screenX = -y;
                break;
            case Surface.ROTATION_180:
                screenX = -x;
                break;
            case Surface.ROTATION_270:
                screenX = y;
                break;
            default:
                screenX = x;
                break;
        }
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length == 0) {
            return 0;
        }
        return Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, -screenX / length))));
    }

    /**
     * How far the top of the screen is tilted away from the player, in degrees: 0 with the
     * screen upright, 90 with the phone flat on its back.
     */
    static double pitch(float x, float y, float z, int rotation) {
        float screenY; // the part of "up" along the screen, towards its top
        switch (rotation) {
            case Surface.ROTATION_90:
                screenY = x;
                break;
            case Surface.ROTATION_180:
                screenY = -y;
                break;
            case Surface.ROTATION_270:
                screenY = -x;
                break;
            default:
                screenY = y;
                break;
        }
        return Math.toDegrees(Math.atan2(z, screenY));
    }

    static int steering(double degrees) {
        int percent = (int) Math.round(100 * beyond(Math.abs(degrees), STEERING_DEAD_ZONE, FULL_LOCK));
        return degrees < 0 ? -percent : percent;
    }

    /** How far a trigger is pressed, for a tilt in its direction. */
    static int pedal(double degrees) {
        return (int) Math.round(255 * beyond(degrees, PEDAL_DEAD_ZONE, FULL_PEDAL));
    }

    /** 0 up to the dead zone, then rising to 1 at full. */
    private static double beyond(double degrees, double deadZone, double full) {
        return Math.max(0, Math.min(1, (degrees - deadZone) / (full - deadZone)));
    }
}
