package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.controlwear.virtual.joystick.android.JoystickView;

/** Two joysticks with a live readout of angle and strength for each. */
public class MainActivity extends Activity {

    /** Callback interval in milliseconds (about 60 updates per second). */
    private static final int LOOP_INTERVAL = 16;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFitsSystemWindows(true);

        LinearLayout readouts = new LinearLayout(this);
        readouts.setOrientation(LinearLayout.VERTICAL);
        TextView left = readout("L");
        TextView right = readout("R");
        readouts.addView(left);
        readouts.addView(right);

        row.addView(joystick("L", left), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2));
        row.addView(readouts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(joystick("R", right), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2));

        setContentView(row);
    }

    private TextView readout(String name) {
        TextView view = new TextView(this);
        view.setGravity(Gravity.CENTER);
        view.setText(format(name, 0, 0));
        return view;
    }

    private JoystickView joystick(String name, TextView readout) {
        JoystickView joystick = new JoystickView(this);
        joystick.setButtonColor(Color.RED);
        joystick.setBackgroundColor(Color.DKGRAY);
        joystick.setOnMoveListener((angle, strength) -> readout.setText(format(name, angle, strength)),
                LOOP_INTERVAL);
        return joystick;
    }

    private static String format(String name, int angle, int strength) {
        return name + "  angle " + angle + "  strength " + strength;
    }
}
