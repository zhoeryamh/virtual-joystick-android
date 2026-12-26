package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;

/**
 * Shows the {@link Background} and changes it. Changes are kept with {@link #save()}, or else
 * forgotten by the next {@link #load()}. The app has its own copy of a picked picture.
 */
class BackgroundEditor implements View.OnTouchListener {

    private static final int PICK_PICTURE = 1; // the request code

    private final Activity activity;
    private final LayoutStore store;
    private final BackgroundView view;
    private final Runnable onPicture;
    /** The copy of the picture in use, and of one picked but not yet saved. */
    private final File saved, picked;

    private Background background;
    private Bitmap picture;
    private boolean unsaved; // the picture shown is the picked one
    private int loads; // a picture which arrives after another load is left out

    private float lastX, lastY, lastSpan;
    private int fingers;

    /** @param onPicture run when a picked picture is shown */
    BackgroundEditor(Activity activity, LayoutStore store, BackgroundView view,
                     Runnable onPicture) {
        this.activity = activity;
        this.store = store;
        this.view = view;
        this.onPicture = onPicture;
        saved = new File(activity.getFilesDir(), "background");
        picked = new File(activity.getFilesDir(), "background.picked");
        load();
    }

    /** Shows what was saved. */
    void load() {
        loads++;
        picked.delete();
        unsaved = false;
        background = store.loadBackground();
        picture = background.picture ? BackgroundPicture.read(saved) : null;
        background.picture = picture != null;
        show();
    }

    void save() {
        if (!background.picture) {
            saved.delete();
        } else if (unsaved && !picked.renameTo(saved)) {
            Toast.makeText(activity, "The picture could not be saved", Toast.LENGTH_SHORT).show();
        }
        unsaved = false;
        store.saveBackground(background);
    }

    Background get() {
        return background;
    }

    void setColor(int color) {
        background.color = color;
        show();
    }

    void setDim(int percent) {
        background.dim = percent;
        show();
    }

    void removePicture() {
        background.picture = false;
        background.center();
        picture = null;
        show();
    }

    void reset() {
        background = new Background();
        picture = null;
        show();
    }

    private void show() {
        view.show(background, picture);
    }

    /** Opens the file picker of the phone, the answer comes to {@link #onActivityResult}. */
    void choosePicture() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*");
        try {
            activity.startActivityForResult(intent, PICK_PICTURE);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(activity, "No app to choose a picture with", Toast.LENGTH_SHORT).show();
        }
    }

    void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_PICTURE || result != Activity.RESULT_OK || data == null
                || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        int load = loads;
        new Thread(() -> { // a large picture takes a while
            File copy = null;
            Bitmap loaded = null;
            try {
                copy = File.createTempFile("background", null, activity.getCacheDir());
                loaded = BackgroundPicture.copy(activity.getContentResolver(), uri, copy);
            } catch (IOException | SecurityException e) {
                // said below
            }
            File file = copy;
            Bitmap bitmap = loaded;
            activity.runOnUiThread(() -> use(load, file, bitmap));
        }).start();
    }

    private void use(int load, File copy, Bitmap loaded) {
        if (load == loads) { // otherwise the editor was left meanwhile
            if (loaded != null && copy.renameTo(picked)) {
                picture = loaded;
                background.picture = true;
                background.center();
                unsaved = true;
                show();
                onPicture.run();
            } else {
                Toast.makeText(activity, "This picture could not be opened", Toast.LENGTH_SHORT)
                        .show();
            }
        }
        if (copy != null) {
            copy.delete(); // if it was not renamed
        }
    }

    /** One finger drags the picture, two also zoom it. */
    @Override
    public boolean onTouch(View touched, MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            fingers = 0;
            return true;
        }
        int lifted = action == MotionEvent.ACTION_POINTER_UP ? event.getActionIndex() : -1;
        int count = 0;
        float x = 0, y = 0;
        for (int i = 0; i < event.getPointerCount(); i++) {
            if (i != lifted) {
                x += event.getX(i);
                y += event.getY(i);
                count++;
            }
        }
        x /= count;
        y /= count;
        float span = 0; // how far the fingers are from their middle
        for (int i = 0; i < event.getPointerCount(); i++) {
            if (i != lifted) {
                span += Math.hypot(event.getX(i) - x, event.getY(i) - y) / count;
            }
        }
        // after a finger came or went, the middle jumps: only remembered, not followed
        if (action == MotionEvent.ACTION_MOVE && count == fingers && background.picture) {
            background.move(x - lastX, y - lastY, lastSpan > 0 && span > 0 ? span / lastSpan : 1,
                    x, y, view.getWidth(), view.getHeight(), picture.getWidth(),
                    picture.getHeight());
            view.invalidate();
        }
        lastX = x;
        lastY = y;
        lastSpan = span;
        fingers = count;
        return true;
    }
}
