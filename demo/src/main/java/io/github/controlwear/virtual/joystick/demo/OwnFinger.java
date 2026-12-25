package io.github.controlwear.virtual.joystick.demo;

import android.view.MotionEvent;
import android.view.View;

/**
 * Follows the finger which took hold of a control. Android can deliver other fingers to the
 * same view, for example one landing on an empty area next to it, they have to be ignored.
 */
class OwnFinger {

    private static final int NONE = -1;

    private int id = NONE;

    /** Returns the index in the event of the finger holding the view, or -1 if it is free. */
    int indexIn(View view, MotionEvent event) {
        int index = event.getActionIndex();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                id = event.getPointerId(0);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                float x = event.getX(index);
                float y = event.getY(index);
                if (id == NONE && x >= 0 && x < view.getWidth() && y >= 0 && y < view.getHeight()) {
                    id = event.getPointerId(index);
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(index) == id) {
                    id = NONE;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                id = NONE;
                break;
        }
        return id == NONE ? -1 : event.findPointerIndex(id);
    }
}
