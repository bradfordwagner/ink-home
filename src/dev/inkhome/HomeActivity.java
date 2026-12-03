package dev.inkhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * The home screen. Top to bottom: the date, three big tiles, three small ones,
 * the installed apps, how far through the year we are, and a black status line
 * with the owner's name on it.
 *
 * Everything is black on white with no animation, so the panel never has to
 * do a full flash just to show the home screen.
 */
public class HomeActivity extends Activity {

    static final int INK = Color.BLACK;
    static final int GRAPHITE = 0xFF4A4A4A;

    private static final int COLUMNS = 3;
    private static final int COLUMNS_COMPACT = 2;
    private static final long TAB_REPEAT_MS = 1400;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private Fonts fonts;
    private Prefs prefs;
    /** Phone-sized panel (Palma and friends): smaller type, tighter spacing, two app columns. */
    private boolean compact;

    private GridLayout appGrid;
    private ScrollView scroll;
    private TextView listLabel, listToggle;
    /** Showing every app rather than just the pinned ones. */
    private boolean showAll;
    private OwnerLine owner;
    private TextView batteryText, uptimeText, yearText, dayText;
    private ImageView wifiIcon;
    private View yearBar;
    private Glyph batteryGlyph;

    private final BroadcastReceiver ticker = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) showBattery(intent);
            showWifi();
            showClockBits();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.setStatusBarColor(Color.WHITE);
        w.setNavigationBarColor(INK);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        fonts = Fonts.get(this);
        prefs = new Prefs(this);
        compact = Screen.isCompact(this);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        showOwner();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        showBattery(registerReceiver(ticker, filter));
        showWifi();
        showClockBits();
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(ticker);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home pressed while already here: back to favorites, back to the top
        if (showAll) {
            showAll = false;
            loadApps();
        }
        if (scroll != null) scroll.scrollTo(0, 0);
    }

    @Override
    public void onBackPressed() {
        // nowhere to go back to
    }

    // ---- layout

    private View buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(58, 20), dp(56, 18), dp(58, 20), 0);

        page.addView(header());
        page.addView(rule(), ruleParams(dp(3, 2), dp(26, 14), 0));

        page.addView(row(
                primary(Glyph.Kind.NOTEBOOK, "Notes", "notebooks, planner",
                        () -> open(stockTab("OPEN_NOTE"))),
                primary(Glyph.Kind.BOOKS, "Library", "books and PDFs",
                        () -> open(new Intent("com.onyx.action.LIBRARY"))),
                primary(Glyph.Kind.PEN, "Quick note", "blank page, pen ready",
                        this::openBlankNote)),
                widthMatch(dp(228, 120)));
        page.addView(rule(), ruleParams(dp(1), 0, 0));

        page.addView(row(
                secondary(Glyph.Kind.FOLDER, "Files", new Intent("com.onyx.action.STORAGE")),
                secondary(Glyph.Kind.SLIDERS, "Settings", new Intent("com.onyx.action.SETTING")),
                secondary(Glyph.Kind.GRID, "Boox home",
                        new Intent(HomeRouter.ACTION_MAIN_SCREEN).setComponent(HomeRouter.STOCK_MAIN))),
                widthMatch(dp(84, 52)));
        page.addView(rule(), ruleParams(dp(3, 2), 0, dp(18, 8)));

        page.addView(listHeader(), widthMatch(dp(36, 30)));

        appGrid = new GridLayout(this);
        appGrid.setColumnCount(compact ? COLUMNS_COMPACT : COLUMNS);
        scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(appGrid);
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        page.addView(yearRow(), widthMatch(dp(64, 40)));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.addView(page, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(statusLine(), widthMatch(dp(62, 46)));
        return root;
    }

    private View header() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.BOTTOM);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(clock("EEEE", "EEEE", sp(62, 34), fonts.display, INK));
        left.addView(clock("d MMMM yyyy", "d MMMM yyyy", sp(25, 15), fonts.serif, GRAPHITE));
        box.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        box.addView(clock("h:mm a", "HH:mm", sp(34, 22), fonts.serif, INK));
        return box;
    }

    private View primary(Glyph.Kind kind, String title, String sub, final Runnable action) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.addView(icon(new Glyph(kind, 1.35f, INK)), sized(dp(58, 30), dp(58, 30), 0, 0));

        TextView t = text(title, sp(29, 17), fonts.display, INK);
        t.setSingleLine(true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(18, 10);
        tp.bottomMargin = dp(5, 3);
        cell.addView(t, tp);
        TextView s = text(sub, sp(15, 11), fonts.mono, GRAPHITE);
        s.setMaxLines(2);
        s.setEllipsize(TextUtils.TruncateAt.END);
        if (compact) s.setPadding(0, 0, dp(6), 0);
        cell.addView(s);

        cell.setOnClickListener(v -> action.run());
        return cell;
    }

    private View secondary(Glyph.Kind kind, String title, final Intent intent) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.HORIZONTAL);
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.addView(icon(new Glyph(kind, 1.7f, INK)), sized(dp(30, 20), dp(30, 20), 0, dp(16, 8)));
        TextView t = text(title, sp(20, 13), fonts.monoMedium, INK);
        t.setSingleLine(true);
        cell.addView(t);
        cell.setOnClickListener(v -> open(intent));
        return cell;
    }

    private LinearLayout row(View... cells) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View cell : cells) {
            r.addView(cell, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        }
        return r;
    }

    /** "favorites" on the left, a switch to the other list on the right. */
    private View listHeader() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);

        listLabel = text("", sp(15, 12), fonts.monoBold, INK);
        box.addView(listLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        listToggle = text("", sp(15, 12), fonts.mono, GRAPHITE);
        listToggle.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        listToggle.setPadding(dp(16), 0, 0, 0);
        listToggle.setOnClickListener(v -> {
            showAll = !showAll;
            loadApps();
            scroll.scrollTo(0, 0);
        });
        box.addView(listToggle, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    private View yearRow() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);

        yearText = text("", sp(16, 12), fonts.monoBold, INK);
        box.addView(yearText);

        yearBar = new View(this);
        yearBar.setBackground(new YearBar(INK, GRAPHITE, dp(9, 6), dp(1.25f, 1f), dp(3, 2)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(20, 14), 1f);
        bp.leftMargin = dp(20, 10);
        bp.rightMargin = dp(20, 10);
        box.addView(yearBar, bp);

        dayText = text("", sp(16, 12), fonts.mono, GRAPHITE);
        box.addView(dayText);
        return box;
    }

    /** Owner on the left, device state on the right. Hold it to personalize. */
    private View statusLine() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(INK);
        bar.setPadding(dp(58, 20), 0, dp(58, 20), 0);

        owner = new OwnerLine(this);
        bar.addView(owner, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        uptimeText = text("", sp(17, 12), fonts.mono, Color.WHITE);
        bar.addView(uptimeText);
        wifiIcon = icon(new Glyph(Glyph.Kind.WIFI, 2f, Color.WHITE));
        bar.addView(wifiIcon, sized(dp(22, 15), dp(22, 15), dp(24, 12), 0));
        batteryGlyph = new Glyph(Glyph.Kind.BATTERY, 1.8f, Color.WHITE);
        bar.addView(icon(batteryGlyph), sized(dp(27, 19), dp(27, 19), dp(22, 10), dp(9, 5)));
        batteryText = text("", sp(17, 12), fonts.mono, Color.WHITE);
        bar.addView(batteryText);

        bar.setOnLongClickListener(v -> {
            startActivity(new Intent(this, PersonalizeActivity.class));
            return true;
        });
        return bar;
    }

    private void showOwner() {
        owner.show(prefs.name(), prefs.title(), prefs.mark(), "hold here to add your name");
    }

    // ---- apps

    private static final class App {
        final String label;
        final ComponentName component;
        final ResolveInfo info;

        App(String label, ComponentName component, ResolveInfo info) {
            this.info = info;
            this.label = label;
            this.component = component;
        }
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> apps = new ArrayList<>();
        for (ResolveInfo ri : pm.queryIntentActivities(query, 0)) {
            String pkg = ri.activityInfo.packageName;
            // skip ourselves and the stock launcher, which has its own tile
            if (pkg.equals(getPackageName()) || pkg.equals(HomeRouter.STOCK_MAIN.getPackageName())) continue;
            apps.add(new App(String.valueOf(ri.loadLabel(pm)).trim(),
                    new ComponentName(pkg, ri.activityInfo.name), ri));
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));

        // Pins for apps that have since been uninstalled are ignored, not shown.
        Set<String> pins = prefs.favorites();
        List<App> pinned = new ArrayList<>();
        for (App app : apps) {
            if (pins.contains(app.component.flattenToString())) pinned.add(app);
        }
        boolean favoritesOnly = !showAll && !pinned.isEmpty();

        if (pinned.isEmpty()) {
            listLabel.setText("all apps");
            listToggle.setText("hold an app to pin it");
            listToggle.setClickable(false);
        } else {
            listLabel.setText(favoritesOnly ? "favorites" : "all apps");
            listToggle.setText(favoritesOnly ? "all apps \u203A" : "\u2039 favorites");
            listToggle.setClickable(true);
        }

        boolean appIcons = prefs.appIcons();
        appGrid.removeAllViews();
        for (final App app : favoritesOnly ? pinned : apps) {
            final boolean isPinned = pins.contains(app.component.flattenToString());
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.HORIZONTAL);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setPadding(0, 0, dp(10, 8), 0);

            Drawable picture = appIcons ? appIcon(pm, app) : null;
            if (picture != null) {
                ImageView iv = icon(picture);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setColorFilter(GRAYSCALE);
                cell.addView(iv, sized(dp(40, 30), dp(40, 30), 0, dp(12, 9)));
            } else {
                String initial = app.label.isEmpty() ? "?" : app.label.substring(0, 1).toUpperCase();
                cell.addView(icon(new Monogram(initial, fonts.monoBold, dp(1.25f))),
                        sized(dp(32, 24), dp(32, 24), dp(4, 3), dp(16, 12)));
            }
            // in the full list, pinned apps stand out in bold
            TextView name = text(app.label, sp(18, 14),
                    isPinned && !favoritesOnly ? fonts.monoBold : fonts.mono, INK);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(name);

            cell.setOnClickListener(v -> open(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.component)
                    .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)));
            cell.setOnLongClickListener(v -> {
                appMenu(app, isPinned);
                return true;
            });

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = dp(62, 46);
            appGrid.addView(cell, lp);
        }
    }

    /** Colour icons turn to mush on a grey panel; flatten them to grey ourselves. */
    private static final ColorMatrixColorFilter GRAYSCALE;
    static {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(0f);
        GRAYSCALE = new ColorMatrixColorFilter(m);
    }

    private static Drawable appIcon(PackageManager pm, App app) {
        try {
            return app.info.loadIcon(pm);
        } catch (Exception e) {
            return null; // falls back to the letter
        }
    }

    /** Hold an app: pin or unpin it, or open its app info. */
    private void appMenu(final App app, boolean isPinned) {
        String[] choices = {
            isPinned ? "Remove from favorites" : "Add to favorites",
            "App info"
        };
        new AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(choices, (d, which) -> {
                    if (which == 0) {
                        prefs.toggleFavorite(app.component.flattenToString());
                        loadApps();
                    } else {
                        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", app.component.getPackageName(), null)));
                    }
                })
                .show();
    }

    // ---- status

    private void showBattery(Intent sticky) {
        if (sticky == null) return;
        int level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) return;
        batteryGlyph.setLevel(level / (float) scale);
        batteryText.setText(Math.round(100f * level / scale) + "%");
    }

    private void showWifi() {
        boolean on = false;
        try {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
            on = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        } catch (Exception ignored) {
            // can't tell, so don't claim a connection
        }
        wifiIcon.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void showClockBits() {
        long minutes = SystemClock.elapsedRealtime() / 60000;
        long d = minutes / 1440, h = minutes / 60 % 24, m = minutes % 60;
        uptimeText.setText(d > 0 ? "up " + d + "d " + h + "h" : h > 0 ? "up " + h + "h " + m + "m" : "up " + m + "m");

        Calendar now = Calendar.getInstance();
        yearText.setText(String.valueOf(now.get(Calendar.YEAR)));
        dayText.setText("day " + now.get(Calendar.DAY_OF_YEAR) + " of "
                + now.getActualMaximum(Calendar.DAY_OF_YEAR));
        yearBar.invalidate();
    }

    // ---- opening things

    /**
     * Boox's own quick-note action reuses whatever template you picked last.
     * To get a blank page we start the note editor ourselves, with the same
     * extras the stock quick-note screen sends but an empty background
     * (type 0, or 100 for the landscape one).
     */
    private void openBlankNote() {
        try {
            DisplayMetrics screen = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(screen);
            int blank = screen.widthPixels > screen.heightPixels ? 100 : 0;
            String title = "Quick note "
                    + new SimpleDateFormat("d MMM HH.mm", Locale.getDefault()).format(new Date());
            JSONObject note = new JSONObject()
                    .put("title", title)
                    .put("activeScene", 0)
                    .put("pageRect", new JSONObject().put("left", 0).put("top", 0)
                            .put("right", screen.widthPixels).put("bottom", screen.heightPixels))
                    .put("bkGroundRes", new JSONObject().put("type", blank)
                            .put("resId", String.valueOf(blank)).put("value", String.valueOf(blank))
                            .put("visible", true));
            startActivity(new Intent()
                    .setComponent(new ComponentName("com.onyx.android.note",
                            "com.onyx.android.note.note.ui.ScribbleActivity"))
                    .putExtra("OPEN_NOTE_BEAN", note.toString())
                    .putExtra("CREATE_NOTE_INTENT_ID", UUID.randomUUID().toString().replace("-", ""))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            // editor changed under us; the stock action still works
            open(new Intent("com.onyx.intent.action.QUICK_NOTE"));
        }
    }

    /**
     * Opens the stock screen on one of its tabs. Only Notes needs this; the
     * other tiles have screens of their own.
     *
     * The JSON has to carry every field the stock launcher sends itself. A
     * shorter one crashed it (NPE in onNewIntent) when I tried OPEN_STORAGE.
     */
    private static Intent stockTab(String action) {
        return new Intent(HomeRouter.ACTION_MAIN_SCREEN)
                .setComponent(HomeRouter.STOCK_MAIN)
                .putExtra("json", "{\"action\":\"" + action + "\",\"extras\":{},"
                        + "\"intentFlag\":-1,\"returnAction\":\"NOTHING\",\"tabType\":-1}");
    }

    private void open(final Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "Can't open that here", Toast.LENGTH_SHORT).show();
            return;
        }
        if (intent.hasExtra("json")) {
            // A tab request that arrives while the stock screen is still coming
            // to the front often gets ignored. Asking again once it has settled
            // helps, though it still misses now and then.
            handler.postDelayed(() -> {
                try {
                    startActivity(intent);
                } catch (Exception ignored) {
                    // first start went through, that's enough
                }
            }, TAB_REPEAT_MS);
        }
    }

    // ---- small view helpers

    private TextView text(String s, float sp, Typeface face, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    private TextClock clock(String fmt12, String fmt24, float sp, Typeface face, int color) {
        TextClock c = new TextClock(this);
        c.setFormat12Hour(fmt12);
        c.setFormat24Hour(fmt24);
        c.setTextSize(sp);
        c.setTextColor(color);
        c.setTypeface(face);
        c.setIncludeFontPadding(false);
        return c;
    }

    private ImageView icon(Drawable d) {
        ImageView v = new ImageView(this);
        v.setImageDrawable(d);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        return v;
    }

    private View rule() {
        View v = new View(this);
        v.setBackgroundColor(INK);
        return v;
    }

    private LinearLayout.LayoutParams ruleParams(int height, int top, int bottom) {
        LinearLayout.LayoutParams lp = widthMatch(height);
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        return lp;
    }

    private LinearLayout.LayoutParams widthMatch(int height) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height);
    }

    private LinearLayout.LayoutParams sized(int w, int h, int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.leftMargin = left;
        lp.rightMargin = right;
        return lp;
    }

    /** Full size on the 10" tablets, the second value on phone-sized panels. */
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
