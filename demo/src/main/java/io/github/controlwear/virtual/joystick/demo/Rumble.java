package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * Plays the two vibration motors of a game controller on the single motor of the phone.
 * <p>
 * Many phones can only switch their motor on or off, so the strength is simulated: the motor
 * is pulsed, and the longer it is on in each pulse the stronger it feels. The large motor of
 * a controller rumbles slowly and the small one buzzes, which the pulse length imitates.
 */
class Rumble {

    private static final int LARGE_PERIOD = 60; // in milliseconds
    private static final int SMALL_PERIOD = 30;
    private static final float SMALL_WEIGHT = 0.7f; // the small motor is the weaker one
    private static final int MIN_ON = 10; // shorter pulses don't get the motor moving
    private static final int MIN_OFF = 5; // shorter pauses are not felt

    private static final AudioAttributes GAME = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .build();

    private final Vibrator vibrator;
    private int on, off; // of the pattern being played, both 0 when still

    Rumble(Context context) {
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
    }

    /** Sets the speed of both motors, from 0 to 255. */
    synchronized void set(int large, int small) {
        float smallStrength = small * SMALL_WEIGHT;
        float strength = Math.max(large, smallStrength) / 255;
        int period = large >= smallStrength ? LARGE_PERIOD : SMALL_PERIOD;

        int newOn = 0;
        int newOff = 0;
        if (strength > 0) {
            newOn = Math.min(period, Math.max(MIN_ON, Math.round(period * strength)));
            newOff = period - newOn;
            if (newOff < MIN_OFF) { // full strength: no pause at all
                newOn = 1000;
                newOff = 0;
            }
        }

        // restarting the same pattern would be felt as a stutter
        if (newOn != on || newOff != off) {
            on = newOn;
            off = newOff;
            play();
        }
    }

    synchronized void stop() {
        set(0, 0);
    }

    @SuppressWarnings("deprecation") // the replacements need Android 13
    private void play() {
        if (on == 0) {
            vibrator.cancel();
            return;
        }
        long[] pattern = {0, on, off}; // wait, vibrate, pause, repeated until cancelled
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), GAME);
        } else {
            vibrator.vibrate(pattern, 0, GAME);
        }
    }
}
