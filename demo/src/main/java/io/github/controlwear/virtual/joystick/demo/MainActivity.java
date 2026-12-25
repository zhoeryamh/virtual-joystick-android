package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import java.security.SecureRandom;

import io.github.controlwear.virtual.joystick.android.JoystickView;

/** An on-screen gamepad with two joysticks and buttons, sent to the Windows receiver. */
public class MainActivity extends Activity {

    /** Callback interval in milliseconds (about 60 updates per second). */
    private static final int LOOP_INTERVAL = 16;

    private static final String PREF_HOST = "host";
    private static final String PREF_USB = "usb";
    private static final String PREF_ID = "id";

    private GamepadSender sender;
    private boolean sending;
    private boolean usb;
    private Rumble rumble;
    private MotionControls motion;
    private Button steeringButton, pedalsButton, aimButton;
    private EditText host;
    private Button link, connect;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);
        rumble = new Rumble(this);
        sender = new GamepadSender(phoneId());

        bindStick("L", R.id.left_stick, R.id.left_readout, sender::setLeft);
        bindStick("R", R.id.right_stick, R.id.right_readout, sender::setRight);
        bindButtons();
        this.<DpadView>findViewById(R.id.dpad).setOnDirectionListener(sender::setKey);
        bindConnection();
        bindMotion();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            // full screen: more room for the controls, and no accidental system bar touches
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        motion.resume();
        if (sending) {
            startSending();
        }
    }

    @Override
    protected void onPause() {
        sender.stop();
        rumble.stop();
        motion.pause();
        super.onPause();
    }

    /** Chosen at random on the first start, the receiver knows this phone by it. */
    private String phoneId() {
        SharedPreferences preferences = getPreferences(MODE_PRIVATE);
        String id = preferences.getString(PREF_ID, null);
        if (id == null) {
            id = Long.toHexString(new SecureRandom().nextLong());
            preferences.edit().putString(PREF_ID, id).apply();
        }
        return id;
    }

    private void bindStick(String name, int stickId, int readoutId, JoystickView.OnMoveListener target) {
        TextView readout = findViewById(readoutId);
        readout.setText(format(name, 0, 0));

        JoystickView joystick = findViewById(stickId);
        joystick.setOnMoveListener((angle, strength) -> {
            readout.setText(format(name, angle, strength));
            target.onMove(angle, strength);
        }, LOOP_INTERVAL);
    }

    /** Each button in the layout is tagged with the name of its key. */
    private void bindButtons() {
        View root = findViewById(android.R.id.content);
        for (GamepadSender.Key key : GamepadSender.Key.values()) {
            GamepadButton button = root.findViewWithTag(key.name());
            if (button != null) { // the directions belong to the D-pad
                button.setOnPressListener(down -> sender.setKey(key, down));
            }
        }
    }

    private void bindConnection() {
        host = findViewById(R.id.host);
        link = findViewById(R.id.link);
        connect = findViewById(R.id.connect);
        status = findViewById(R.id.status);

        SharedPreferences preferences = getPreferences(MODE_PRIVATE);
        host.setText(preferences.getString(PREF_HOST, ""));
        usb = preferences.getBoolean(PREF_USB, false);
        showLink();
        link.setOnClickListener(view -> {
            usb = !usb;
            preferences.edit().putBoolean(PREF_USB, usb).apply();
            status.setText("");
            showLink();
        });
        connect.setOnClickListener(view -> {
            if (sending) {
                stopSending("Stopped");
            } else if (!usb && host.getText().length() == 0) {
                status.setText("Enter the PC IP address");
            } else {
                preferences.edit().putString(PREF_HOST, host.getText().toString()).apply();
                startSending();
            }
        });
    }

    /** The address is only needed over Wi-Fi, and neither can change while connected. */
    private void showLink() {
        link.setText(usb ? "USB" : "Wi-Fi");
        link.setEnabled(!sending);
        host.setEnabled(!sending && !usb);
    }

    private void bindMotion() {
        steeringButton = findViewById(R.id.tilt_steering);
        pedalsButton = findViewById(R.id.tilt_pedals);
        aimButton = findViewById(R.id.gyro_aim);
        motion = new MotionControls(this, new MotionControls.Listener() {
            @Override
            public void onSteer(int percent) {
                sender.setTilt(percent);
                showSteering(percent);
            }

            @Override
            public void onPedals(int leftTrigger, int rightTrigger) {
                sender.setTriggers(leftTrigger, rightTrigger);
                showPedals(leftTrigger, rightTrigger);
            }

            @Override
            public void onAim(int x, int y) {
                sender.setAim(x, y);
                showAim(x, y);
            }
        });
        steeringButton.setEnabled(motion.isAvailable());
        pedalsButton.setEnabled(motion.isAvailable());
        aimButton.setEnabled(motion.isAimAvailable());
        steeringButton.setOnClickListener(view -> motion.setSteeringOn(!motion.isSteeringOn()));
        pedalsButton.setOnClickListener(view -> motion.setPedalsOn(!motion.isPedalsOn()));
        aimButton.setOnClickListener(view -> motion.setAimOn(!motion.isAimOn()));
        showSteering(0);
        showPedals(0, 0);
        showAim(0, 0);
    }

    private void showAim(int x, int y) {
        String text = "Gyro aim: off";
        if (motion.isAimOn()) {
            text = "Aim: " + Math.min(100, Math.round(Math.hypot(x, y))) + "%";
        }
        show(aimButton, text);
    }

    private void showSteering(int percent) {
        String text = "Tilt steering: off";
        if (motion.isSteeringOn()) {
            String side = percent < 0 ? "left " : percent > 0 ? "right " : "";
            text = "Steering: " + side + Math.abs(percent) + "%";
        }
        show(steeringButton, text);
    }

    private void showPedals(int leftTrigger, int rightTrigger) {
        String text = "Tilt pedals: off";
        if (motion.isPedalsOn()) {
            String trigger = leftTrigger > 0 ? "LT " : rightTrigger > 0 ? "RT " : "";
            text = "Pedals: " + trigger + Math.max(leftTrigger, rightTrigger) * 100 / 255 + "%";
        }
        show(pedalsButton, text);
    }

    private static void show(Button button, String text) {
        // the sensor reports often, only redraw on a change
        if (!text.contentEquals(button.getText())) {
            button.setText(text);
        }
    }

    private void startSending() {
        String address = host.getText().toString();
        sending = true;
        showLink();
        connect.setText("Disconnect");
        status.setText(describe(GamepadSender.NO_ANSWER, address));
        GamepadSender.Listener listener = new GamepadSender.Listener() {
            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> stopSending("Cannot send: " + e.getMessage()));
            }

            @Override
            public void onVibration(int largeMotor, int smallMotor) {
                rumble.set(largeMotor, smallMotor);
            }

            @Override
            public void onPlayer(int player) {
                runOnUiThread(() -> {
                    if (sending) { // may arrive after Disconnect
                        status.setText(describe(player, address));
                    }
                });
            }
        };
        if (usb) {
            sender.startUsb(listener);
        } else {
            sender.start(address, listener);
        }
    }

    private String describe(int player, String address) {
        if (player == 0) {
            return "No free player, 4 at most";
        }
        if (player > 0) {
            return "Player " + player + (usb ? " over USB" : " on Wi-Fi");
        }
        return usb ? "Waiting for the PC" : "Sending to " + address;
    }

    private void stopSending(String message) {
        sender.stop();
        sending = false;
        showLink();
        connect.setText("Connect");
        status.setText(message);
    }

    private static String format(String name, int angle, int strength) {
        return name + "  angle " + angle + "  strength " + strength;
    }
}
