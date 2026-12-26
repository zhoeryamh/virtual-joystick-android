package io.github.controlwear.virtual.joystick.demo;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Where each control of the gamepad is on a screen of one size, how large it is, whether it is
 * shown and what it is grouped with. Lengths are in dp, positions are those of the centres.
 * Controls which are grouped are moved, resized and hidden together.
 * <p>
 * A joystick is either fixed, or floating in an area: then its position and {@link #widthOf} and
 * {@link #heightOf} are those of the area, and its scale that of the stick which appears in it.
 */
class ControlLayout {

    /** The names are the tags of the views. */
    enum Control {
        LT("LT", 88, 48), LB("LB", 88, 48), BACK("Back", 80, 40), START("Start", 80, 40),
        RB("RB", 88, 48), RT("RT", 88, 48),
        DPAD("D-pad", 148, 148),
        Y("Y", 52, 52), X("X", 52, 52), B("B", 52, 52), A("A", 52, 52),
        LEFT_STICK("Left stick", 0, 0), RIGHT_STICK("Right stick", 0, 0), // sized to the screen
        L3("L3", 52, 52), R3("R3", 52, 52),
        LEDS("Player lights", 112, 44), LINK("USB or Wi-Fi", 44, 44),
        STEERING("Tilt steering", 56, 56), PEDALS("Tilt pedals", 56, 56), AIM("Gyro aim", 56, 56),
        RECENTER("Recenter", 52, 52), SETTINGS("Settings", 52, 52);

        final String label;
        private final int width, height;

        Control(String label, int width, int height) {
            this.label = label;
            this.width = width;
            this.height = height;
        }

        /** The settings could not be reached any more without their button. */
        boolean isHideable() {
            return this != SETTINGS;
        }

        boolean isStick() {
            return this == LEFT_STICK || this == RIGHT_STICK;
        }
    }

    static final String DEFAULT = "Default", RACING = "Racing", SHOOTER = "Shooter";

    /** The layouts which come with the app and cannot be changed. */
    static final String[] PRESETS = {DEFAULT, RACING, SHOOTER};

    static final float MIN_SCALE = 0.5f, MAX_SCALE = 2;

    /** Smallest width and height of the area of a floating joystick. */
    static final float MIN_AREA = 100;

    /** The circle of a joystick, as a part of the width of its view. */
    static final float STICK_CIRCLE = 0.375f;

    private static final Control[] FACE = {Control.Y, Control.X, Control.B, Control.A};

    private static final class Placement {
        float x, y;
        float scale = 1;
        boolean hidden;
        int group; // 0 for none
        boolean area; // of a joystick: floating
        boolean follow; // the circle of a floating one comes along with the thumb
        float areaWidth, areaHeight; // 0 until it has floated
    }

    final float width, height; // of the screen
    private final float stick; // width and height of a joystick
    private final Map<Control, Placement> placements = new EnumMap<>(Control.class);

    private ControlLayout(float width, float height) {
        this.width = width;
        this.height = height;
        stick = Math.max(80, Math.min(column(), height - 220));
        for (Control control : Control.values()) {
            placements.put(control, new Placement());
        }
    }

    /** @param name one of {@link #PRESETS}, anything else gives the default one */
    static ControlLayout preset(String name, float width, float height) {
        ControlLayout layout = new ControlLayout(width, height);
        layout.placeDefault();
        if (RACING.equals(name)) {
            layout.placeRacing();
        } else if (SHOOTER.equals(name)) {
            layout.placeShooter();
        }
        return layout;
    }

    static boolean isPreset(String name) {
        for (String preset : PRESETS) {
            if (preset.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /** Width of the columns at the sides of the default layout. */
    private float column() {
        return (width - 32) * 2 / 5.4f;
    }

    private void place(Control control, float x, float y) {
        Placement placement = placements.get(control);
        placement.x = x;
        placement.y = y;
    }

    /** Sticks low at the sides, D-pad and A B X Y above them, the rest at the top and middle. */
    private void placeDefault() {
        float middle = width / 2;
        float left = 16 + column() / 2, right = width - left;

        place(Control.LT, 60, 32);
        place(Control.LB, 160, 32);
        place(Control.BACK, middle - 52, 32);
        place(Control.START, middle + 52, 32);
        place(Control.RB, width - 160, 32);
        place(Control.RT, width - 60, 32);

        place(Control.DPAD, left, 138);
        place(Control.Y, right, 90);
        place(Control.X, right - 56, 138);
        place(Control.B, right + 56, 138);
        place(Control.A, right, 186);
        group(EnumSet.of(Control.Y, Control.X, Control.B, Control.A));

        place(Control.LEFT_STICK, left, 212 + stick / 2);
        place(Control.RIGHT_STICK, right, 212 + stick / 2);
        place(Control.L3, 16 + column() - 26, height - 42);
        place(Control.R3, width - 16 - column() + 26, height - 42);

        place(Control.LEDS, middle - 28, height - 166);
        place(Control.LINK, middle + 62, height - 166);
        place(Control.STEERING, middle - 68, height - 104);
        place(Control.PEDALS, middle, height - 104);
        place(Control.AIM, middle + 68, height - 104);
        place(Control.RECENTER, middle - 32, height - 38);
        place(Control.SETTINGS, middle + 32, height - 38);
    }

    /** Large triggers as pedals under the right thumb, in place of the right stick. */
    private void placeRacing() {
        placements.get(Control.RIGHT_STICK).hidden = true;
        placements.get(Control.R3).hidden = true;

        // the right column, but clear of the buttons in the middle of small screens
        float start = Math.max(width - 16 - column(), width / 2 + 104);
        float scale = Math.min(1.8f, (width - 16 - start - 12) / (2 * Control.RT.width));
        float pedal = Control.RT.width * scale;
        float y = 212 + (height - 220) / 2;
        place(Control.RT, width - 16 - pedal / 2, y);
        place(Control.LT, width - 28 - pedal * 1.5f, y);
        placements.get(Control.RT).scale = scale;
        placements.get(Control.LT).scale = scale;

        place(Control.LB, 60, 32);
        place(Control.RB, width - 60, 32);
    }

    /**
     * Large triggers, and the right stick floating in most of the right side to aim anywhere
     * in it, with D-pad and A B X Y smaller. Buttons lying on the area still work.
     */
    private void placeShooter() {
        float triggers = 1.25f;
        place(Control.LT, 71, 38);
        place(Control.RT, width - 71, 38);
        place(Control.LB, 182, 32);
        place(Control.RB, width - 182, 32);
        placements.get(Control.LT).scale = triggers;
        placements.get(Control.RT).scale = triggers;

        resize(Control.A, 0.85f);
        resize(Control.DPAD, 0.85f);

        // low enough for the resting circle to clear A B X Y, and beside the buttons in the middle
        float start = Math.max(width - 16 - column(), width / 2 + 104);
        Placement right = placements.get(Control.RIGHT_STICK);
        right.area = true;
        right.areaWidth = width - start;
        right.areaHeight = height - 150;
        place(Control.RIGHT_STICK, (start + width) / 2, (150 + height) / 2);
    }

    float x(Control control) {
        return placements.get(control).x;
    }

    float y(Control control) {
        return placements.get(control).y;
    }

    float scale(Control control) {
        return placements.get(control).scale;
    }

    boolean isHidden(Control control) {
        return placements.get(control).hidden;
    }

    /** Before scaling. */
    float baseWidth(Control control) {
        return control.isStick() ? stick : control.width;
    }

    float baseHeight(Control control) {
        return control.isStick() ? stick : control.height;
    }

    /** What the control covers: the area of a floating joystick, otherwise its scaled size. */
    float widthOf(Control control) {
        Placement placement = placements.get(control);
        return placement.area ? placement.areaWidth : baseWidth(control) * placement.scale;
    }

    float heightOf(Control control) {
        Placement placement = placements.get(control);
        return placement.area ? placement.areaHeight : baseHeight(control) * placement.scale;
    }

    boolean isArea(Control control) {
        return placements.get(control).area;
    }

    boolean follows(Control control) {
        return placements.get(control).follow;
    }

    /** Makes a joystick floating or fixed, where it is. Other controls stay as they are. */
    void setArea(Control control, boolean area) {
        if (!control.isStick()) {
            return;
        }
        Placement placement = placements.get(control);
        placement.area = area;
        if (area && placement.areaWidth == 0) {
            float size = stick * placement.scale;
            placement.areaWidth = areaSide(Math.max(size, width * 0.35f), width);
            placement.areaHeight = areaSide(Math.max(size, height * 0.55f), height);
        }
        move(control, 0, 0); // onto the screen
    }

    void setAreaSize(Control control, float areaWidth, float areaHeight) {
        Placement placement = placements.get(control);
        if (placement.area) {
            placement.areaWidth = areaSide(areaWidth, width);
            placement.areaHeight = areaSide(areaHeight, height);
            move(control, 0, 0);
        }
    }

    private static float areaSide(float side, float screen) {
        return Math.max(MIN_AREA, Math.min(screen, side));
    }

    void setFollow(Control control, boolean follow) {
        if (control.isStick()) {
            placements.get(control).follow = follow;
        }
    }

    /** The control and whatever is grouped with it. */
    List<Control> members(Control control) {
        List<Control> members = new ArrayList<>();
        int group = placements.get(control).group;
        for (Control other : Control.values()) {
            if (other == control || group != 0 && placements.get(other).group == group) {
                members.add(other);
            }
        }
        return members;
    }

    boolean isGrouped(Control control) {
        return placements.get(control).group != 0;
    }

    /** Takes these controls out of their groups, and makes one group of them. */
    void group(EnumSet<Control> controls) {
        for (Control control : controls) {
            placements.get(control).group = 0;
        }
        dropLoneGroups();
        if (controls.size() < 2) {
            return;
        }
        int group = 1;
        for (Placement placement : placements.values()) {
            group = Math.max(group, placement.group + 1);
        }
        for (Control control : controls) {
            placements.get(control).group = group;
        }
    }

    void ungroup(Control control) {
        for (Control member : members(control)) {
            placements.get(member).group = 0;
        }
    }

    /**
     * Adds another control, with its group, to the group of one, or takes it out if it is
     * already there.
     */
    void toggleGrouped(Control control, Control other) {
        if (other == control) {
            return;
        }
        List<Control> members = members(control);
        if (members.contains(other)) {
            members.remove(other);
        } else {
            members.addAll(members(other));
        }
        ungroup(control);
        group(EnumSet.copyOf(members));
    }

    static boolean isFaceButton(Control control) {
        return control == Control.Y || control == Control.X || control == Control.B
                || control == Control.A;
    }

    boolean isFaceGrouped() {
        return isGrouped(Control.A) && members(Control.A).containsAll(members(Control.Y))
                && members(Control.A).contains(Control.Y) && members(Control.A).contains(Control.X)
                && members(Control.A).contains(Control.B);
    }

    /** A B X Y as one group, or each of them on its own. */
    void setFaceGrouped(boolean grouped) {
        EnumSet<Control> face = EnumSet.of(FACE[0], FACE);
        if (grouped) {
            group(face);
        } else {
            for (Control control : face) {
                placements.get(control).group = 0;
            }
            dropLoneGroups();
        }
    }

    /** A group of one is none. */
    private void dropLoneGroups() {
        for (Control control : Control.values()) {
            if (members(control).size() == 1) {
                placements.get(control).group = 0;
            }
        }
    }

    void setHidden(Control control, boolean hidden) {
        for (Control member : members(control)) {
            placements.get(member).hidden = hidden && member.isHideable();
        }
    }

    /** Moves the control and its group, as far as they stay on the screen. */
    void move(Control control, float dx, float dy) {
        List<Control> members = members(control);
        float[] bounds = bounds(members);
        dx = within(dx, -bounds[0], width - bounds[2]);
        dy = within(dy, -bounds[1], height - bounds[3]);
        for (Control member : members) {
            placements.get(member).x += dx;
            placements.get(member).y += dy;
        }
    }

    /** Centred between the limits if they leave no room. */
    private static float within(float value, float min, float max) {
        return min > max ? (min + max) / 2 : Math.max(min, Math.min(max, value));
    }

    /**
     * Sets the scale of the control. Its group grows and shrinks by as much, around its middle,
     * as far as all of them stay between the smallest and largest size.
     */
    void resize(Control control, float scale) {
        List<Control> members = members(control);
        float factor = scale / placements.get(control).scale;
        for (Control member : members) {
            float current = placements.get(member).scale;
            factor = Math.max(MIN_SCALE / current, Math.min(MAX_SCALE / current, factor));
        }
        float[] bounds = bounds(members);
        float middleX = (bounds[0] + bounds[2]) / 2, middleY = (bounds[1] + bounds[3]) / 2;
        for (Control member : members) {
            Placement placement = placements.get(member);
            placement.x = middleX + (placement.x - middleX) * factor;
            placement.y = middleY + (placement.y - middleY) * factor;
            placement.scale *= factor;
        }
        move(control, 0, 0); // back onto the screen
    }

    /** Left, top, right and bottom edges around the controls. */
    private float[] bounds(List<Control> controls) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Control control : controls) {
            Placement placement = placements.get(control);
            float halfWidth = widthOf(control) / 2;
            float halfHeight = heightOf(control) / 2;
            bounds[0] = Math.min(bounds[0], placement.x - halfWidth);
            bounds[1] = Math.min(bounds[1], placement.y - halfHeight);
            bounds[2] = Math.max(bounds[2], placement.x + halfWidth);
            bounds[3] = Math.max(bounds[3], placement.y + halfHeight);
        }
        return bounds;
    }

    /** To be remembered. Positions are parts of the screen, to fit one of another size. */
    String encode() {
        StringBuilder text = new StringBuilder();
        for (Control control : Control.values()) {
            Placement placement = placements.get(control);
            text.append(control.name()).append(',')
                    .append(placement.x / width).append(',')
                    .append(placement.y / height).append(',')
                    .append(placement.scale).append(',')
                    .append(placement.hidden ? 1 : 0).append(',')
                    .append(placement.group);
            if (control.isStick()) {
                text.append(',').append(placement.area ? 1 : 0)
                        .append(',').append(placement.areaWidth / width)
                        .append(',').append(placement.areaHeight / height)
                        .append(',').append(placement.follow ? 1 : 0);
            }
            text.append(';');
        }
        return text.toString();
    }

    /** What {@link #encode()} gave. Controls it does not tell about are as in the default. */
    static ControlLayout decode(String text, float width, float height) {
        ControlLayout layout = preset(DEFAULT, width, height);
        for (String entry : text.split(";")) {
            String[] parts = entry.split(",");
            try {
                Control control = Control.valueOf(parts[0]);
                Placement placement = new Placement();
                placement.x = Float.parseFloat(parts[1]) * width;
                placement.y = Float.parseFloat(parts[2]) * height;
                placement.scale = Math.max(MIN_SCALE,
                        Math.min(MAX_SCALE, Float.parseFloat(parts[3])));
                placement.hidden = "1".equals(parts[4]) && control.isHideable();
                placement.group = Integer.parseInt(parts[5]);
                if (control.isStick() && parts.length > 9) { // older ones end before
                    placement.area = "1".equals(parts[6]);
                    placement.areaWidth = Float.parseFloat(parts[7]) * width;
                    placement.areaHeight = Float.parseFloat(parts[8]) * height;
                    placement.follow = "1".equals(parts[9]);
                }
                layout.placements.put(control, placement);
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
                // an entry which cannot be read, or of a control there is no longer
            }
        }
        layout.dropLoneGroups();
        return layout;
    }
}
