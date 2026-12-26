package io.github.controlwear.virtual.joystick.demo;

import java.util.EnumMap;
import java.util.Map;

import io.github.controlwear.virtual.joystick.demo.ControlLayout.Control;

/**
 * How the controls look: their colors, the text on the buttons and how see-through they are.
 * It is the same whichever layout is used.
 */
class Look {

    /** Of a color which was not chosen. Chosen ones are opaque, so none of them is 0. */
    static final int ORIGINAL = 0;

    static final int MAX_TRANSPARENCY = 80; // in percent, hiding is for making it disappear
    static final int MAX_TEXT = 8; // characters

    /** What the second color of a control is for. */
    enum Second { TEXT, ICON, KNOB, NONE }

    private static final class Style {
        int color, second, transparency;
        String text = ""; // empty for the original one

        boolean isOriginal() {
            return color == ORIGINAL && second == ORIGINAL && transparency == 0 && text.isEmpty();
        }
    }

    private final Map<Control, Style> styles = new EnumMap<>(Control.class);

    Look() {
        for (Control control : Control.values()) {
            styles.put(control, new Style());
        }
    }

    static Second second(Control control) {
        switch (control) {
            case DPAD:
            case LEDS:
                return Second.NONE;
            case LEFT_STICK:
            case RIGHT_STICK:
                return Second.KNOB;
            case LINK:
            case STEERING:
            case PEDALS:
            case AIM:
            case RECENTER:
            case SETTINGS:
                return Second.ICON;
            default:
                return Second.TEXT;
        }
    }

    int color(Control control) {
        return styles.get(control).color;
    }

    int secondColor(Control control) {
        return styles.get(control).second;
    }

    int transparency(Control control) {
        return styles.get(control).transparency;
    }

    String text(Control control) {
        return styles.get(control).text;
    }

    void setColor(Control control, int color) {
        styles.get(control).color = opaque(color);
    }

    void setSecondColor(Control control, int color) {
        if (second(control) != Second.NONE) {
            styles.get(control).second = opaque(color);
        }
    }

    void setTransparency(Control control, int percent) {
        styles.get(control).transparency = Math.max(0, Math.min(MAX_TRANSPARENCY, percent));
    }

    /** Only buttons with text can have another one, empty gives them back their own. */
    void setText(Control control, String text) {
        if (second(control) == Second.TEXT) {
            text = text.replace('\t', ' ').replace('\n', ' ').trim();
            styles.get(control).text = text.substring(0, Math.min(MAX_TEXT, text.length()));
        }
    }

    private static int opaque(int color) {
        return color == ORIGINAL ? ORIGINAL : color | 0xFF000000;
    }

    /**
     * Gives all controls the colors and transparency of one. The knob of a joystick is not the
     * text of a button, so the second color only goes to controls where it means the same.
     */
    void copyToAll(Control from) {
        Style style = styles.get(from);
        boolean knob = second(from) == Second.KNOB;
        for (Control control : Control.values()) {
            setColor(control, style.color);
            setTransparency(control, style.transparency);
            if (second(from) != Second.NONE && knob == (second(control) == Second.KNOB)) {
                setSecondColor(control, style.second);
            }
        }
    }

    void clear() {
        for (Control control : Control.values()) {
            styles.put(control, new Style());
        }
    }

    /** The color of a button while pressed: darker if it is light, otherwise lighter. */
    static int pressed(int color) {
        int red = color >> 16 & 0xFF, green = color >> 8 & 0xFF, blue = color & 0xFF;
        int towards = (299 * red + 587 * green + 114 * blue) / 1000 > 128 ? 0 : 255;
        return 0xFF000000 | mix(red, towards) << 16 | mix(green, towards) << 8 | mix(blue, towards);
    }

    private static int mix(int part, int towards) {
        return part + (towards - part) * 35 / 100;
    }

    /** To be remembered: a line for each control which was changed. */
    String encode() {
        StringBuilder lines = new StringBuilder();
        for (Map.Entry<Control, Style> entry : styles.entrySet()) {
            Style style = entry.getValue();
            if (!style.isOriginal()) {
                lines.append(entry.getKey().name()).append('\t')
                        .append(style.color).append('\t')
                        .append(style.second).append('\t')
                        .append(style.transparency).append('\t')
                        .append(style.text).append('\n');
            }
        }
        return lines.toString();
    }

    static Look decode(String lines) {
        Look look = new Look();
        for (String line : lines.split("\n")) {
            String[] parts = line.split("\t", -1);
            try {
                Control control = Control.valueOf(parts[0]);
                int color = Integer.parseInt(parts[1]), second = Integer.parseInt(parts[2]);
                int transparency = Integer.parseInt(parts[3]);
                look.setText(control, parts[4]);
                look.setColor(control, color);
                look.setSecondColor(control, second);
                look.setTransparency(control, transparency);
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
                // a line which cannot be read, or of a control there is no longer
            }
        }
        return look;
    }
}
