package io.github.controlwear.virtual.joystick.demo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Draws the {@link Background} behind the controls. */
public class BackgroundView extends View {

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();

    private Background background = new Background();
    private Bitmap picture;

    public BackgroundView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** Also to be called after the background changed. */
    void show(Background background, Bitmap picture) {
        this.background = background;
        this.picture = picture;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (background.color != Look.ORIGINAL) { // otherwise that of the window
            canvas.drawColor(background.color);
        }
        if (!background.picture || picture == null) {
            return;
        }
        float[] place = background.place(getWidth(), getHeight(), picture.getWidth(),
                picture.getHeight());
        matrix.setScale(place[0], place[0]);
        matrix.postTranslate(place[1], place[2]);
        canvas.drawBitmap(picture, matrix, paint);
        canvas.drawColor(Math.round(background.dim * 255 / 100f) << 24); // see-through black
    }
}
