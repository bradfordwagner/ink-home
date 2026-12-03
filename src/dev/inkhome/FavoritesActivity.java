package dev.inkhome;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;

/**
 * Choosing and ordering favorites. Opened from "edit" above the app grid.
 *
 * Pick: every app, tap to tick. Ticked apps join the end of the list, so the
 * badge number is where each will sit on the home screen.
 *
 * Reorder: just the favorites. Tap one, then another, and they swap. No
 * dragging: on e-ink a drag is a smear of partial refreshes.
 *
 * Nothing is saved until Done.
 */
public class FavoritesActivity extends Activity {

    private static final int INK = HomeActivity.INK;
    private static final int GRAPHITE = HomeActivity.GRAPHITE;

    private Fonts fonts;
    private Prefs prefs;
    private boolean compact, appIcons;
    private List<Apps.App> all;
    private List<String> order;
    private boolean reordering;
    private int picked = -1;

    private GridLayout grid;
    private TextView modeLink, summary;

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
        all = Apps.load(this);
        // keep only pins for apps that are still installed, in their saved order
        order = new java.util.ArrayList<>();
        for (Apps.App a : Apps.favorites(all, prefs.favorites())) order.add(a.key());

        setContentView(buildUi());
        render();
    }

    private View buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.WHITE);
        page.setPadding(dp(58, 20), dp(56, 20), dp(58, 20), dp(48, 20));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.BOTTOM);
        top.addView(text("Favorites", sp(46, 28), fonts.display, INK),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        modeLink = text("", sp(17, 13), fonts.mono, INK);
        modeLink.setPaintFlags(modeLink.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        modeLink.setPadding(dp(16), dp(8), 0, dp(4));
        modeLink.setOnClickListener(v -> {
            reordering = !reordering;
            picked = -1;
            render();
        });
        top.addView(modeLink);
        page.addView(top);

        summary = text("", sp(18, 13), fonts.serif, GRAPHITE);
        summary.setLineSpacing(dp(4, 2), 1f);
        page.addView(summary, below(dp(12, 6), LinearLayout.LayoutParams.WRAP_CONTENT));
        page.addView(rule(), below(dp(24, 12), dp(3, 2)));

        grid = new GridLayout(this);
        grid.setColumnCount(compact ? 3 : 5);
        ScrollView scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(grid);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.topMargin = dp(12, 6);
        page.addView(scroll, sp);

        page.addView(rule(), below(0, dp(1)));
        page.addView(buttons(), below(dp(20, 12), LinearLayout.LayoutParams.WRAP_CONTENT));
        return page;
    }

    private void render() {
        modeLink.setText(reordering ? "‹ pick" : "reorder ›");
        modeLink.setVisibility(order.size() > 1 || reordering ? View.VISIBLE : View.GONE);
        int n = order.size();
        if (reordering) {
            summary.setText(picked < 0
                    ? "Tap a favorite, then tap where it should go. The two swap places."
                    : "Now tap the one to swap it with. Tap it again to let go.");
        } else {
            summary.setText(n == 0
                    ? "Tap the apps you want on the home screen. They appear in the order you tick them."
                    : n + " pinned. Tap to add or remove. New ones go at the end.");
        }

        grid.removeAllViews();
        List<Apps.App> shown = reordering ? Apps.favorites(all, order) : all;
        for (int i = 0; i < shown.size(); i++) {
            final Apps.App app = shown.get(i);
            final int position = i;
            int rank = order.indexOf(app.key());
            Tile tile = new Tile(this, app, compact, appIcons, false);
            tile.showBadge(rank >= 0, rank + 1);
            if (reordering) {
                tile.setPicked(position == picked);
                tile.setOnClickListener(v -> tapToSwap(position));
            } else {
                tile.setOnClickListener(v -> {
                    if (!order.remove(app.key())) order.add(app.key());
                    render();
                });
            }
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = dp(HomeActivity.TILE_HEIGHT, HomeActivity.TILE_HEIGHT_COMPACT);
            grid.addView(tile, lp);
        }
    }

    private void tapToSwap(int position) {
        if (picked < 0) {
            picked = position;
        } else if (picked == position) {
            picked = -1;
        } else {
            Collections.swap(order, picked, position);
            picked = -1;
        }
        render();
    }

    private View buttons() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancel = button("Cancel", Color.WHITE, INK);
        cancel.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(68, 50), 1f);
        cp.rightMargin = dp(16, 10);
        row.addView(cancel, cp);

        TextView done = button("Done", INK, Color.WHITE);
        done.setOnClickListener(v -> {
            prefs.saveFavorites(order);
            finish();
        });
        row.addView(done, new LinearLayout.LayoutParams(0, dp(68, 50), 2f));
        return row;
    }

    // ---- small helpers, as on the other screens

    private TextView button(String label, int fill, int ink) {
        TextView b = text(label, sp(19, 15), fonts.monoMedium, ink);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(dp(1.25f), INK);
        b.setBackground(g);
        return b;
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
