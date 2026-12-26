package io.github.controlwear.virtual.joystick.demo;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * What is remembered of the controls: the layouts to choose from, those of the app and the saved
 * ones, which one is used, their look and what lies behind them.
 */
class LayoutStore {

    private static final String PREF_CURRENT = "layout_current";
    /** The names of the saved layouts, a line each. */
    private static final String PREF_NAMES = "layout_names";
    /** Followed by the name. */
    private static final String PREF_LAYOUT = "layout:";

    private static final String PREF_LOOK = "look";
    private static final String PREF_BACKGROUND = "background";

    private final SharedPreferences preferences;

    LayoutStore(SharedPreferences preferences) {
        this.preferences = preferences;
    }

    Look loadLook() {
        return Look.decode(preferences.getString(PREF_LOOK, ""));
    }

    void saveLook(Look look) {
        preferences.edit().putString(PREF_LOOK, look.encode()).apply();
    }

    Background loadBackground() {
        return Background.decode(preferences.getString(PREF_BACKGROUND, ""));
    }

    void saveBackground(Background background) {
        preferences.edit().putString(PREF_BACKGROUND, background.encode()).apply();
    }

    /** All of them, those of the app first. */
    List<String> names() {
        List<String> names = new ArrayList<>();
        for (String preset : ControlLayout.PRESETS) {
            names.add(preset);
        }
        for (String name : preferences.getString(PREF_NAMES, "").split("\n")) {
            if (!name.isEmpty()) {
                names.add(name);
            }
        }
        return names;
    }

    String current() {
        String name = preferences.getString(PREF_CURRENT, ControlLayout.DEFAULT);
        return names().contains(name) ? name : ControlLayout.DEFAULT;
    }

    void select(String name) {
        preferences.edit().putString(PREF_CURRENT, name).apply();
    }

    /** The one in use, for a screen of this size in dp. */
    ControlLayout load(float width, float height) {
        String name = current();
        return ControlLayout.isPreset(name) ? ControlLayout.preset(name, width, height)
                : ControlLayout.decode(preferences.getString(PREF_LAYOUT + name, ""), width, height);
    }

    /** Whether a new layout can take this name. */
    boolean isFree(String name) {
        if (name.isEmpty() || ControlLayout.isPreset(name)) {
            return false;
        }
        for (String other : names()) {
            if (other.equalsIgnoreCase(name)) {
                return false;
            }
        }
        return true;
    }

    /** A name for a layout the player did not name. */
    String freeName() {
        String name = "My layout";
        for (int number = 2; !isFree(name); number++) {
            name = "My layout " + number;
        }
        return name;
    }

    /** Saves a new or changed layout of the player and uses it. */
    void save(String name, ControlLayout layout) {
        List<String> names = saved();
        if (!names.contains(name)) {
            names.add(name);
        }
        preferences.edit()
                .putString(PREF_NAMES, lines(names))
                .putString(PREF_LAYOUT + name, layout.encode())
                .putString(PREF_CURRENT, name)
                .apply();
    }

    void rename(String from, String to) {
        List<String> names = saved();
        names.set(names.indexOf(from), to);
        preferences.edit()
                .putString(PREF_NAMES, lines(names))
                .putString(PREF_LAYOUT + to, preferences.getString(PREF_LAYOUT + from, ""))
                .remove(PREF_LAYOUT + from)
                .putString(PREF_CURRENT, to)
                .apply();
    }

    /** Removes a saved layout, the default one is used after. */
    void delete(String name) {
        List<String> names = saved();
        names.remove(name);
        preferences.edit()
                .putString(PREF_NAMES, lines(names))
                .remove(PREF_LAYOUT + name)
                .putString(PREF_CURRENT, ControlLayout.DEFAULT)
                .apply();
    }

    private List<String> saved() {
        List<String> names = names();
        return new ArrayList<>(names.subList(ControlLayout.PRESETS.length, names.size()));
    }

    private static String lines(List<String> names) {
        StringBuilder lines = new StringBuilder();
        for (String name : names) {
            lines.append(name).append('\n');
        }
        return lines.toString();
    }
}
