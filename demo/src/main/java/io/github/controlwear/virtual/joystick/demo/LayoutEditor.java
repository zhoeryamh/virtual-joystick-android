package io.github.controlwear.virtual.joystick.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

import io.github.controlwear.virtual.joystick.demo.ControlLayout.Control;

/**
 * Chooses the layout of the controls in the settings, and edits it, their look and what is
 * behind them in a small window over them. The layouts of the app stay as they are, a change to one is saved as a new
 * layout.
 */
class LayoutEditor {

    interface Listener {
        /** The controls are about to be edited: nothing is to be sent meanwhile. */
        void onEditStart();

        /** The layout is in use, after editing or choosing another. */
        void onLayoutUsed(ControlLayout layout);
    }

    private interface Naming {
        void name(String name);
    }

    private static final int SIZE_STEP = 5; // in percent
    private static final int MIN_SIZE = Math.round(ControlLayout.MIN_SCALE * 100);
    private static final int TRANSPARENCY_STEP = 5; // in percent
    private static final int AREA_STEP = 10; // in dp
    private static final int DIM_STEP = 5; // in percent

    private enum Page { LAYOUT, LOOK, BACKGROUND }

    private interface ColorChoice {
        void choose(int color);
    }

    /** To choose from, after the original one. */
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFBDBDBD, 0xFF444444, 0xFF000000,
            0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00897B, 0xFF1E88E5, 0xFF8E24AA,
            0xFFD81B60};
    private static final String[] COLOR_NAMES = {"White", "Light grey", "Dark grey", "Black",
            "Red", "Orange", "Yellow", "Green", "Teal", "Blue", "Purple", "Pink"};

    private final Activity activity;
    private final LayoutStore store;
    private final ControlsView controls;
    private final Listener listener;
    private final View bar, sizeRow, groupRow;
    private final TextView title, sizeLabel;
    private final SeekBar size;
    private final Switch shown, face;
    private final Button group, ungroup;
    private final Spinner presets;
    private final View layoutPage, lookPage;
    private final GridLayout colors, secondColors;
    private final SeekBar transparency;
    private final Button textButton;
    private final View stickRow, areaRow;
    private final Switch floating, follow;
    private final SeekBar areaWidth, areaHeight;
    private final BackgroundEditor backdrop;
    private final View backgroundPage;
    private final GridLayout backgroundColors;
    private final SeekBar dim;

    private Control selected;
    private boolean picking;
    private Page page = Page.LAYOUT;
    private boolean updating; // the widgets are being set, not used
    private String before; // the layout as editing began

    LayoutEditor(Activity activity, LayoutStore store, ControlsView controls, Listener listener) {
        this.activity = activity;
        this.store = store;
        this.controls = controls;
        this.listener = listener;
        bar = activity.findViewById(R.id.editor);
        title = activity.findViewById(R.id.editor_title);
        sizeRow = activity.findViewById(R.id.editor_size_row);
        sizeLabel = activity.findViewById(R.id.editor_size_label);
        size = activity.findViewById(R.id.editor_size);
        shown = activity.findViewById(R.id.editor_shown);
        face = activity.findViewById(R.id.editor_face);
        groupRow = activity.findViewById(R.id.editor_group_row);
        group = activity.findViewById(R.id.editor_group);
        ungroup = activity.findViewById(R.id.editor_ungroup);
        presets = activity.findViewById(R.id.preset);
        layoutPage = activity.findViewById(R.id.editor_layout_page);
        lookPage = activity.findViewById(R.id.editor_look_page);
        colors = activity.findViewById(R.id.editor_colors);
        secondColors = activity.findViewById(R.id.editor_second_colors);
        transparency = activity.findViewById(R.id.editor_transparency);
        textButton = activity.findViewById(R.id.editor_text);
        stickRow = activity.findViewById(R.id.editor_stick_row);
        areaRow = activity.findViewById(R.id.editor_area_row);
        floating = activity.findViewById(R.id.editor_floating);
        follow = activity.findViewById(R.id.editor_follow);
        areaWidth = activity.findViewById(R.id.editor_area_width);
        areaHeight = activity.findViewById(R.id.editor_area_height);
        backdrop = new BackgroundEditor(activity, store,
                activity.findViewById(R.id.background), this::showSelected);
        backgroundPage = activity.findViewById(R.id.editor_background_page);
        backgroundColors = activity.findViewById(R.id.editor_background_colors);
        dim = activity.findViewById(R.id.editor_dim);

        controls.setSource(store::load);
        controls.setLook(store.loadLook());
        bindBar();
        bindLook();
        bindFloating();
        bindBackground();
        bindPresets();
    }

    private void bindBar() {
        size.setMax((Math.round(ControlLayout.MAX_SCALE * 100) - MIN_SIZE) / SIZE_STEP);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser && selected != null) {
                    controls.getLayout().resize(selected, (MIN_SIZE + value * SIZE_STEP) / 100f);
                    controls.apply();
                    showSize();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                showSelected(); // where it stopped, if it could not go further
            }
        });
        shown.setOnCheckedChangeListener((button, checked) -> {
            if (!updating && selected != null) {
                controls.getLayout().setHidden(selected, !checked);
                controls.apply();
            }
        });
        face.setOnCheckedChangeListener((button, checked) -> {
            if (!updating) {
                controls.getLayout().setFaceGrouped(checked);
                controls.apply();
                showSelected();
            }
        });
        group.setOnClickListener(view -> {
            picking = !picking;
            controls.setPicking(picking);
            showSelected();
        });
        ungroup.setOnClickListener(view -> {
            controls.getLayout().ungroup(selected);
            controls.apply();
            showSelected();
        });
        click(R.id.editor_reset, view -> {
            if (page == Page.BACKGROUND) {
                backdrop.reset();
                showSelected();
            } else if (page == Page.LOOK) {
                controls.getLook().clear();
                controls.apply();
                showSelected();
            } else {
                ControlLayout layout = controls.getLayout();
                controls.setLayout(ControlLayout.preset(ControlLayout.DEFAULT, layout.width,
                        layout.height));
                select(null);
            }
        });
        click(R.id.editor_save_as, view -> askName("Save layout as", "", name -> {
            store.save(name, controls.getLayout());
            store.saveLook(controls.getLook());
            backdrop.save();
            finish();
        }));
        click(R.id.editor_cancel, view -> cancel());
        click(R.id.editor_done, view -> done());
        dragByTitle();
    }

    private void bindFloating() {
        floating.setOnCheckedChangeListener((button, checked) -> {
            if (!updating && selected != null) {
                controls.getLayout().setArea(selected, checked);
                controls.apply();
                showSelected();
            }
        });
        follow.setOnCheckedChangeListener((button, checked) -> {
            if (!updating && selected != null) {
                controls.getLayout().setFollow(selected, checked);
                controls.apply();
            }
        });
        SeekBar.OnSeekBarChangeListener sides = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser && selected != null) {
                    controls.getLayout().setAreaSize(selected, side(areaWidth), side(areaHeight));
                    controls.apply();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        };
        areaWidth.setOnSeekBarChangeListener(sides);
        areaHeight.setOnSeekBarChangeListener(sides);
    }

    private static float side(SeekBar bar) {
        return ControlLayout.MIN_AREA + bar.getProgress() * AREA_STEP;
    }

    /** @param length of the side of the area now, @param screen the longest it can be */
    private static void showSide(SeekBar bar, float length, float screen) {
        bar.setMax((int) Math.ceil((screen - ControlLayout.MIN_AREA) / AREA_STEP));
        bar.setProgress(Math.round((length - ControlLayout.MIN_AREA) / AREA_STEP));
    }

    private void bindLook() {
        click(R.id.editor_tab_layout, view -> showPage(Page.LAYOUT));
        click(R.id.editor_tab_look, view -> showPage(Page.LOOK));
        addSwatches(colors, color -> colorSelected(color, false));
        addSwatches(secondColors, color -> colorSelected(color, true));
        transparency.setMax(Look.MAX_TRANSPARENCY / TRANSPARENCY_STEP);
        transparency.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser && selected != null) {
                    for (Control member : controls.getLayout().members(selected)) {
                        controls.getLook().setTransparency(member, value * TRANSPARENCY_STEP);
                    }
                    controls.apply();
                    showSelected();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        click(R.id.editor_text, view -> askText(selected));
        click(R.id.editor_all, view -> {
            controls.getLook().copyToAll(selected);
            controls.apply();
            Toast.makeText(activity, "All controls have the colors of " + selected.label,
                    Toast.LENGTH_SHORT).show();
        });
    }

    private void bindBackground() {
        click(R.id.editor_tab_background, view -> showPage(Page.BACKGROUND));
        addSwatches(backgroundColors, color -> {
            backdrop.setColor(color);
            showSelected();
        });
        click(R.id.editor_picture, view -> backdrop.choosePicture());
        click(R.id.editor_picture_remove, view -> {
            backdrop.removePicture();
            showSelected();
        });
        dim.setMax(Background.MAX_DIM / DIM_STEP);
        dim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser) {
                    backdrop.setDim(value * DIM_STEP);
                    showSelected();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    /** The answer of the file picker. */
    void onActivityResult(int request, int result, Intent data) {
        if (isEditing()) { // the app may have been started again meanwhile
            backdrop.onActivityResult(request, result, data);
        }
    }

    private void colorSelected(int color, boolean second) {
        for (Control member : controls.getLayout().members(selected)) {
            if (second) {
                // a group may hold joysticks and buttons, whose second color differs
                if ((Look.second(member) == Look.Second.KNOB)
                        == (Look.second(selected) == Look.Second.KNOB)) {
                    controls.getLook().setSecondColor(member, color);
                }
            } else {
                controls.getLook().setColor(member, color);
            }
        }
        controls.apply();
        showSelected();
    }

    /** A round button for each color, the first one for the original color. */
    private void addSwatches(GridLayout grid, ColorChoice choice) {
        float dp = activity.getResources().getDisplayMetrics().density;
        for (int i = 0; i <= COLORS.length; i++) {
            int color = i == 0 ? Look.ORIGINAL : COLORS[i - 1];
            TextView swatch = new TextView(activity);
            swatch.setTag(color);
            swatch.setText(i == 0 ? "\u21BA" : ""); // an arrow going back
            swatch.setTextColor(Color.WHITE);
            swatch.setGravity(Gravity.CENTER);
            swatch.setContentDescription(i == 0 ? "Original color" : COLOR_NAMES[i - 1]);
            swatch.setOnClickListener(view -> choice.choose(color));
            GridLayout.LayoutParams size = new GridLayout.LayoutParams();
            size.width = size.height = Math.round(26 * dp);
            size.setMargins(Math.round(3 * dp), Math.round(2 * dp), Math.round(3 * dp),
                    Math.round(2 * dp));
            grid.addView(swatch, size);
        }
    }

    /** Rings the swatch of the color in use. */
    private void markSwatch(GridLayout grid, int chosen) {
        float dp = activity.getResources().getDisplayMetrics().density;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View swatch = grid.getChildAt(i);
            int color = (Integer) swatch.getTag();
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color); // the original one is see-through
            circle.setStroke(Math.round((color == chosen ? 3 : 1) * dp),
                    color == chosen ? 0xFF80CBC4 : 0x80FFFFFF);
            swatch.setBackground(circle);
            swatch.setSelected(color == chosen);
        }
    }

    private void showPage(Page shown) {
        page = shown;
        controls.setMover(page == Page.BACKGROUND ? backdrop : null);
        picking = false;
        controls.setPicking(false);
        showSelected();
    }

    private void askText(Control control) {
        String current = controls.getLook().text(control);
        EditText input = input(current.isEmpty() ? control.label : current);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(Look.MAX_TEXT)});
        input.setHint("Empty for " + control.label);
        new AlertDialog.Builder(activity)
                .setTitle("Text on " + control.label)
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", (dialog, which) -> {
                    String typed = input.getText().toString().trim();
                    controls.getLook().setText(control,
                            typed.equals(control.label) ? "" : typed);
                    controls.apply();
                })
                .show();
    }

    /** The window can be moved off whatever lies under it. */
    private void dragByTitle() {
        float[] grab = new float[2];
        title.setOnTouchListener((view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                grab[0] = bar.getTranslationX() - event.getRawX();
                grab[1] = bar.getTranslationY() - event.getRawY();
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                View screen = (View) bar.getParent();
                bar.setTranslationX(Math.max(-bar.getLeft(),
                        Math.min(grab[0] + event.getRawX(), screen.getWidth() - bar.getRight())));
                bar.setTranslationY(Math.max(-bar.getTop(), Math.min(grab[1] + event.getRawY(),
                        screen.getHeight() - bar.getTop() - title.getHeight())));
            }
            return true;
        });
    }

    private void bindPresets() {
        click(R.id.edit_layout, view -> start());
        click(R.id.rename_layout, view -> {
            String from = store.current();
            askName("Rename layout", from, name -> {
                store.rename(from, name);
                showPresets();
            });
        });
        click(R.id.delete_layout, view -> {
            String name = store.current();
            new AlertDialog.Builder(activity)
                    .setMessage("Delete the layout \"" + name + "\"?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (dialog, which) -> {
                        store.delete(name);
                        use();
                    })
                    .show();
        });
        presets.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long row) {
                String name = (String) parent.getItemAtPosition(position);
                if (!name.equals(store.current())) {
                    store.select(name);
                    use();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        showPresets();
    }

    private void showPresets() {
        List<String> names = store.names();
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(activity, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        presets.setAdapter(adapter);
        presets.setSelection(names.indexOf(store.current()));
        boolean own = !ControlLayout.isPreset(store.current());
        activity.findViewById(R.id.rename_layout).setEnabled(own);
        activity.findViewById(R.id.delete_layout).setEnabled(own);
    }

    /** Shows the chosen layout. */
    private void use() {
        showPresets();
        ControlLayout layout = controls.getLayout();
        if (layout != null) {
            controls.setLayout(store.load(layout.width, layout.height));
            listener.onLayoutUsed(controls.getLayout());
        }
    }

    boolean isEditing() {
        return controls.isEditing();
    }

    private void start() {
        if (controls.getLayout() == null) {
            return;
        }
        activity.findViewById(R.id.close_settings).performClick();
        listener.onEditStart();
        before = controls.getLayout().encode();
        bar.setVisibility(View.VISIBLE);
        controls.startEditing(this::touched);
        page = Page.LAYOUT;
        select(null);
    }

    private void touched(Control control) {
        if (picking) {
            controls.getLayout().toggleGrouped(selected, control);
            controls.apply();
            showSelected();
        } else {
            select(control);
        }
    }

    private void select(Control control) {
        selected = control;
        picking = false;
        controls.setPicking(false);
        controls.setSelected(control);
        showSelected();
    }

    /** Sets the window up for the selected control. */
    private void showSelected() {
        boolean any = selected != null;
        boolean looking = page == Page.LOOK;
        layoutPage.setVisibility(page == Page.LAYOUT ? View.VISIBLE : View.GONE);
        lookPage.setVisibility(looking && any ? View.VISIBLE : View.GONE);
        backgroundPage.setVisibility(page == Page.BACKGROUND ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.editor_tab_layout).setAlpha(page == Page.LAYOUT ? 1 : 0.45f);
        activity.findViewById(R.id.editor_tab_look).setAlpha(looking ? 1 : 0.45f);
        activity.findViewById(R.id.editor_tab_background)
                .setAlpha(page == Page.BACKGROUND ? 1 : 0.45f);
        if (page == Page.BACKGROUND) {
            showBackground();
            return;
        }
        sizeRow.setVisibility(any ? View.VISIBLE : View.GONE);
        shown.setVisibility(any && selected.isHideable() ? View.VISIBLE : View.GONE);
        groupRow.setVisibility(any ? View.VISIBLE : View.GONE);
        face.setVisibility(any && ControlLayout.isFaceButton(selected) ? View.VISIBLE : View.GONE);
        boolean stick = any && selected.isStick();
        stickRow.setVisibility(stick ? View.VISIBLE : View.GONE);
        areaRow.setVisibility(stick && controls.getLayout().isArea(selected)
                ? View.VISIBLE : View.GONE);
        if (!any) {
            title.setText(looking ? "Tap a control to change it" : "Drag to move, tap for more");
            return;
        }
        ControlLayout layout = controls.getLayout();
        List<Control> members = layout.members(selected);
        title.setText(picking ? "Tap what to group or ungroup"
                : members.size() == 1 ? selected.label : selected.label + " and "
                + (members.size() - 1) + " more");
        updating = true;
        size.setProgress((Math.round(layout.scale(selected) * 100) - MIN_SIZE + SIZE_STEP / 2)
                / SIZE_STEP);
        shown.setChecked(!layout.isHidden(selected));
        face.setChecked(layout.isFaceGrouped());
        if (selected.isStick()) {
            floating.setChecked(layout.isArea(selected));
            follow.setChecked(layout.follows(selected));
            follow.setEnabled(layout.isArea(selected));
            if (layout.isArea(selected)) {
                showSide(areaWidth, layout.widthOf(selected), layout.width);
                showSide(areaHeight, layout.heightOf(selected), layout.height);
            }
        }
        updating = false;
        group.setText(picking ? "Finish" : "Group with…");
        ungroup.setEnabled(!picking && layout.isGrouped(selected));
        showSize();
        if (looking) {
            showStyle();
        }
    }

    /** The page of the look, for the selected control. */
    private void showStyle() {
        Look look = controls.getLook();
        markSwatch(colors, look.color(selected));
        Look.Second second = Look.second(selected);
        activity.findViewById(R.id.editor_second_row)
                .setVisibility(second == Look.Second.NONE ? View.GONE : View.VISIBLE);
        this.<TextView>find(R.id.editor_second_label).setText(second == Look.Second.KNOB ? "Knob"
                : second == Look.Second.ICON ? "Icon" : "Text");
        markSwatch(secondColors, look.secondColor(selected));
        transparency.setProgress(look.transparency(selected) / TRANSPARENCY_STEP);
        this.<TextView>find(R.id.editor_transparency_label)
                .setText(look.transparency(selected) + "%");
        textButton.setVisibility(second == Look.Second.TEXT ? View.VISIBLE : View.GONE);
        textButton.setText("Text of " + selected.label + "…");
    }

    private void showBackground() {
        Background background = backdrop.get();
        title.setText(background.picture ? "Drag or pinch the picture"
                : "Pick a color or a picture");
        // a picture covers the color
        activity.findViewById(R.id.editor_background_color_row)
                .setVisibility(background.picture ? View.GONE : View.VISIBLE);
        activity.findViewById(R.id.editor_dim_row)
                .setVisibility(background.picture ? View.VISIBLE : View.GONE);
        activity.findViewById(R.id.editor_picture_remove).setEnabled(background.picture);
        markSwatch(backgroundColors, background.color);
        dim.setProgress(background.dim / DIM_STEP);
        this.<TextView>find(R.id.editor_dim_label).setText(background.dim + "%");
    }

    private void showSize() {
        sizeLabel.setText(Math.round(controls.getLayout().scale(selected) * 100) + "%");
    }

    /** Keeps the changes, those to a layout of the app as a new one. */
    private void done() {
        ControlLayout layout = controls.getLayout();
        if (!layout.encode().equals(before)) {
            String name = store.current();
            if (ControlLayout.isPreset(name)) {
                name = store.freeName();
                Toast.makeText(activity, "Saved as \"" + name + "\"", Toast.LENGTH_SHORT).show();
            }
            store.save(name, layout);
        }
        store.saveLook(controls.getLook());
        backdrop.save();
        finish();
    }

    /** Leaves the editor without the changes. */
    void cancel() {
        finish();
    }

    private <T extends View> T find(int id) {
        return activity.findViewById(id);
    }

    private void finish() {
        bar.setVisibility(View.GONE);
        controls.stopEditing();
        controls.setLook(store.loadLook()); // without what was not saved
        backdrop.load();
        use();
    }

    private void askName(String question, String name, Naming naming) {
        EditText input = input(name);
        input.setHint("Name");
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(question)
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .show();
        // set afterwards to stay open with a name which cannot be used
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String typed = input.getText().toString().trim();
            if (!typed.equals(name) && !store.isFree(typed)) {
                input.setError(typed.isEmpty() ? "Enter a name" : "This name is taken");
                return;
            }
            dialog.dismiss();
            if (!typed.equals(name)) {
                naming.name(typed);
            }
        });
    }

    /** A line to type in a dialog, with a text to start from. */
    private EditText input(String text) {
        EditText input = new EditText(activity);
        input.setSingleLine();
        input.setText(text);
        input.selectAll();
        // in landscape the keyboard would otherwise cover the whole screen, question and all
        input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        return input;
    }

    private void click(int id, View.OnClickListener listener) {
        activity.findViewById(id).setOnClickListener(listener);
    }
}
