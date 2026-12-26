package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A small box over the controls with the position of the sticks, what the motion controls do and,
 * if asked for, the latency.
 * The button on its right is double tapped to change between two ways: the box can be dragged
 * and stays where it was left, or touches go through it to the controls below.
 */
public class LiveValuesView extends LinearLayout {

    static final int LEFT_STICK = 0, RIGHT_STICK = 1;
    static final int STEERING = 0, PEDALS = 1, AIM = 2;

    private static final String PREF_X = "values_x";
    private static final String PREF_Y = "values_y";
    private static final String PREF_LOCKED = "values_locked";

    /** Of the box while touches go through it, so the controls below can be seen. */
    private static final float LOCKED_ALPHA = 0.4f;

    private final OwnFinger finger = new OwnFinger();
    private final String[] sticks = {"", ""};
    private final String[] motion = new String[3]; // null while switched off
    private String latency; // null while not measured
    private TextView text;
    private ImageView button;
    private SharedPreferences preferences;
    private boolean locked; // touches go through
    private boolean dragging;
    private float grabX, grabY; // where the finger took hold, in the box

    public LiveValuesView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        text = findViewById(R.id.values_text);
        button = findViewById(R.id.values_lock);
        GestureDetector taps = new GestureDetector(getContext(),
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent event) {
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent event) {
                        setLocked(!locked);
                        preferences.edit().putBoolean(PREF_LOCKED, locked).apply();
                        return true;
                    }
                });
        button.setOnTouchListener((view, event) -> taps.onTouchEvent(event));
        showLock();
    }

    /** Puts the box back as it was left, and remembers how it is changed. */
    void remember(SharedPreferences preferences) {
        this.preferences = preferences;
        setTranslationX(preferences.getFloat(PREF_X, 0));
        setTranslationY(preferences.getFloat(PREF_Y, 0));
        setLocked(preferences.getBoolean(PREF_LOCKED, false));
    }

    private void setLocked(boolean locked) {
        this.locked = locked;
        dragging = false;
        showLock();
    }

    private void showLock() {
        text.setAlpha(locked ? LOCKED_ALPHA : 1);
        button.setImageResource(locked ? R.drawable.ic_lock : R.drawable.ic_move);
        button.setContentDescription(locked
                ? "Live values let touches through, double tap to move them"
                : "Live values can be dragged, double tap to let touches through");
    }

    void setStick(int stick, String value) {
        sticks[stick] = value;
        showValues();
    }

    /** @param value what to show, or null to leave it out */
    void setMotion(int control, String value) {
        motion[control] = value;
        showValues();
    }

    /** @param value what to show, or null to leave it out */
    void setLatency(String value) {
        latency = value;
        showValues();
    }

    private void showValues() {
        StringBuilder values = new StringBuilder(sticks[LEFT_STICK]).append('\n').append(sticks[RIGHT_STICK]);
        String separator = "\n";
        for (String value : motion) {
            if (value != null) {
                values.append(separator).append(value);
                separator = "   ";
            }
        }
        if (latency != null) {
            values.append('\n').append(latency);
        }
        // the sensors report often, only redraw on a change
        if (!text.getText().toString().equals(values.toString())) {
            text.setText(values);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (locked) {
            return false; // the controls below get the touch
        }
        int index = finger.indexIn(this, event);
        if (index < 0) {
            if (dragging) {
                preferences.edit()
                        .putFloat(PREF_X, getTranslationX())
                        .putFloat(PREF_Y, getTranslationY())
                        .apply();
            }
            dragging = false;
        } else if (!dragging) {
            dragging = true;
            grabX = event.getX(index);
            grabY = event.getY(index);
        } else {
            setTranslationX(getTranslationX() + event.getX(index) - grabX);
            setTranslationY(getTranslationY() + event.getY(index) - grabY);
            keepOnScreen();
        }
        return true;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        keepOnScreen(); // it grows and shrinks, and the screen may differ from last time
    }

    private void keepOnScreen() {
        View parent = (View) getParent();
        setTranslationX(Math.max(-getLeft(), Math.min(getTranslationX(), parent.getWidth() - getRight())));
        setTranslationY(Math.max(-getTop(), Math.min(getTranslationY(), parent.getHeight() - getBottom())));
    }
}
