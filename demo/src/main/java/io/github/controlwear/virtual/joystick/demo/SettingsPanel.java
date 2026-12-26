package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

/** The settings, shown over the controls. Changes apply at once and are remembered. */
class SettingsPanel {

    private static final String PREF_SHOW_VALUES = "values_show";
    private static final String PREF_SHOW_LATENCY = "latency_show";
    private static final String PREF_INVERT_STEERING = "tilt_invert_steering";
    private static final String PREF_INVERT_PEDALS = "tilt_invert_pedals";
    private static final String PREF_DEAD_ZONE = "gyro_dead_zone";
    private static final String PREF_SENSITIVITY = "gyro_sensitivity";
    private static final String PREF_INVERT_X = "gyro_invert_x";
    private static final String PREF_INVERT_Y = "gyro_invert_y";
    private static final String PREF_TARGET = "gyro_target";
    /** Followed by the direction, 0 to 3. */
    private static final String PREF_KEY = "gyro_key_";
    /** Followed by the axis, 0 to 2. */
    private static final String PREF_DRIFT = "gyro_drift_";

    private static final int SENSITIVITY_STEP = 25; // in percent

    private static final String[] TARGET_NAMES = {"Right stick", "Left stick", "Buttons"};

    /** In the order of {@link GamepadSender.Key}. */
    private static final String[] KEY_NAMES = {"A", "B", "X", "Y", "LB", "RB", "LT", "RT", "Back",
            "Start", "D-pad up", "D-pad down", "D-pad left", "D-pad right", "L3", "R3"};

    private final Activity activity;
    private final SharedPreferences preferences;
    private final MotionControls motion;
    private final GyroMap map;
    private final GamepadSender sender;
    private final View panel;
    private final LatencyLine latency;
    private int deadZone, sensitivity;
    private boolean invertX, invertY, invertSteering, invertPedals;

    SettingsPanel(Activity activity, SharedPreferences preferences, MotionControls motion,
                      GyroMap map, GamepadSender sender, LatencyLine latency) {
        this.activity = activity;
        this.preferences = preferences;
        this.motion = motion;
        this.map = map;
        this.sender = sender;
        this.latency = latency;
        panel = activity.findViewById(R.id.settings);
        activity.findViewById(R.id.close_settings).setOnClickListener(view -> close());
        bindLiveValues();
        bindTilt();
        bindTuning();
        bindMapping();
        bindCalibration();
    }

    void open() {
        panel.setVisibility(View.VISIBLE);
    }

    /** Returns false if it was not open. */
    boolean close() {
        if (panel.getVisibility() != View.VISIBLE) {
            return false;
        }
        panel.setVisibility(View.GONE);
        // the keyboard of the address field goes with it
        InputMethodManager keyboard =
                (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(panel.getWindowToken(), 0);
        return true;
    }

    private void bindLiveValues() {
        View values = find(R.id.live_values);
        boolean show = preferences.getBoolean(PREF_SHOW_VALUES, true);
        values.setVisibility(show ? View.VISIBLE : View.GONE);
        bindSwitch(R.id.show_values, show, on -> {
            values.setVisibility(on ? View.VISIBLE : View.GONE);
            preferences.edit().putBoolean(PREF_SHOW_VALUES, on).apply();
            applyLatency();
        });
        bindSwitch(R.id.show_latency, preferences.getBoolean(PREF_SHOW_LATENCY, false), on -> {
            preferences.edit().putBoolean(PREF_SHOW_LATENCY, on).apply();
            applyLatency();
        });
        applyLatency();
    }

    /** The latency is one of the live values, and can only be switched with them shown. */
    private void applyLatency() {
        boolean values = preferences.getBoolean(PREF_SHOW_VALUES, true);
        boolean on = values && preferences.getBoolean(PREF_SHOW_LATENCY, false);
        find(R.id.show_latency).setEnabled(values);
        latency.setOn(on);
    }

    private void bindTilt() {
        invertSteering = preferences.getBoolean(PREF_INVERT_STEERING, false);
        invertPedals = preferences.getBoolean(PREF_INVERT_PEDALS, false);
        motion.setTiltInvert(invertSteering, invertPedals);

        bindSwitch(R.id.invert_steering, invertSteering, on -> {
            invertSteering = on;
            motion.setTiltInvert(invertSteering, invertPedals);
            preferences.edit().putBoolean(PREF_INVERT_STEERING, on).apply();
        });
        bindSwitch(R.id.invert_pedals, invertPedals, on -> {
            invertPedals = on;
            motion.setTiltInvert(invertSteering, invertPedals);
            preferences.edit().putBoolean(PREF_INVERT_PEDALS, on).apply();
        });
    }

    private void bindTuning() {
        deadZone = preferences.getInt(PREF_DEAD_ZONE, MotionControls.AIM_DEAD_ZONE);
        sensitivity = preferences.getInt(PREF_SENSITIVITY, 100);
        invertX = preferences.getBoolean(PREF_INVERT_X, false);
        invertY = preferences.getBoolean(PREF_INVERT_Y, false);

        bindSlider(R.id.dead_zone, deadZone, progress -> deadZone = progress);
        bindSlider(R.id.sensitivity, sensitivity / SENSITIVITY_STEP - 1,
                progress -> sensitivity = (progress + 1) * SENSITIVITY_STEP);

        bindSwitch(R.id.invert_x, invertX, on -> {
            invertX = on;
            applyTuning();
        });
        bindSwitch(R.id.invert_y, invertY, on -> {
            invertY = on;
            applyTuning();
        });
        applyTuning();
    }

    private interface Choice {
        void choose(int position);
    }

    private interface Toggle {
        void set(boolean on);
    }

    private void bindSwitch(int id, boolean on, Toggle toggle) {
        Switch view = activity.findViewById(id);
        view.setChecked(on);
        view.setOnCheckedChangeListener((button, checked) -> toggle.set(checked));
    }

    private void bindSlider(int id, int progress, Choice choice) {
        SeekBar slider = activity.findViewById(id);
        slider.setProgress(progress);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                choice.choose(value);
                applyTuning();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    private void applyTuning() {
        this.<TextView>find(R.id.dead_zone_label)
                .setText("Dead zone: ignore turns slower than " + deadZone + "° per second");
        this.<TextView>find(R.id.sensitivity_label).setText("Sensitivity: " + sensitivity + "%");
        motion.setAimTuning(deadZone, MotionControls.FULL_AIM * 100 / sensitivity, invertX, invertY);
        preferences.edit()
                .putInt(PREF_DEAD_ZONE, deadZone)
                .putInt(PREF_SENSITIVITY, sensitivity)
                .putBoolean(PREF_INVERT_X, invertX)
                .putBoolean(PREF_INVERT_Y, invertY)
                .apply();
    }

    private void bindMapping() {
        map.target = GyroMap.Target.valueOf(
                preferences.getString(PREF_TARGET, map.target.name()));
        View buttons = find(R.id.buttons_map);
        buttons.setVisibility(map.target == GyroMap.Target.BUTTONS ? View.VISIBLE : View.GONE);
        bindList(R.id.target, TARGET_NAMES, map.target.ordinal(), position -> {
            map.target = GyroMap.Target.values()[position];
            buttons.setVisibility(map.target == GyroMap.Target.BUTTONS ? View.VISIBLE : View.GONE);
            preferences.edit().putString(PREF_TARGET, map.target.name()).apply();
        });

        bindKey(R.id.key_left, GyroMap.LEFT);
        bindKey(R.id.key_right, GyroMap.RIGHT);
        bindKey(R.id.key_up, GyroMap.UP);
        bindKey(R.id.key_down, GyroMap.DOWN);
    }

    private void bindKey(int id, int direction) {
        map.buttons[direction] = GamepadSender.Key.valueOf(
                preferences.getString(PREF_KEY + direction, map.buttons[direction].name()));
        bindList(id, KEY_NAMES, map.buttons[direction].ordinal(), position -> {
            map.buttons[direction] = GamepadSender.Key.values()[position];
            preferences.edit().putString(PREF_KEY + direction, map.buttons[direction].name()).apply();
        });
    }

    private void bindList(int id, String[] names, int selected, Choice choice) {
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        Spinner list = activity.findViewById(id);
        list.setAdapter(adapter);
        list.setSelection(selected);
        list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long row) {
                choice.choose(position);
                // whatever was moved or pressed before is let go, the next reading sets it again
                map.apply(0, 0, sender);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void bindCalibration() {
        motion.setDrift(preferences.getFloat(PREF_DRIFT + 0, 0),
                preferences.getFloat(PREF_DRIFT + 1, 0), preferences.getFloat(PREF_DRIFT + 2, 0));
        Button calibrate = activity.findViewById(R.id.calibrate);
        TextView status = activity.findViewById(R.id.calibrate_status);
        calibrate.setEnabled(motion.isAimAvailable());
        calibrate.setOnClickListener(view -> {
            calibrate.setEnabled(false);
            status.setText("Calibrating, do not touch the phone…");
            motion.calibrate(drift -> {
                calibrate.setEnabled(true);
                if (drift == null) {
                    status.setText("The phone moved, try again on a table");
                    return;
                }
                status.setText("Calibrated");
                preferences.edit()
                        .putFloat(PREF_DRIFT + 0, drift[0])
                        .putFloat(PREF_DRIFT + 1, drift[1])
                        .putFloat(PREF_DRIFT + 2, drift[2])
                        .apply();
            });
        });
    }

    private <T extends View> T find(int id) {
        return activity.findViewById(id);
    }
}
