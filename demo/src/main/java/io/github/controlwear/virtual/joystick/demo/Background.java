package io.github.controlwear.virtual.joystick.demo;

/**
 * What lies behind the controls: a color, or a picture which is darkened and placed by the player.
 * The picture always covers the whole screen. It is the same whichever layout is used.
 */
class Background {

    static final int MAX_DIM = 80; // in percent, at 100 there would be no picture left
    static final int DEFAULT_DIM = 40; // keeps the controls readable on a bright one
    static final float MAX_ZOOM = 3;

    int color = Look.ORIGINAL;
    boolean picture;
    int dim = DEFAULT_DIM;

    /** Of the picture, 1 where it just covers the screen. */
    float zoom = 1;
    /** The point of the picture in the middle of the screen, as fractions of its sides. */
    float centerX = 0.5f, centerY = 0.5f;

    /** The picture as it is after being picked: as large as needed to cover, in the middle. */
    void center() {
        zoom = 1;
        centerX = centerY = 0.5f;
    }

    /**
     * Where the picture goes on a screen: how much it is scaled, and the place of its left top
     * corner.
     */
    float[] place(float screenWidth, float screenHeight, float width, float height) {
        float scale = Math.max(screenWidth / width, screenHeight / height) * zoom;
        float x = keep(centerX, screenWidth / (width * scale));
        float y = keep(centerY, screenHeight / (height * scale));
        return new float[]{scale, screenWidth / 2 - x * width * scale,
                screenHeight / 2 - y * height * scale};
    }

    /**
     * Follows the fingers on the picture: what was between them stays there.
     *
     * @param dx     how far their middle moved, and dy
     * @param factor how much further apart they are
     * @param x      their middle now, and y
     */
    void move(float dx, float dy, float factor, float x, float y, float screenWidth,
              float screenHeight, float width, float height) {
        float[] before = place(screenWidth, screenHeight, width, height);
        float heldX = (x - dx - before[1]) / before[0];
        float heldY = (y - dy - before[2]) / before[0];
        zoom = Math.max(1, Math.min(zoom * factor, MAX_ZOOM));
        float scale = Math.max(screenWidth / width, screenHeight / height) * zoom;
        centerX = keep((screenWidth / 2 - x) / (width * scale) + heldX / width,
                screenWidth / (width * scale));
        centerY = keep((screenHeight / 2 - y) / (height * scale) + heldY / height,
                screenHeight / (height * scale));
    }

    /** A middle which leaves no edge of the screen bare, with this much of the side shown. */
    private static float keep(float center, float shown) {
        return Math.max(shown / 2, Math.min(center, 1 - shown / 2));
    }

    /** To be remembered. */
    String encode() {
        return color + "\t" + picture + "\t" + dim + "\t" + zoom + "\t" + centerX + "\t" + centerY;
    }

    static Background decode(String line) {
        Background background = new Background();
        String[] parts = line.split("\t");
        try {
            int color = Integer.parseInt(parts[0]);
            boolean picture = Boolean.parseBoolean(parts[1]);
            int dim = Integer.parseInt(parts[2]);
            float zoom = Float.parseFloat(parts[3]);
            float x = Float.parseFloat(parts[4]), y = Float.parseFloat(parts[5]);
            background.color = color;
            background.picture = picture;
            background.dim = Math.max(0, Math.min(dim, MAX_DIM));
            background.zoom = Math.max(1, Math.min(zoom, MAX_ZOOM));
            background.centerX = x;
            background.centerY = y;
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            // nothing remembered yet
        }
        return background;
    }
}
