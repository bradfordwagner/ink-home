package dev.inkhome;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * How the home screen looks. Opened by holding the date and time.
 *
 *   app list: each app's own icon (1-bit) or the original letters
 *   size: the same thing the volume keys do on the home screen
 *
 * Nothing changes until Save.
 */
public class PersonalizeActivity extends Activity {

    private static final int INK = HomeActivity.INK;
    private static final int GRAPHITE = HomeActivity.GRAPHITE;

    private Fonts fonts;
    private Prefs prefs;
    private boolean compact;
    private boolean appIcons, cleanRefresh, homeOnLock;
    private float zoom;
    /** Volume key bindings being edited, saved with Save. */
    private final java.util.Map<String, String> keys = new java.util.HashMap<>();
    private final java.util.Map<String, TextView> keyValues = new java.util.HashMap<>();
    private TextView lettersChoice, iconsChoice, sizeText, refreshOn, refreshOff, lockOn, lockOff;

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
        appIcons = prefs.appIcons();
        cleanRefresh = prefs.cleanRefresh();
        homeOnLock = prefs.homeOnLock();
        zoom = prefs.zoom();
        for (String slot : KeyActions.SLOTS) keys.put(slot, prefs.keyAction(slot));
        setContentView(buildUi());
        refresh();
    }

    private View buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.WHITE);
        page.setPadding(dp(58, 20), dp(56, 20), dp(58, 20), dp(48, 20));

        page.addView(text("Personalize", sp(46, 28), fonts.display, INK));
        page.addView(text("How the home screen looks.", sp(20, 14), fonts.serif, GRAPHITE),
                below(dp(14, 8)));
        page.addView(rule(), below(dp(28, 16), dp(3, 2)));

        page.addView(label("app list"), below(dp(34, 18)));
        page.addView(iconChoice(), below(dp(14, 8)));

        page.addView(label("volume keys"), below(dp(38, 22)));
        for (String slot : KeyActions.SLOTS) page.addView(keyRow(slot), below(0));
        page.addView(text("On the home screen only. In other apps they stay volume.",
                sp(15, 11), fonts.mono, GRAPHITE), below(dp(10, 6)));

        page.addView(label("size"), below(dp(38, 22)));
        page.addView(sizeRow(), below(dp(14, 8)));

        page.addView(label("clean refresh"), below(dp(38, 22)));
        page.addView(refreshChoice(), below(dp(14, 8)));
        page.addView(text("A quick black flash when you come back home, to clear e-ink ghosting.",
                sp(15, 11), fonts.mono, GRAPHITE), below(dp(10, 6)));

        page.addView(label("home when locked"), below(dp(38, 22)));
        LinearLayout lockRow = new LinearLayout(this);
        lockOn = button("on", Color.WHITE, INK);
        lockOn.setOnClickListener(v -> { homeOnLock = true; refresh(); });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(56, 44), 1f);
        lp1.rightMargin = dp(12, 6);
        lockRow.addView(lockOn, lp1);
        lockOff = button("off", Color.WHITE, INK);
        lockOff.setOnClickListener(v -> { homeOnLock = false; refresh(); });
        lockRow.addView(lockOff, new LinearLayout.LayoutParams(0, dp(56, 44), 1f));
        page.addView(lockRow, below(dp(14, 8)));
        page.addView(text("When the screen turns off, go back to the home screen, so waking up starts here.",
                sp(15, 11), fonts.mono, GRAPHITE), below(dp(10, 6)));

        page.addView(new View(this), new LinearLayout.LayoutParams(0, dp(24, 20), 1f));
        page.addView(buttons());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Color.WHITE);
        scroll.addView(page, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    /** Letters (the original look) or each app's own icon, in black and white. */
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

    private View refreshChoice() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        refreshOn = button("on", Color.WHITE, INK);
        refreshOn.setOnClickListener(v -> {
            cleanRefresh = true;
            refresh();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56, 44), 1f);
        lp.rightMargin = dp(12, 6);
        row.addView(refreshOn, lp);
        refreshOff = button("off", Color.WHITE, INK);
        refreshOff.setOnClickListener(v -> {
            cleanRefresh = false;
            refresh();
        });
        row.addView(refreshOff, new LinearLayout.LayoutParams(0, dp(56, 44), 1f));
        return row;
    }

    /** "up · press ........ bigger", tap to change. */
    private View keyRow(final String slot) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, dp(16, 11), 0, dp(16, 11));
        line.addView(text(KeyActions.slotName(slot), sp(17, 13), fonts.monoMedium, INK),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView value = text("", sp(17, 13), fonts.mono, INK);
        value.setPaintFlags(value.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        line.addView(value);
        keyValues.put(slot, value);
        row.addView(line);
        View rule = new View(this);
        rule.setBackgroundColor(INK);
        row.addView(rule, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        row.setOnClickListener(v -> pickAction(slot));
        return row;
    }

    private void pickAction(final String slot) {
        final String[] codes = KeyActions.CHOICES;
        String[] names = new String[codes.length + 1];
        int checked = -1;
        for (int i = 0; i < codes.length; i++) {
            names[i] = KeyActions.name(this, codes[i]);
            if (codes[i].equals(keys.get(slot))) checked = i;
        }
        names[codes.length] = "open an app\u2026";
        if (keys.get(slot).startsWith(KeyActions.APP)) checked = codes.length;
        new android.app.AlertDialog.Builder(this)
                .setTitle("Volume " + KeyActions.slotName(slot))
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    d.dismiss();
                    if (which == codes.length) {
                        pickApp(slot);
                    } else {
                        keys.put(slot, codes[which]);
                        refresh();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void pickApp(final String slot) {
        final java.util.List<Apps.App> apps = Apps.load(this);
        String[] names = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) names[i] = apps.get(i).label;
        new android.app.AlertDialog.Builder(this)
                .setTitle("Open which app?")
                .setItems(names, (d, which) -> {
                    keys.put(slot, KeyActions.APP + apps.get(which).key());
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** smaller  [ 100% ]  bigger */
    private View sizeRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView smaller = button("−", Color.WHITE, INK);
        smaller.setOnClickListener(v -> nudge(-1));
        row.addView(smaller, new LinearLayout.LayoutParams(dp(72, 56), dp(56, 44)));
        sizeText = text("", sp(22, 16), fonts.monoMedium, INK);
        sizeText.setGravity(Gravity.CENTER);
        row.addView(sizeText, new LinearLayout.LayoutParams(0, dp(56, 44), 1f));
        TextView bigger = button("+", Color.WHITE, INK);
        bigger.setOnClickListener(v -> nudge(1));
        row.addView(bigger, new LinearLayout.LayoutParams(dp(72, 56), dp(56, 44)));
        return row;
    }

    private void nudge(int dir) {
        float z = Math.round((zoom + dir * Zoom.STEP) * 10f) / 10f;
        if (z < Zoom.MIN - 0.001f || z > Zoom.MAX + 0.001f) return;
        zoom = z;
        refresh();
    }

    private void refresh() {
        iconsChoice.setBackground(outline(appIcons ? INK : Color.WHITE));
        iconsChoice.setTextColor(appIcons ? Color.WHITE : INK);
        lettersChoice.setBackground(outline(appIcons ? Color.WHITE : INK));
        lettersChoice.setTextColor(appIcons ? INK : Color.WHITE);
        sizeText.setText(Math.round(zoom * 100) + "%");
        for (String slot : KeyActions.SLOTS) {
            keyValues.get(slot).setText(KeyActions.name(this, keys.get(slot)));
        }
        refreshOn.setBackground(outline(cleanRefresh ? INK : Color.WHITE));
        refreshOn.setTextColor(cleanRefresh ? Color.WHITE : INK);
        refreshOff.setBackground(outline(cleanRefresh ? Color.WHITE : INK));
        refreshOff.setTextColor(cleanRefresh ? INK : Color.WHITE);
        lockOn.setBackground(outline(homeOnLock ? INK : Color.WHITE));
        lockOn.setTextColor(homeOnLock ? Color.WHITE : INK);
        lockOff.setBackground(outline(homeOnLock ? Color.WHITE : INK));
        lockOff.setTextColor(homeOnLock ? INK : Color.WHITE);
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
            prefs.saveAppIcons(appIcons);
            prefs.saveZoom(zoom);
            for (String slot : KeyActions.SLOTS) prefs.saveKeyAction(slot, keys.get(slot));
            prefs.saveCleanRefresh(cleanRefresh);
            prefs.saveHomeOnLock(homeOnLock);
            finish();
        });
        row.addView(save, new LinearLayout.LayoutParams(0, dp(68, 50), 2f));
        return row;
    }

    // ---- helpers

    private TextView label(String s) {
        return text(s, sp(15, 12), fonts.mono, GRAPHITE);
    }

    private TextView button(String label, int fill, int ink) {
        TextView b = text(label, sp(19, 15), fonts.monoMedium, ink);
        b.setGravity(Gravity.CENTER);
        b.setBackground(outline(fill));
        return b;
    }

    private GradientDrawable outline(int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(dp(1.5f), INK);
        return g;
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
