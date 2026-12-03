package dev.inkhome;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.EnumMap;
import java.util.Map;

/**
 * Name, title and mark for the status line. Opened by holding the status
 * line on the home screen.
 */
public class PersonalizeActivity extends Activity {

    private static final String[] TITLES = {
        "software engineer", "designer", "writer", "student", "researcher", "reader"
    };
    private static final int MARK_COLUMNS = 6;
    private static final int INK = HomeActivity.INK;
    private static final int GRAPHITE = HomeActivity.GRAPHITE;

    private Fonts fonts;
    private Prefs prefs;
    private boolean compact;
    private EditText nameField, titleField;
    private OwnerLine preview;
    private Glyph.Kind mark;
    private boolean appIcons;
    private TextView lettersChoice, iconsChoice;
    private final Map<Glyph.Kind, FrameLayout> markCells = new EnumMap<>(Glyph.Kind.class);

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Zoom.apply(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setStatusBarColor(Color.WHITE);
        w.setNavigationBarColor(Color.WHITE);
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        fonts = Fonts.get(this);
        prefs = new Prefs(this);
        compact = Screen.isCompact(this);
        mark = prefs.mark();
        appIcons = prefs.appIcons();
        setContentView(buildUi());
        refresh();
    }

    private View buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.WHITE);
        page.setPadding(dp(58, 20), dp(56, 20), dp(58, 20), dp(48, 20));

        page.addView(text("Make it yours", sp(46, 28), fonts.display, INK));
        TextView intro = text("Your name and title sit on the black line at the foot of the "
                + "home screen. Leave either one empty to hide it.", sp(20, 14), fonts.serif, GRAPHITE);
        intro.setLineSpacing(dp(5, 3), 1f);
        page.addView(intro, below(dp(14, 8)));
        page.addView(rule(), below(dp(28, 16), dp(3, 2)));

        page.addView(label("name"), below(dp(34, 18)));
        nameField = field(prefs.name(), "your name", 24);
        page.addView(nameField, below(dp(10, 6)));
        page.addView(rule(), below(dp(10, 6), dp(1)));

        page.addView(label("title"), below(dp(34, 18)));
        titleField = field(prefs.title(), "what you do", 30);
        page.addView(titleField, below(dp(10, 6)));
        page.addView(rule(), below(dp(10, 6), dp(1)));
        page.addView(titleChips(), below(dp(18, 10)));

        page.addView(label("mark"), below(dp(38, 18)));
        page.addView(markGrid(), below(dp(14, 8)));

        page.addView(label("app list"), below(dp(38, 10)));
        page.addView(iconChoice(), below(dp(14, 8)));

        page.addView(label("preview"), below(dp(38, 18)));
        preview = new OwnerLine(this);
        preview.setBackgroundColor(INK);
        preview.setPadding(dp(28, 14), 0, dp(28, 14), 0);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(62, 46));
        pp.topMargin = dp(14, 8);
        page.addView(preview, pp);

        page.addView(new View(this), new LinearLayout.LayoutParams(0, dp(24, 20), 1f));
        page.addView(buttons());

        // Scrolls when the keyboard is up or the panel is short; fills the
        // screen otherwise so the buttons stay at the bottom.
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Color.WHITE);
        scroll.addView(page, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    /** Letters (the original look) or each app's own icon, in grey. */
    private View iconChoice() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        lettersChoice = button("letters", Color.WHITE, INK);
        lettersChoice.setOnClickListener(v -> {
            appIcons = false;
            refresh();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56, 44), 1f);
        lp.rightMargin = dp(12, 6);
        row.addView(lettersChoice, lp);
        iconsChoice = button("app icons", Color.WHITE, INK);
        iconsChoice.setOnClickListener(v -> {
            appIcons = true;
            refresh();
        });
        row.addView(iconsChoice, new LinearLayout.LayoutParams(0, dp(56, 44), 1f));
        return row;
    }

    private View titleChips() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (final String title : TITLES) {
            TextView chip = text(title, sp(15, 12), fonts.mono, INK);
            chip.setBackground(outline(Color.WHITE));
            chip.setPadding(dp(14, 10), dp(10, 8), dp(14, 10), dp(10, 8));
            chip.setOnClickListener(v -> {
                titleField.setText(title);
                titleField.setSelection(title.length());
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(10, 6);
            row.addView(chip, lp);
        }
        // six chips don't fit across a phone-sized panel, so they slide sideways
        HorizontalScrollView slide = new HorizontalScrollView(this);
        slide.setHorizontalScrollBarEnabled(false);
        slide.setOverScrollMode(View.OVER_SCROLL_NEVER);
        slide.addView(row);
        return slide;
    }

    private View markGrid() {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(MARK_COLUMNS);
        for (int i = 0; i < Glyph.MARKS.length; i++) {
            final Glyph.Kind kind = Glyph.MARKS[i];
            FrameLayout cell = new FrameLayout(this);
            ImageView picture = new ImageView(this);
            picture.setScaleType(ImageView.ScaleType.FIT_XY);
            cell.addView(picture, new FrameLayout.LayoutParams(dp(44, 28), dp(44, 28), Gravity.CENTER));
            cell.setOnClickListener(v -> {
                mark = kind;
                refresh();
            });
            markCells.put(kind, cell);

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = dp(96, 52);
            boolean lastColumn = i % MARK_COLUMNS == MARK_COLUMNS - 1;
            lp.setMargins(0, 0, lastColumn ? 0 : dp(12, 6), dp(12, 6));
            grid.addView(cell, lp);
        }
        return grid;
    }

    private View buttons() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancel = button("Cancel", Color.WHITE, INK);
        cancel.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(68, 50), 1f);
        cp.rightMargin = dp(16, 10);
        row.addView(cancel, cp);

        TextView save = button("Save", INK, Color.WHITE);
        save.setOnClickListener(v -> {
            prefs.save(nameField.getText().toString(), titleField.getText().toString(), mark);
            prefs.saveAppIcons(appIcons);
            finish();
        });
        row.addView(save, new LinearLayout.LayoutParams(0, dp(68, 50), 2f));
        return row;
    }

    /** Redraws the mark picker and the preview from the current choices. */
    private void refresh() {
        for (Map.Entry<Glyph.Kind, FrameLayout> e : markCells.entrySet()) {
            boolean chosen = e.getKey() == mark;
            e.getValue().setBackground(outline(chosen ? INK : Color.WHITE));
            ((ImageView) e.getValue().getChildAt(0)).setImageDrawable(
                    new Glyph(e.getKey(), 1.6f, chosen ? Color.WHITE : INK));
        }
        if (iconsChoice != null) {
            iconsChoice.setBackground(outline(appIcons ? INK : Color.WHITE));
            iconsChoice.setTextColor(appIcons ? Color.WHITE : INK);
            lettersChoice.setBackground(outline(appIcons ? Color.WHITE : INK));
            lettersChoice.setTextColor(appIcons ? INK : Color.WHITE);
        }
        preview.show(nameField.getText().toString().trim(),
                titleField.getText().toString().trim(), mark, "your name");
    }

    private EditText field(String value, String hint, int maxLength) {
        EditText f = new EditText(this);
        f.setText(value);
        f.setHint(hint);
        f.setHintTextColor(0xFF9A9A9A);
        f.setTextSize(sp(26, 18));
        f.setTextColor(INK);
        f.setTypeface(fonts.mono);
        f.setBackground(null);
        f.setPadding(0, 0, 0, 0);
        f.setSingleLine(true);
        f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        f.setImeOptions(EditorInfo.IME_ACTION_DONE);
        f.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        f.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                if (preview != null) refresh();
            }
        });
        return f;
    }

    private TextView button(String label, int fill, int ink) {
        TextView b = text(label, sp(19, 15), fonts.monoMedium, ink);
        b.setGravity(Gravity.CENTER);
        b.setBackground(outline(fill));
        return b;
    }

    private TextView label(String s) {
        return text(s, sp(15, 12), fonts.mono, GRAPHITE);
    }

    private TextView text(String s, float sp, Typeface face, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    private GradientDrawable outline(int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(dp(1.25f), INK);
        return g;
    }

    private View rule() {
        View v = new View(this);
        v.setBackgroundColor(INK);
        return v;
    }

    private LinearLayout.LayoutParams below(int gap) {
        return below(gap, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams below(int gap, int height) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, height);
        lp.topMargin = gap;
        return lp;
    }

    private int dp(float full, float small) {
        return dp(compact ? small : full);
    }

    private float sp(float full, float small) {
        return compact ? small : full;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
