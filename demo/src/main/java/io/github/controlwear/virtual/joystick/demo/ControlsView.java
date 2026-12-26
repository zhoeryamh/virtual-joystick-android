package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import io.github.controlwear.virtual.joystick.android.JoystickView;
import io.github.controlwear.virtual.joystick.demo.ControlLayout.Control;

/**
 * Holds the controls of the gamepad, placed as a {@link ControlLayout} says and looking as a
 * {@link Look} says. Each child is tagged
 * with the name of its control. While edited, touches select and move the controls instead of
 * working them.
 */
public class ControlsView extends ViewGroup {

    interface Source {
        /** The layout to use on a screen of this size, in dp. */
        ControlLayout layout(float width, float height);
    }

    interface OnEditListener {
        /** A control was tapped or taken hold of, or null for a tap beside them all. */
        void onTouched(Control control);
    }

    /** Of a hidden control while editing, from 0 to 255. */
    private static final int HIDDEN_ALPHA = 60;

    /** Of a control which the phone lacks the sensor for. */
    private static final float UNAVAILABLE_ALPHA = 0.3f;

    /** The colors of the joysticks in the layout file. */
    private static final int STICK_COLOR = 0xFF444444, KNOB_COLOR = 0xFFFF0000;

    /** Of a switched on button and its icon, as in the drawable and color resources. */
    private static final int LIT_COLOR = 0xFF80CBC4, LIT_ICON_COLOR = 0xFF212121;

    /** Ends the tag of the view a joystick has while it floats. */
    private static final String AREA_TAG = "_AREA";

    private final Map<Control, View> views = new EnumMap<>(Control.class);
    private final Map<Control, AreaStickView> areas = new EnumMap<>(Control.class);
    private final Map<Control, ColorStateList> iconColors = new EnumMap<>(Control.class);
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final int slop;

    private Source source;
    private ControlLayout layout;
    private Look look = new Look();
    private OnEditListener listener; // null unless editing
    private Control selected;
    private boolean picking; // touches choose what to group with, and move nothing
    private OnTouchListener mover; // takes the touches while editing what is behind

    private int pointer = -1; // the finger editing
    private Control held;
    private boolean dragging;
    private float downX, downY, heldX, heldY;

    public ControlsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        outline.setStyle(Paint.Style.STROKE);
        setWillNotDraw(false);
        setClipChildren(false); // the circle of a floating joystick may reach over its area
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        for (Control control : Control.values()) {
            View view = findViewWithTag(control.name());
            views.put(control, view);
            if (view instanceof ImageView) {
                iconColors.put(control, ((ImageView) view).getImageTintList());
            }
            if (control.isStick()) {
                AreaStickView area = findViewWithTag(control.name() + AREA_TAG);
                area.setLetter(control == Control.LEFT_STICK ? "L" : "R");
                areas.put(control, area);
            }
        }
    }

    /** The view in use for a control. */
    private View view(Control control) {
        return layout.isArea(control) ? areas.get(control) : views.get(control);
    }

    private static Control controlOf(View view) {
        return Control.valueOf(((String) view.getTag()).replace(AREA_TAG, ""));
    }

    Look getLook() {
        return look;
    }

    void setLook(Look look) {
        this.look = look;
        apply();
    }

    void setSource(Source source) {
        this.source = source;
    }

    /** What is shown, null before the size of the screen is known. */
    ControlLayout getLayout() {
        return layout;
    }

    void setLayout(ControlLayout layout) {
        this.layout = layout;
        apply();
    }

    void startEditing(OnEditListener listener) {
        this.listener = listener;
        selected = null;
        picking = false;
        apply();
    }

    void stopEditing() {
        listener = null;
        mover = null;
        selected = null;
        pointer = -1;
        apply();
    }

    boolean isEditing() {
        return listener != null;
    }

    void setSelected(Control control) {
        selected = control;
        invalidate();
    }

    void setPicking(boolean picking) {
        this.picking = picking;
        invalidate();
    }

    /** While set, touches go to it and the controls are shown unmarked. Null to edit them. */
    void setMover(OnTouchListener mover) {
        this.mover = mover;
        held = null;
        invalidate();
    }

    /** Shows the layout and the look again, after they changed. */
    void apply() {
        if (layout == null) {
            return;
        }
        for (Control control : Control.values()) {
            View view = view(control);
            boolean shown = isEditing() || !layout.isHidden(control);
            if (control.isStick()) { // one of its two views is not in use
                View other = layout.isArea(control) ? views.get(control) : areas.get(control);
                other.setVisibility(GONE);
                style(control, other);
            }
            view.setVisibility(shown ? VISIBLE : GONE);
            if (layout.isArea(control)) { // as large as the area, the stick in it is scaled
                areas.get(control).setStick(layout.baseWidth(control) * layout.scale(control) * dp,
                        layout.follows(control));
            } else {
                view.setScaleX(layout.scale(control));
                view.setScaleY(layout.scale(control));
            }
            style(control, view);
        }
        requestLayout();
        invalidate();
    }

    private void style(Control control, View view) {
        int color = look.color(control), second = look.secondColor(control);
        if (view instanceof GamepadButton) {
            ((GamepadButton) view).setLook(color, second, look.text(control));
        } else if (view instanceof DpadView) {
            ((DpadView) view).setColor(color);
        } else if (view instanceof JoystickView) {
            JoystickView stick = (JoystickView) view;
            stick.setBackgroundColor(color == Look.ORIGINAL ? STICK_COLOR : color);
            stick.setButtonColor(second == Look.ORIGINAL ? KNOB_COLOR : second);
        } else if (view instanceof AreaStickView) {
            ((AreaStickView) view).setColors(color == Look.ORIGINAL ? STICK_COLOR : color,
                    second == Look.ORIGINAL ? KNOB_COLOR : second);
        } else { // the player lights and the buttons with an icon
            view.setBackgroundTintList(color == Look.ORIGINAL ? null : new ColorStateList(
                    new int[][]{{android.R.attr.state_activated},
                            {android.R.attr.state_pressed}, {}},
                    new int[]{LIT_COLOR, Look.pressed(color), color}));
            if (view instanceof ImageView) {
                ((ImageView) view).setImageTintList(second == Look.ORIGINAL
                        ? iconColors.get(control) : new ColorStateList(
                        new int[][]{{android.R.attr.state_activated}, {}},
                        new int[]{LIT_ICON_COLOR, second}));
            }
        }
        float opacity = 1 - look.transparency(control) / 100f;
        view.setAlpha(view.isEnabled() ? opacity : opacity * UNAVAILABLE_ALPHA);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(width, height);
        if (width == 0 || height == 0 || source == null) {
            return;
        }
        if (layout == null || layout.width != width / dp || layout.height != height / dp) {
            // unsaved changes are kept
            layout = isEditing()
                    ? ControlLayout.decode(layout.encode(), width / dp, height / dp)
                    : source.layout(width / dp, height / dp);
            apply();
        }
        for (Control control : Control.values()) {
            boolean area = layout.isArea(control);
            view(control).measure(
                    exactly(area ? layout.widthOf(control) : layout.baseWidth(control)),
                    exactly(area ? layout.heightOf(control) : layout.baseHeight(control)));
        }
    }

    private int exactly(float size) {
        return MeasureSpec.makeMeasureSpec(Math.round(size * dp), MeasureSpec.EXACTLY);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (layout == null) {
            return;
        }
        for (Control control : Control.values()) {
            View view = view(control);
            // the scale is around the centre
            int x = Math.round(layout.x(control) * dp - view.getMeasuredWidth() / 2f);
            int y = Math.round(layout.y(control) * dp - view.getMeasuredHeight() / 2f);
            view.layout(x, y, x + view.getMeasuredWidth(), y + view.getMeasuredHeight());
        }
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long time) {
        if (!isEditing() || !layout.isHidden(controlOf(child))) {
            return super.drawChild(canvas, child, time);
        }
        int count = canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), HIDDEN_ALPHA);
        boolean more = super.drawChild(canvas, child, time);
        canvas.restoreToCount(count);
        return more;
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (!isEditing() || layout == null || mover != null) {
            return;
        }
        List<Control> chosen = selected == null ? null : layout.members(selected);
        for (Control control : Control.values()) {
            boolean marked = chosen != null && chosen.contains(control);
            outline.setColor(marked ? (picking ? Color.CYAN : Color.YELLOW) : 0x60FFFFFF);
            outline.setStrokeWidth((marked ? 2 : 1) * dp);
            outline.setPathEffect(marked ? null : new DashPathEffect(new float[]{4 * dp, 4 * dp}, 0));
            canvas.drawRoundRect(area(control), 6 * dp, 6 * dp, outline);
        }
    }

    /** What the control covers, in pixels. */
    private RectF area(Control control) {
        float x = layout.x(control) * dp, y = layout.y(control) * dp;
        float halfWidth = layout.widthOf(control) * dp / 2;
        float halfHeight = layout.heightOf(control) * dp / 2;
        return new RectF(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight);
    }

    /** The smallest control at a place, as small ones may lie on a joystick. */
    private Control controlAt(float x, float y) {
        Control found = null;
        float smallest = Float.MAX_VALUE;
        for (Control control : Control.values()) {
            RectF area = area(control);
            if (area.contains(x, y) && area.width() * area.height() < smallest) {
                found = control;
                smallest = area.width() * area.height();
            }
        }
        return found;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return isEditing();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEditing() || layout == null) {
            return super.onTouchEvent(event);
        }
        if (mover != null) {
            return mover.onTouch(this, event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pointer = event.getPointerId(0);
                downX = event.getX();
                downY = event.getY();
                dragging = false;
                held = controlAt(downX, downY);
                if (held != null) {
                    heldX = layout.x(held);
                    heldY = layout.y(held);
                }
                if (!picking || held != null) {
                    listener.onTouched(held);
                }
                break;
            case MotionEvent.ACTION_MOVE: {
                int index = event.findPointerIndex(pointer);
                if (index < 0 || held == null || picking) {
                    break;
                }
                float dx = event.getX(index) - downX, dy = event.getY(index) - downY;
                dragging |= Math.hypot(dx, dy) > slop;
                if (dragging) {
                    layout.move(held, heldX + dx / dp - layout.x(held),
                            heldY + dy / dp - layout.y(held));
                    requestLayout();
                    invalidate();
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == pointer) {
                    held = null;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                held = null;
                break;
        }
        return true;
    }
}
