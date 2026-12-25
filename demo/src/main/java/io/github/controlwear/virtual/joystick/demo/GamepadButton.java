package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.TextView;

/**
 * A button which reports when it is pressed and released, unlike a regular button which only
 * reports clicks. Several of them can be held at the same time.
 */
public class GamepadButton extends TextView {

    interface OnPressListener {
        void onPress(boolean down);
    }

    private static final int COLOR_RELEASED = Color.DKGRAY;
    private static final int COLOR_PRESSED = Color.GRAY;

    private final GradientDrawable shape = new GradientDrawable();
    private final OwnFinger finger = new OwnFinger();
    private boolean down;
    private OnPressListener listener;

    public GamepadButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        setGravity(Gravity.CENTER);
        // fully rounded ends: square buttons are circles, wider ones are pills
        shape.setCornerRadius(1000);
        shape.setColor(COLOR_RELEASED);
        setBackground(shape);
    }

    void setOnPressListener(OnPressListener listener) {
        this.listener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        press(finger.indexIn(this, event) >= 0);
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            performClick();
        }
        return true;
    }

    private void press(boolean pressed) {
        if (pressed == down) {
            return;
        }
        down = pressed;
        shape.setColor(down ? COLOR_PRESSED : COLOR_RELEASED);
        if (listener != null) {
            listener.onPress(down);
        }
    }
}
