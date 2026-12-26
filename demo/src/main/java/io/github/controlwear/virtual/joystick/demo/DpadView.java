package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.EnumSet;

/**
 * A directional pad. It is a single view, so the thumb can slide from one direction to
 * another, and hold two of them for a diagonal.
 */
public class DpadView extends View {

    interface OnDirectionListener {
        /** Called for each direction which is pressed or released. */
        void onDirection(GamepadSender.Key direction, boolean down);
    }

    /** Touches closer to the centre than this part of the width press nothing. */
    private static final float DEAD_ZONE = 0.12f;

    private static final GamepadSender.Key[] DIRECTIONS = {
            GamepadSender.Key.UP, GamepadSender.Key.DOWN, GamepadSender.Key.LEFT, GamepadSender.Key.RIGHT};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final EnumSet<GamepadSender.Key> held = EnumSet.noneOf(GamepadSender.Key.class);
    private final OwnFinger finger = new OwnFinger();
    private OnDirectionListener listener;
    private int color = Color.DKGRAY, pressedColor = Color.GRAY;

    public DpadView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setOnDirectionListener(OnDirectionListener listener) {
        this.listener = listener;
    }

    /** @param chosen {@link Look#ORIGINAL} for the one of the buttons */
    void setColor(int chosen) {
        color = chosen == Look.ORIGINAL ? Color.DKGRAY : chosen;
        pressedColor = chosen == Look.ORIGINAL ? Color.GRAY : Look.pressed(chosen);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int index = finger.indexIn(this, event);
        update(index < 0 ? EnumSet.noneOf(GamepadSender.Key.class)
                : directionsAt(event.getX(index), event.getY(index)));
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            performClick();
        }
        return true;
    }

    /** The circle around the centre is split in 8 equal sectors, every second one a diagonal. */
    private EnumSet<GamepadSender.Key> directionsAt(float x, float y) {
        EnumSet<GamepadSender.Key> directions = EnumSet.noneOf(GamepadSender.Key.class);
        float dx = x - getWidth() / 2f;
        float dy = getHeight() / 2f - y; // positive is up
        if (Math.hypot(dx, dy) < getWidth() * DEAD_ZONE) {
            return directions;
        }

        // 0 is right, then counter-clockwise: 1 up-right, 2 up, ... 7 down-right
        int sector = ((int) Math.round(Math.toDegrees(Math.atan2(dy, dx)) / 45) + 8) % 8;
        if (sector >= 1 && sector <= 3) directions.add(GamepadSender.Key.UP);
        if (sector >= 5) directions.add(GamepadSender.Key.DOWN);
        if (sector >= 3 && sector <= 5) directions.add(GamepadSender.Key.LEFT);
        if (sector <= 1 || sector == 7) directions.add(GamepadSender.Key.RIGHT);
        return directions;
    }

    private void update(EnumSet<GamepadSender.Key> directions) {
        for (GamepadSender.Key key : DIRECTIONS) {
            boolean down = directions.contains(key);
            if (down != held.contains(key)) {
                if (down) {
                    held.add(key);
                } else {
                    held.remove(key);
                }
                if (listener != null) {
                    listener.onDirection(key, down);
                }
                invalidate();
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float arm = w / 3;
        float corner = arm / 5;

        paint.setColor(color);
        canvas.drawRoundRect(arm, 0, 2 * arm, h, corner, corner, paint);
        canvas.drawRoundRect(0, h / 2 - arm / 2, w, h / 2 + arm / 2, corner, corner, paint);

        paint.setColor(pressedColor);
        for (GamepadSender.Key key : held) {
            switch (key) {
                case UP:
                    canvas.drawRoundRect(arm, 0, 2 * arm, h / 2 - arm / 2, corner, corner, paint);
                    break;
                case DOWN:
                    canvas.drawRoundRect(arm, h / 2 + arm / 2, 2 * arm, h, corner, corner, paint);
                    break;
                case LEFT:
                    canvas.drawRoundRect(0, h / 2 - arm / 2, arm, h / 2 + arm / 2, corner, corner, paint);
                    break;
                case RIGHT:
                    canvas.drawRoundRect(2 * arm, h / 2 - arm / 2, w, h / 2 + arm / 2, corner, corner, paint);
                    break;
                default:
                    break;
            }
        }
    }
}
