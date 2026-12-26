package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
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

    /** Of the width, how much a text may take before it is made smaller. */
    private static final float TEXT_ROOM = 0.85f;

    private final GradientDrawable shape = new GradientDrawable();
    private final CharSequence ownText; // as in the layout
    private final ColorStateList ownTextColor;
    private final float ownTextSize;
    private int releasedColor = COLOR_RELEASED, pressedColor = COLOR_PRESSED;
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
        setMaxLines(1);
        ownText = getText();
        ownTextColor = getTextColors();
        ownTextSize = getTextSize();
    }

    /**
     * @param color of the button, {@link Look#ORIGINAL} for its own
     * @param textColor the same for the text
     * @param text empty for its own
     */
    void setLook(int color, int textColor, String text) {
        releasedColor = color == Look.ORIGINAL ? COLOR_RELEASED : color;
        pressedColor = color == Look.ORIGINAL ? COLOR_PRESSED : Look.pressed(color);
        shape.setColor(down ? pressedColor : releasedColor);
        if (textColor == Look.ORIGINAL) {
            setTextColor(ownTextColor);
        } else {
            setTextColor(textColor);
        }
        setText(text.isEmpty() ? ownText : text);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float room = MeasureSpec.getSize(widthMeasureSpec) * TEXT_ROOM;
        float needed = getPaint().measureText(getText().toString()) * ownTextSize / getTextSize();
        float size = room > 0 && needed > room ? ownTextSize * room / needed : ownTextSize;
        if (size != getTextSize()) {
            setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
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
        shape.setColor(down ? pressedColor : releasedColor);
        if (listener != null) {
            listener.onPress(down);
        }
    }
}
