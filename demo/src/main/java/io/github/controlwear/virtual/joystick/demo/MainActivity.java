package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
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

    /** Without an answer for this long the lights show a problem, the app still trying. */
    private static final int GIVE_UP_AFTER = 5000; // in milliseconds

    private GamepadSender sender;
    private boolean sending;
    private boolean usb;
    private int attempt; // of connecting, to ignore what arrives late from an earlier one
    private Rumble rumble;
    private MotionControls motion;
    private final GyroMap gyroMap = new GyroMap();
    private SettingsPanel settings;
    private LayoutEditor editor;
    private LiveValuesView values;
    private LatencyLine latency;
    private EditText host;
    private Button link, connect;
    private TextView status; // in the settings, the screen with the controls has the lights
    private PlayerLedsView leds;
    private ImageView linkIcon;

    private final Runnable noAnswer = () -> {
        leds.show(PlayerLedsView.PROBLEM);
        status.setText("No answer from " + (usb ? "the PC" : host.getText()) + ", still trying");
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);
        rumble = new Rumble(this);
        sender = new GamepadSender(phoneId());

        values = findViewById(R.id.live_values);
        values.remember(getPreferences(MODE_PRIVATE));
        latency = new LatencyLine(values);
        bindStick("L", R.id.left_stick, R.id.left_area, LiveValuesView.LEFT_STICK, sender::setLeft);
        bindStick("R", R.id.right_stick, R.id.right_area, LiveValuesView.RIGHT_STICK,
                sender::setRight);
        bindButtons();
        this.<DpadView>findViewById(R.id.dpad).setOnDirectionListener(sender::setKey);
        bindConnection();
        bindMotion();
        settings = new SettingsPanel(this, getPreferences(MODE_PRIVATE), motion, gyroMap, sender,
                latency);
        findViewById(R.id.open_settings).setOnClickListener(view -> settings.open());
        bindLayout();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        editor.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (editor.isEditing()) {
            editor.cancel();
        } else if (!settings.close()) {
            super.onBackPressed();
        }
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
        if (!editor.isEditing()) {
            motion.resume();
        }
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

    private void bindLayout() {
        ControlsView controls = findViewById(R.id.controls);
        editor = new LayoutEditor(this, new LayoutStore(getPreferences(MODE_PRIVATE)), controls,
                new LayoutEditor.Listener() {
                    private boolean valuesHidden; // by editing, to be shown again

                    @Override
                    public void onEditStart() {
                        motion.pause(); // tilting the phone would still be sent
                        valuesHidden = values.getVisibility() == View.VISIBLE;
                        values.setVisibility(View.GONE);
                    }

                    @Override
                    public void onLayoutUsed(ControlLayout layout) {
                        if (valuesHidden) {
                            values.setVisibility(View.VISIBLE);
                            valuesHidden = false;
                        }
                        switchOffHidden(layout);
                        motion.resume();
                    }
                });
    }

    /** Motion without its button could not be switched off any more. */
    private void switchOffHidden(ControlLayout layout) {
        if (motion.isSteeringOn() && layout.isHidden(ControlLayout.Control.STEERING)) {
            findViewById(R.id.tilt_steering).performClick();
        }
        if (motion.isPedalsOn() && layout.isHidden(ControlLayout.Control.PEDALS)) {
            findViewById(R.id.tilt_pedals).performClick();
        }
        if (motion.isAimOn() && layout.isHidden(ControlLayout.Control.AIM)) {
            findViewById(R.id.gyro_aim).performClick();
        }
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

    /** A joystick has a view for when it is fixed, and one for when it floats. */
    private void bindStick(String name, int stickId, int areaId, int readout,
                           JoystickView.OnMoveListener target) {
        values.setStick(readout, format(name, 0, 0));

        JoystickView.OnMoveListener listener = (angle, strength) -> {
            values.setStick(readout, format(name, angle, strength));
            target.onMove(angle, strength);
        };
        this.<JoystickView>findViewById(stickId).setOnMoveListener(listener, LOOP_INTERVAL);
        this.<AreaStickView>findViewById(areaId).setOnMoveListener(listener);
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
        status = findViewById(R.id.settings_status);
        leds = findViewById(R.id.player_leds);
        linkIcon = findViewById(R.id.link_icon);
        status.setText("Not connected");

        SharedPreferences preferences = getPreferences(MODE_PRIVATE);
        host.setText(preferences.getString(PREF_HOST, ""));
        usb = preferences.getBoolean(PREF_USB, false);
        showLink();
        link.setOnClickListener(view -> switchLink());
        connect.setOnClickListener(view -> {
            if (sending) {
                disconnect();
            } else {
                connect();
            }
        });

        // the same from the screen with the controls: the icon changes the kind of connection,
        // the lights are tapped to connect and held to disconnect
        linkIcon.setOnClickListener(view -> switchLink());
        leds.setOnClickListener(view -> {
            if (!sending || leds.isProblem()) { // otherwise connected, or about to be
                connect();
            }
        });
        leds.setOnLongClickListener(view -> {
            if (!sending) {
                return false; // a long tap connects too
            }
            disconnect();
            return true;
        });
    }

    /** Over Wi-Fi the address of the PC is needed, which is entered in the settings. */
    private void connect() {
        if (!usb && host.getText().length() == 0) {
            status.setText("Enter the PC IP address");
            showPlayer(PlayerLedsView.PROBLEM);
        } else {
            getPreferences(MODE_PRIVATE).edit().putString(PREF_HOST, host.getText().toString())
                    .apply();
            startSending();
        }
    }

    private void disconnect() {
        stopSending("Not connected", PlayerLedsView.OFF);
    }

    /** Between USB and Wi-Fi, connecting again if it was connected or trying to. */
    private void switchLink() {
        boolean again = sending;
        if (again) {
            disconnect();
        }
        usb = !usb;
        getPreferences(MODE_PRIVATE).edit().putBoolean(PREF_USB, usb).apply();
        status.setText("Not connected");
        showPlayer(PlayerLedsView.OFF); // no longer the problem of the other kind
        showLink();
        if (again) {
            connect();
        }
    }

    /** The address is only needed over Wi-Fi, and neither can change while connected. */
    private void showLink() {
        link.setText(usb ? "USB" : "Wi-Fi");
        link.setEnabled(!sending);
        host.setEnabled(!sending && !usb);
        linkIcon.setImageResource(usb ? R.drawable.ic_usb : R.drawable.ic_wifi);
        linkIcon.setContentDescription("Connection: " + link.getText());
    }

    /** @param player a player or a state of {@link PlayerLedsView} */
    private void showPlayer(int player) {
        leds.removeCallbacks(noAnswer);
        if (player == PlayerLedsView.CONNECTING) {
            leds.postDelayed(noAnswer, GIVE_UP_AFTER);
        }
        leds.show(player);
    }

    private void bindMotion() {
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
                gyroMap.apply(x, y, sender);
                showAim(x, y);
            }
        });
        ImageButton steering = button(R.id.tilt_steering, motion.isAvailable());
        steering.setOnClickListener(view -> {
            motion.setSteeringOn(!motion.isSteeringOn());
            view.setActivated(motion.isSteeringOn());
        });
        ImageButton pedals = button(R.id.tilt_pedals, motion.isAvailable());
        pedals.setOnClickListener(view -> {
            motion.setPedalsOn(!motion.isPedalsOn());
            view.setActivated(motion.isPedalsOn());
        });
        ImageButton aim = button(R.id.gyro_aim, motion.isAimAvailable());
        aim.setOnClickListener(view -> {
            motion.setAimOn(!motion.isAimOn());
            view.setActivated(motion.isAimOn());
        });
        button(R.id.recenter, motion.isAvailable()).setOnClickListener(view -> motion.recenter());
        showSteering(0);
        showPedals(0, 0);
        showAim(0, 0);
    }

    /** An icon button, disabled and so shown faded if the phone lacks the sensor for it. */
    private ImageButton button(int id, boolean available) {
        ImageButton button = findViewById(id);
        button.setEnabled(available);
        return button;
    }

    private void showAim(int x, int y) {
        values.setMotion(LiveValuesView.AIM, motion.isAimOn()
                ? "Aim " + Math.min(100, Math.round(Math.hypot(x, y))) + "%" : null);
    }

    private void showSteering(int percent) {
        String side = percent < 0 ? "L " : percent > 0 ? "R " : "";
        values.setMotion(LiveValuesView.STEERING, motion.isSteeringOn()
                ? "Steer " + side + Math.abs(percent) + "%" : null);
    }

    private void showPedals(int leftTrigger, int rightTrigger) {
        String trigger = leftTrigger > 0 ? "LT " : rightTrigger > 0 ? "RT " : "";
        values.setMotion(LiveValuesView.PEDALS, motion.isPedalsOn()
                ? "Pedal " + trigger + Math.max(leftTrigger, rightTrigger) * 100 / 255 + "%" : null);
    }

    private void startSending() {
        String address = host.getText().toString();
        int current = ++attempt;
        sending = true;
        showLink();
        connect.setText("Disconnect");
        latency.disconnected(); // until the receiver answers
        leds.setSlow(false);
        showPlayer(PlayerLedsView.CONNECTING);
        status.setText(describe(GamepadSender.NO_ANSWER, address));
        GamepadSender.Listener listener = new GamepadSender.Listener() {
            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> {
                    if (sending && current == attempt) {
                        stopSending("Cannot send: " + e.getMessage(), PlayerLedsView.PROBLEM);
                    }
                });
            }

            @Override
            public void onVibration(int largeMotor, int smallMotor) {
                rumble.set(largeMotor, smallMotor);
            }

            @Override
            public void onPlayer(int player) {
                runOnUiThread(() -> {
                    if (sending && current == attempt) { // may arrive after Disconnect
                        latency.setPlayer(player);
                        leds.setSlow(latency.isHigh());
                        showPlayer(player);
                        status.setText(describe(player, address));
                    }
                });
            }

            @Override
            public void onLatency(long nanos) {
                runOnUiThread(() -> {
                    if (sending && current == attempt) {
                        latency.add(nanos);
                        leds.setSlow(latency.isHigh());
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

    private void stopSending(String message, int lights) {
        sender.stop();
        sending = false;
        showLink();
        connect.setText("Connect");
        latency.disconnected();
        leds.setSlow(false);
        showPlayer(lights);
        status.setText(message);
    }

    private static String format(String name, int angle, int strength) {
        return name + "  angle " + angle + "  strength " + strength;
    }
}
