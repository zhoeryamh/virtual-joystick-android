package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/**
 * Four small squares showing the state of the connection, like the lights of a game controller:
 * <ul>
 * <li>all dark: not connected,</li>
 * <li>all blinking yellow: connecting, or reconnecting,</li>
 * <li>one green: the player the phone is, the first square for player 1 and so on,</li>
 * <li>one blinking red: that player, while the latency is high,</li>
 * <li>all blinking red: no answer from the receiver, all the players taken, or nothing can be
 * sent.</li>
 * </ul>
 */
public class PlayerLedsView extends View {

    /** The states, besides a player from 1 to 4. */
    static final int OFF = -2;
    static final int CONNECTING = GamepadSender.NO_ANSWER;
    static final int PROBLEM = 0; // also what the receiver says without a free player

    private static final int COUNT = 4;

    private static final int SIZE = 12, GAP = 10; // in dp
    private static final int GLOW = 3; // in dp, around a lit square

    private static final int BLINK = 400; // in milliseconds, lit and dark for as long

    private static final int COLOR_OFF = Color.rgb(0x50, 0x50, 0x50);
    private static final int COLOR_PLAYER = Color.rgb(0x00, 0xE6, 0x76);
    private static final int COLOR_CONNECTING = Color.rgb(0xFF, 0xD6, 0x00);
    private static final int COLOR_PROBLEM = Color.rgb(0xFF, 0x52, 0x52);
    private static final int GLOW_ALPHA = 0x50;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private int state = OFF;
    private boolean slow; // the latency is high

    public PlayerLedsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        describe();
    }

    boolean isProblem() {
        return state == PROBLEM;
    }

    /** @param state a player from 1 to 4, {@link #OFF}, {@link #CONNECTING} or {@link #PROBLEM} */
    void show(int state) {
        if (state != this.state) {
            this.state = state;
            describe();
            invalidate();
        }
    }

    /** Whether the latency is high, shown while there is a player. */
    void setSlow(boolean slow) {
        if (slow != this.slow) {
            this.slow = slow;
            describe();
            invalidate();
        }
    }

    private boolean isPlayer() {
        return state >= 1 && state <= COUNT;
    }

    private void describe() {
        if (isPlayer()) {
            setContentDescription("Player " + state + (slow ? ", high latency" : ""));
        } else {
            setContentDescription(state == CONNECTING ? "Connecting"
                    : state == PROBLEM ? "Connection problem" : "Not connected");
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = Math.round((COUNT * SIZE + (COUNT - 1) * GAP + 2 * GLOW) * dp);
        int height = Math.round((SIZE + 2 * GLOW) * dp);
        // larger in the layout to be easy to tap, the squares are drawn in the middle
        setMeasuredDimension(resolveSize(width, widthMeasureSpec),
                resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        boolean blinkedOn = true;
        boolean warning = slow && isPlayer();
        if (state == CONNECTING || state == PROBLEM || warning) {
            long now = SystemClock.uptimeMillis();
            blinkedOn = now / BLINK % 2 == 0;
            postInvalidateDelayed(BLINK - now % BLINK); // draws the other half of the blink
        }
        canvas.translate((getWidth() - (COUNT * SIZE + (COUNT - 1) * GAP + 2 * GLOW) * dp) / 2,
                (getHeight() - (SIZE + 2 * GLOW) * dp) / 2);
        for (int i = 0; i < COUNT; i++) {
            float left = (GLOW + i * (SIZE + GAP)) * dp;
            int color = COLOR_OFF;
            if (state == CONNECTING && blinkedOn) {
                color = COLOR_CONNECTING;
            } else if (state == PROBLEM && blinkedOn) {
                color = COLOR_PROBLEM;
            } else if (i == state - 1) {
                if (!warning) {
                    color = COLOR_PLAYER;
                } else if (blinkedOn) {
                    color = COLOR_PROBLEM;
                }
            }
            if (color != COLOR_OFF) { // lit
                paint.setColor(color);
                paint.setAlpha(GLOW_ALPHA);
                square(canvas, left - GLOW * dp, 0, (SIZE + 2 * GLOW) * dp);
            }
            paint.setColor(color);
            square(canvas, left, GLOW * dp, SIZE * dp);
        }
    }

    private void square(Canvas canvas, float left, float top, float side) {
        canvas.drawRoundRect(left, top, left + side, top + side, 2 * dp, 2 * dp, paint);
    }
}
