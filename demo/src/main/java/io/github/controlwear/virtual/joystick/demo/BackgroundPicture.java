package io.github.controlwear.virtual.joystick.demo;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Reads the picture for the background, and makes the copy the app keeps of it. */
final class BackgroundPicture {

    /** Of the longer side of the copy, in pixels: sharp on a phone, also when zoomed a bit. */
    private static final int MAX_SIDE = 3072;

    private BackgroundPicture() {
    }

    /** The copy, or null if it cannot be read. */
    static Bitmap read(File file) {
        try {
            return BitmapFactory.decodeFile(file.getPath());
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    /**
     * Writes a smaller copy of a picked picture, turned the right way up.
     *
     * @return the copy, or null if it is not a picture
     */
    static Bitmap copy(ContentResolver resolver, Uri uri, File to) throws IOException {
        // as it is first: the orientation is read from a file, and the source only gives a stream
        try (InputStream in = resolver.openInputStream(uri);
             OutputStream out = new FileOutputStream(to)) {
            if (in == null) {
                return null;
            }
            byte[] buffer = new byte[64 * 1024];
            for (int read; (read = in.read(buffer)) != -1; ) {
                out.write(buffer, 0, read);
            }
        }
        try {
            Bitmap picture = upright(shrunk(to), to);
            if (picture == null) {
                return null;
            }
            try (OutputStream out = new FileOutputStream(to)) {
                // PNG only where JPEG would lose the see-through parts
                if (!picture.compress(picture.hasAlpha() ? Bitmap.CompressFormat.PNG
                        : Bitmap.CompressFormat.JPEG, 90, out)) {
                    return null;
                }
            }
            return picture;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    private static Bitmap shrunk(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        int side = Math.max(options.outWidth, options.outHeight);
        options.inJustDecodeBounds = false;
        if (side > MAX_SIDE) {
            // by halves as far as possible, the rest while decoding
            options.inSampleSize = 1;
            while (side / (options.inSampleSize * 2) >= MAX_SIDE) {
                options.inSampleSize *= 2;
            }
            options.inDensity = side / options.inSampleSize;
            options.inTargetDensity = MAX_SIDE;
        }
        Bitmap picture = BitmapFactory.decodeFile(file.getPath(), options);
        if (picture != null) {
            picture.setDensity(Bitmap.DENSITY_NONE);
        }
        return picture;
    }

    /** Cameras often save a picture sideways and note how to turn it. */
    private static Bitmap upright(Bitmap picture, File file) throws IOException {
        if (picture == null) {
            return null;
        }
        int orientation = new ExifInterface(file.getPath()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int degrees = 0;
        boolean mirrored = false;
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                mirrored = true;
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                degrees = 180;
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                degrees = 180;
                mirrored = true;
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                degrees = 90;
                mirrored = true;
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                degrees = 90;
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                degrees = 270;
                mirrored = true;
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                degrees = 270;
                break;
            default:
                return picture;
        }
        Matrix matrix = new Matrix();
        matrix.setRotate(degrees);
        if (mirrored) {
            matrix.postScale(-1, 1);
        }
        return Bitmap.createBitmap(picture, 0, 0, picture.getWidth(), picture.getHeight(), matrix,
                true);
    }
}
