package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.controlwear.virtual.joystick.android.JoystickView;

/**
 * Two joysticks with a live readout of angle and strength for each, which can be sent to
 * the Windows receiver.
 */
public class MainActivity extends Activity {

    /** Callback interval in milliseconds (about 60 updates per second). */
    private static final int LOOP_INTERVAL = 16;

    private static final String PREF_HOST = "host";

    private final StickSender sender = new StickSender();
    private boolean sending;
    private EditText host;
    private Button startStop;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFitsSystemWindows(true);
        row.setFocusableInTouchMode(true); // keeps the address field from taking focus at launch

        LinearLayout readouts = new LinearLayout(this);
        readouts.setOrientation(LinearLayout.VERTICAL);
        TextView left = readout("L");
        TextView right = readout("R");
        readouts.addView(left);
        readouts.addView(right);
        addConnectionControls(readouts);

        row.addView(joystick("L", left, sender::setLeft), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2));
        row.addView(readouts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(joystick("R", right, sender::setRight), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2));

        setContentView(row);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sending) {
            startSending();
        }
    }

    @Override
    protected void onPause() {
        sender.stop();
        super.onPause();
    }

    private void addConnectionControls(LinearLayout parent) {
        host = new EditText(this);
        host.setHint("PC IP address");
        host.setGravity(Gravity.CENTER);
        host.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        host.setKeyListener(DigitsKeyListener.getInstance("0123456789."));
        host.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        host.setText(getPreferences(MODE_PRIVATE).getString(PREF_HOST, ""));

        startStop = new Button(this);
        startStop.setText("Start");
        startStop.setOnClickListener(view -> {
            if (sending) {
                stopSending("Stopped");
            } else if (host.getText().length() == 0) {
                status.setText("Enter the PC IP address");
            } else {
                SharedPreferences.Editor editor = getPreferences(MODE_PRIVATE).edit();
                editor.putString(PREF_HOST, host.getText().toString()).apply();
                startSending();
            }
        });

        status = new TextView(this);
        status.setGravity(Gravity.CENTER);

        parent.addView(host);
        parent.addView(startStop);
        parent.addView(status);
    }

    private void startSending() {
        String address = host.getText().toString();
        sending = true;
        host.setEnabled(false);
        startStop.setText("Stop");
        status.setText("Sending to " + address);
        sender.start(address, e -> runOnUiThread(() -> stopSending("Cannot send: " + e.getMessage())));
    }

    private void stopSending(String message) {
        sender.stop();
        sending = false;
        host.setEnabled(true);
        startStop.setText("Start");
        status.setText(message);
    }

    private TextView readout(String name) {
        TextView view = new TextView(this);
        view.setGravity(Gravity.CENTER);
        view.setText(format(name, 0, 0));
        return view;
    }

    private JoystickView joystick(String name, TextView readout, JoystickView.OnMoveListener target) {
        JoystickView joystick = new JoystickView(this);
        joystick.setButtonColor(Color.RED);
        joystick.setBackgroundColor(Color.DKGRAY);
        joystick.setOnMoveListener((angle, strength) -> {
            readout.setText(format(name, angle, strength));
            target.onMove(angle, strength);
        }, LOOP_INTERVAL);
        return joystick;
    }

    private static String format(String name, int angle, int strength) {
        return name + "  angle " + angle + "  strength " + strength;
    }
}
