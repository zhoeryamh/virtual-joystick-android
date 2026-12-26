package io.github.controlwear.virtual.joystick.demo;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BackgroundTest {

    private static final float W = 2000, H = 1000; // the screen

    /** A square picture, twice as high as the screen when it covers it. */
    private static float[] place(Background background) {
        return background.place(W, H, 1000, 1000);
    }

    private static void move(Background background, float dx, float dy, float factor, float x,
                             float y) {
        background.move(dx, dy, factor, x, y, W, H, 1000, 1000);
    }

    private static void assertCovers(Background background) {
        float[] place = place(background);
        float side = 1000 * place[0];
        assertTrue(place[1] <= 0.01f && place[1] + side >= W - 0.01f);
        assertTrue(place[2] <= 0.01f && place[2] + side >= H - 0.01f);
    }

    @Test
    public void newPictureCoversTheScreenFromTheMiddle() {
        assertArrayEquals(new float[]{2, 0, -500}, place(new Background()), 0.01f);
    }

    @Test
    public void draggingStopsAtTheEdges() {
        Background background = new Background();
        move(background, 0, 100, 1, 1000, 600);
        assertArrayEquals(new float[]{2, 0, -400}, place(background), 0.01f);
        move(background, 300, 5000, 1, 1000, 600);
        assertArrayEquals(new float[]{2, 0, 0}, place(background), 0.01f);
        move(background, 0, -5000, 1, 1000, 600);
        assertArrayEquals(new float[]{2, 0, -1000}, place(background), 0.01f);
    }

    @Test
    public void zoomingKeepsWhatIsBetweenTheFingers() {
        Background background = new Background();
        float x = 600, y = 300;
        float[] before = place(background);
        float heldX = (x - before[1]) / before[0], heldY = (y - before[2]) / before[0];
        move(background, 0, 0, 1.5f, x, y);
        float[] after = place(background);
        assertEquals(3, after[0], 0.01f);
        assertEquals(x, after[1] + heldX * after[0], 0.01f);
        assertEquals(y, after[2] + heldY * after[0], 0.01f);
    }

    @Test
    public void zoomIsLimitedAndNeverBaresTheScreen() {
        Background background = new Background();
        move(background, 0, 0, 100, 0, 0);
        assertEquals(Background.MAX_ZOOM, background.zoom, 0);
        assertCovers(background);
        move(background, -9000, -9000, 1, 1000, 500);
        assertCovers(background);
        move(background, 0, 0, 0.01f, 1900, 900);
        assertEquals(1, background.zoom, 0);
        assertCovers(background);
    }

    @Test
    public void isRememberedAsItWas() {
        Background background = new Background();
        background.color = 0xFF1E88E5;
        background.picture = true;
        background.dim = 65;
        move(background, 100, 50, 2, 700, 400);
        Background read = Background.decode(background.encode());
        assertEquals(background.encode(), read.encode());
        assertArrayEquals(place(background), place(read), 0.01f);
    }

    @Test
    public void nothingRememberedIsThePlainOne() {
        Background plain = Background.decode("");
        assertEquals(new Background().encode(), plain.encode());
        assertEquals(Look.ORIGINAL, plain.color);
        assertEquals(Background.DEFAULT_DIM, plain.dim);
    }
}
