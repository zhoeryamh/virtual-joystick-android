package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.Surface;

/**
 * Controls the game by moving the phone. Each part is switched on separately:
 * <ul>
 * <li>steering: turning the phone like a steering wheel moves the left stick,</li>
 * <li>pedals: tilting the top of the screen away or towards the player works RT or LT,</li>
 * <li>aim: while the phone is being turned, the right stick follows, like looking around.</li>
 * </ul>
 * For steering and pedals, the way the phone is held when switched on is the centre.
 */
class MotionControls implements SensorEventListener {

    /** Turn from the centre which gives full steering. */
    private static final double FULL_LOCK = 30; // in degrees

    /** Smaller turns are ignored, so it is possible to drive straight. */
    private static final double STEERING_DEAD_ZONE = 1; // in degrees

    /** Tilt from the centre which presses a trigger fully. */
    private static final double FULL_PEDAL = 25; // in degrees

    /** Larger than for steering, so the car does not creep, nor move when only steering. */
    private static final double PEDAL_DEAD_ZONE = 5; // in degrees

    /** Turning speed which moves the aim stick fully. */
    private static final double FULL_AIM = 150; // in degrees per second

    /** Slower movements are the hand shaking or the sensor, not aiming. */
    private static final double AIM_DEAD_ZONE = 3; // in degrees per second

    /**
     * Smallest stick position used while aiming. Games ignore positions near the centre, so
     * slow movements would do nothing without it.
     */
    private static final double MIN_AIM = 25; // in percent

    interface Listener {
        /** Steering from -100 (full left) to 100 (full right). */
        void onSteer(int percent);

        /** Triggers from 0 (released) to 255 (fully pressed). */
        void onPedals(int leftTrigger, int rightTrigger);

        /** Position of the aim stick, from -100 to 100, positive is right and up. */
        void onAim(int x, int y);
    }

    private final Activity activity;
    private final SensorManager sensors;
    private final Sensor sensor; // the direction of up
    private final Sensor gyroscope; // the turning speed
    private final Listener listener;
    private boolean steeringOn, pedalsOn, aimOn;
    private double steeringCentre, pedalCentre;
    private float[] up; // last reading of the sensor, null until there is one

    MotionControls(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        sensors = (SensorManager) activity.getSystemService(Context.SENSOR_SERVICE);
        Sensor gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        sensor = gravity != null ? gravity : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gyroscope = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    }

    boolean isAvailable() {
        return sensor != null;
    }

    boolean isAimAvailable() {
        return sensor != null && gyroscope != null;
    }

    boolean isAimOn() {
        return aimOn;
    }

    void setAimOn(boolean on) {
        aimOn = on;
        listener.onAim(0, 0);
        register();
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
        listener.onAim(0, 0);
    }

    /** Reads the sensors only while something uses them. */
    private void register() {
        sensors.unregisterListener(this);
        up = null;
        if (steeringOn || pedalsOn || aimOn) {
            sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
        }
        if (aimOn) {
            sensors.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];
        int rotation = activity.getWindowManager().getDefaultDisplay().getRotation();

        if (event.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            if (aimOn && up != null) {
                int[] aim = aim(x, y, z, up, rotation, steeringOn, pedalsOn);
                listener.onAim(aim[0], aim[1]);
            }
            return;
        }

        up = new float[]{x, y, z};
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
        float screenX = screenX(x, y, rotation); // the part of "up" towards the right side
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
        return Math.toDegrees(Math.atan2(z, screenY(x, y, rotation)));
    }

    /**
     * The aim stick for a turning speed.
     *
     * @param x,y,z turning speed around the axes of the phone, in radians per second
     * @param up the direction of up, in the axes of the phone
     * @param steering whether turning the phone like a wheel is used to steer
     * @param pedals whether tilting the phone up and down is used by the pedals
     * @return {x, y} from -100 to 100, positive is right and up
     */
    static int[] aim(float x, float y, float z, float[] up, int rotation,
                     boolean steering, boolean pedals) {
        float turnX = screenX(x, y, rotation);
        float turnY = screenY(x, y, rotation);

        // turning to the left, around the vertical whatever way the phone is held
        double left;
        if (steering) {
            left = turnY; // the axis of the screen only, so that steering does not move the aim
        } else {
            double length = Math.sqrt(up[0] * up[0] + up[1] * up[1] + up[2] * up[2]);
            left = length == 0 ? 0 : (turnX * screenX(up[0], up[1], rotation)
                    + turnY * screenY(up[0], up[1], rotation) + z * up[2]) / length;
        }
        double right = -Math.toDegrees(left);
        double upwards = pedals ? 0 : Math.toDegrees(turnX);

        double speed = Math.hypot(right, upwards);
        if (speed <= AIM_DEAD_ZONE) {
            return new int[]{0, 0};
        }
        double stick = MIN_AIM + (100 - MIN_AIM) * beyond(speed, AIM_DEAD_ZONE, FULL_AIM);
        return new int[]{(int) Math.round(stick * right / speed), (int) Math.round(stick * upwards / speed)};
    }

    /** The part of a vector given in the axes of the phone towards the right of the screen. */
    private static float screenX(float x, float y, int rotation) {
        switch (rotation) {
            case Surface.ROTATION_90:
                return -y;
            case Surface.ROTATION_180:
                return -x;
            case Surface.ROTATION_270:
                return y;
            default:
                return x;
        }
    }

    /** The part of a vector given in the axes of the phone towards the top of the screen. */
    private static float screenY(float x, float y, int rotation) {
        switch (rotation) {
            case Surface.ROTATION_90:
                return x;
            case Surface.ROTATION_180:
                return -y;
            case Surface.ROTATION_270:
                return -x;
            default:
                return y;
        }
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
