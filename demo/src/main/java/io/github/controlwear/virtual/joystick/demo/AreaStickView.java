package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import io.github.controlwear.virtual.joystick.android.JoystickView;

/**
 * A floating joystick: its circle appears where the thumb lands in the area of the view, and
 * the knob moves from there. It reports like a {@link JoystickView}, only when something changes.
 * While not touched, a faint circle with a letter shows which stick it is.
 * <p>
 * The circle may reach over the edges of the area, so the parent must not clip its children.
 */
public class AreaStickView extends View {

    /** Of the size of a stick, the radius of its circle and of its knob, as a fixed one. */
    private static final float CIRCLE = ControlLayout.STICK_CIRCLE, KNOB = 0.125f;

    private static final int LETTER_COLOR = 0x38FFFFFF, RING_COLOR = 0x28FFFFFF;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final OwnFinger finger = new OwnFinger();
    private JoystickView.OnMoveListener listener;
    private String letter = "";
    private float size; // of the stick, in pixels
    private boolean follow;
    private int circleColor, knobColor;
    private boolean held;
    private float centreX, centreY, knobX, knobY; // while held

    public AreaStickView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void setOnMoveListener(JoystickView.OnMoveListener listener) {
        this.listener = listener;
    }

    void setLetter(String letter) {
        this.letter = letter;
    }

    /**
     * @param size of the stick in pixels, as the width of a fixed one
     * @param follow whether the circle is dragged along by a thumb which goes past its edge
     */
    void setStick(float size, boolean follow) {
        this.size = size;
        this.follow = follow;
        invalidate();
    }

    void setColors(int circle, int knob) {
        circleColor = circle;
        knobColor = knob;
        invalidate();
    }

    /** Transparency then applies to what is drawn, a layer would cut off the circle. */
    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int index = finger.indexIn(this, event);
        if (index < 0) {
            if (held) {
                held = false;
                report(0, 0);
            }
        } else {
            float x = event.getX(index), y = event.getY(index);
            if (!held) {
                held = true;
                centreX = x;
                centreY = y;
            }
            float radius = size * CIRCLE;
            float[] moved = move(centreX, centreY, x, y, radius, follow);
            centreX = moved[0];
            centreY = moved[1];
            knobX = moved[2];
            knobY = moved[3];
            report(angle(knobX - centreX, knobY - centreY),
                    strength(knobX - centreX, knobY - centreY, radius));
        }
        invalidate();
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            performClick();
        }
        return true;
    }

    private void report(int angle, int strength) {
        if (listener != null) {
            listener.onMove(angle, strength);
        }
    }

    /**
     * Where the circle and the knob are for a thumb. The knob stays in the circle: past its
     * edge either the knob stops there, or the circle comes along.
     *
     * @return x and y of the centre of the circle, then of the knob
     */
    static float[] move(float centreX, float centreY, float x, float y, float radius,
                        boolean follow) {
        float dx = x - centreX, dy = y - centreY;
        float distance = (float) Math.hypot(dx, dy);
        if (distance <= radius) {
            return new float[]{centreX, centreY, x, y};
        }
        float reachX = dx / distance * radius, reachY = dy / distance * radius;
        return follow ? new float[]{x - reachX, y - reachY, x, y}
                : new float[]{centreX, centreY, centreX + reachX, centreY + reachY};
    }

    /** Counter-clockwise from the right in degrees, from 0 to 359, y growing downwards. */
    static int angle(float dx, float dy) {
        int angle = (int) Math.toDegrees(Math.atan2(-dy, dx));
        return angle < 0 ? angle + 360 : angle;
    }

    /** In percent of the radius. */
    static int strength(float dx, float dy, float radius) {
        return radius <= 0 ? 0 : (int) Math.min(100, Math.round(100 * Math.hypot(dx, dy) / radius));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float middleX = getWidth() / 2f, middleY = getHeight() / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(LETTER_COLOR);
        paint.setTextSize(size * 0.3f);
        canvas.drawText(letter, middleX, middleY - (paint.ascent() + paint.descent()) / 2, paint);
        if (held) {
            paint.setColor(circleColor);
            canvas.drawCircle(centreX, centreY, size * CIRCLE, paint);
            paint.setColor(knobColor);
            canvas.drawCircle(knobX, knobY, size * KNOB, paint);
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(size / 100);
            paint.setColor(RING_COLOR);
            canvas.drawCircle(middleX, middleY, size * CIRCLE, paint);
        }
    }
}
