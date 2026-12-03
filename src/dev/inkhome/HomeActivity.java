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
import java.util.HashSet;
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

    private static final int COLUMNS = 5;
    private static final int COLUMNS_COMPACT = 3;
    static final int TILE_HEIGHT = 128;
    static final int TILE_HEIGHT_COMPACT = 86;
    private static final long TAB_REPEAT_MS = 1400;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private Fonts fonts;
    private Prefs prefs;
    /** Phone-sized panel (Palma and friends): smaller type, tighter spacing, two app columns. */
    private boolean compact;

    private GridLayout appGrid, bookGrid;
    private ScrollView scroll;
    private TextView listLabel, listToggle, editLink;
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
        BwIcon.forget();
        compact = Screen.isCompact(this);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        loadBooks();
        // covers, titles and progress arrive in the background
        Covers.fillIn(this, this::loadBooks);
        Progress.refresh(this, this::loadBooks);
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
        page.addView(rule(), ruleParams(dp(3, 2), dp(26, 14), dp(18, 8)));


        // reading row, then the apps, scrolling together
        LinearLayout lists = new LinearLayout(this);
        lists.setOrientation(LinearLayout.VERTICAL);
        lists.addView(readingHeader(), widthMatch(dp(36, 30)));
        bookGrid = new GridLayout(this);
        bookGrid.setColumnCount(compact ? 2 : 4);
        lists.addView(bookGrid, widthMatch(LinearLayout.LayoutParams.WRAP_CONTENT));
        lists.addView(rule(), ruleParams(dp(1), dp(14, 10), dp(8, 4)));
        lists.addView(listHeader(), widthMatch(dp(36, 30)));

        appGrid = new GridLayout(this);
        appGrid.setColumnCount(compact ? COLUMNS_COMPACT : COLUMNS);
        lists.addView(appGrid, widthMatch(LinearLayout.LayoutParams.WRAP_CONTENT));

        // Notes, Library, Files and the rest: used less often, so last.
        // Scroll down to reach them.
        lists.addView(rule(), ruleParams(dp(3, 2), dp(24, 14), 0));
        lists.addView(row(
                primary(Glyph.Kind.NOTEBOOK, "Notes", "notebooks, planner",
                        () -> open(stockTab("OPEN_NOTE"))),
                primary(Glyph.Kind.BOOKS, "Library", "books and PDFs",
                        () -> open(new Intent("com.onyx.action.LIBRARY"))),
                primary(Glyph.Kind.PEN, "Quick note", "blank page, pen ready",
                        this::openBlankNote)),
                widthMatch(dp(228, 120)));
        lists.addView(rule(), ruleParams(dp(1), 0, 0));
        lists.addView(row(
                secondary(Glyph.Kind.FOLDER, "Files", new Intent("com.onyx.action.STORAGE")),
                secondary(Glyph.Kind.SLIDERS, "Settings", new Intent("com.onyx.action.SETTING")),
                secondary(Glyph.Kind.GRID, "Boox home",
                        new Intent(HomeRouter.ACTION_MAIN_SCREEN).setComponent(HomeRouter.STOCK_MAIN))),
                widthMatch(dp(84, 52)));
        lists.addView(rule(), ruleParams(dp(1), 0, dp(12, 8)));
        scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(lists);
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

        editLink = text("", sp(15, 12), fonts.mono, INK);
        editLink.setPaintFlags(editLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        editLink.setGravity(Gravity.CENTER_VERTICAL);
        editLink.setPadding(dp(16), 0, dp(8), 0);
        editLink.setOnClickListener(v -> startActivity(new Intent(this, FavoritesActivity.class)));
        box.addView(editLink, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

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

    // ---- reading row

    private View readingHeader() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(text("reading", sp(15, 12), fonts.monoBold, INK),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = text("add", sp(15, 12), fonts.mono, INK);
        add.setPaintFlags(add.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setPadding(dp(16), 0, 0, 0);
        add.setOnClickListener(v -> startActivity(new Intent(this, AddBookActivity.class)));
        box.addView(add, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    private void loadBooks() {
        final List<Books.Book> books = Books.load(this);
        bookGrid.removeAllViews();
        if (books.isEmpty()) {
            TextView hint = text("A Kindle book or an EPUB, one tap from here.",
                    sp(15, 12), fonts.mono, GRAPHITE);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(0, bookGrid.getColumnCount()));
            bookGrid.addView(hint, lp);
            return;
        }
        int gap = dp(12, 6);
        int columns = bookGrid.getColumnCount();
        for (int i = 0; i < books.size(); i++) {
            final int index = i;
            final Books.Book book = books.get(i);
            View tile = bookTile(book);
            tile.setOnClickListener(v -> Books.open(this, book));
            tile.setOnLongClickListener(v -> {
                bookMenu(books, index);
                return true;
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = dp(BOOK_HEIGHT, BOOK_HEIGHT_COMPACT);
            lp.setMargins(0, 0, i % columns == columns - 1 ? 0 : gap, gap);
            bookGrid.addView(tile, lp);
        }
    }

    static final int BOOK_HEIGHT = 150;
    static final int BOOK_HEIGHT_COMPACT = 100;

    /**
     * Outlined box: the cover on the left (or a book glyph until there is one),
     * then the title, a black tag saying what it is, and how far in you are
     * when Boox shares that.
     */
    private View bookTile(Books.Book book) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        int pad = dp(8, 6);
        box.setPadding(pad, pad, dp(12, 8), pad);
        box.setBackground(outlined(Color.WHITE, dp(1.5f)));

        int coverH = dp(BOOK_HEIGHT, BOOK_HEIGHT_COMPACT) - 2 * pad;
        int coverW = Math.round(coverH * 2f / 3f);
        android.graphics.Bitmap cover = Covers.forDisplay(this, book, coverW, coverH);
        ImageView art = new ImageView(this);
        if (cover != null) {
            android.graphics.drawable.BitmapDrawable d =
                    new android.graphics.drawable.BitmapDrawable(getResources(), cover);
            d.setFilterBitmap(false); // already dithered at this exact size
            art.setImageDrawable(d);
            art.setScaleType(ImageView.ScaleType.CENTER);
            art.setBackground(outlined(Color.WHITE, dp(1)));
        } else {
            Glyph g = new Glyph(Glyph.Kind.BOOK, 1.5f, INK);
            art.setImageDrawable(g);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int gp = coverW / 4;
            art.setPadding(gp, gp, gp, gp);
            art.setBackground(outlined(Color.WHITE, dp(1)));
        }
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(coverW, coverH);
        ap.rightMargin = dp(12, 8);
        box.addView(art, ap);

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(book.title, sp(16, 12), fonts.monoBold, INK);
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView tag = text(book.tag(), sp(12, 9), fonts.monoBold, Color.WHITE);
        tag.setBackgroundColor(INK);
        tag.setPadding(dp(6, 4), dp(2, 1), dp(6, 4), dp(2, 1));
        words.addView(tag, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        Float read = Progress.of(book);
        if (read != null) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            View bar = new View(this);
            bar.setBackground(new ReadBar(read, dp(1)));
            row.addView(bar, new LinearLayout.LayoutParams(0, dp(8, 6), 1f));
            TextView pct = text(Math.round(read * 100) + "%", sp(12, 9), fonts.mono, INK);
            pct.setPadding(dp(8, 5), 0, 0, 0);
            row.addView(pct);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(8, 5);
            words.addView(row, rp);
        }
        box.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        return box;
    }

    /** An outlined bar filled solid black up to how far you've read. */
    private static final class ReadBar extends android.graphics.drawable.Drawable {
        private final float fraction;
        private final android.graphics.Paint ink = new android.graphics.Paint();
        private final float stroke;

        ReadBar(float fraction, float strokePx) {
            this.fraction = fraction;
            this.stroke = strokePx;
            ink.setColor(INK);
        }

        @Override
        public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds();
            ink.setStyle(android.graphics.Paint.Style.STROKE);
            ink.setStrokeWidth(stroke);
            c.drawRect(b.left + stroke / 2, b.top + stroke / 2, b.right - stroke / 2, b.bottom - stroke / 2, ink);
            ink.setStyle(android.graphics.Paint.Style.FILL);
            c.drawRect(b.left, b.top, b.left + b.width() * fraction, b.bottom, ink);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private android.graphics.drawable.GradientDrawable outlined(int fill, int stroke) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);
        g.setStroke(stroke, INK);
        return g;
    }

    /** Hold a book: rename it, move it first, or take it off the row. */
    private void bookMenu(final List<Books.Book> books, final int index) {
        final Books.Book book = books.get(index);
        String[] choices = index == 0
                ? new String[]{"Rename", "Remove"}
                : new String[]{"Rename", "Remove", "Move to front"};
        new AlertDialog.Builder(this)
                .setTitle(book.title)
                .setItems(choices, (d, which) -> {
                    if (which == 0) {
                        renameBook(books, book);
                    } else if (which == 1) {
                        books.remove(index);
                        if (!book.isKindle()) releaseFile(book);
                        Books.save(this, books);
                        loadBooks();
                    } else {
                        books.remove(index);
                        books.add(0, book);
                        Books.save(this, books);
                        loadBooks();
                    }
                })
                .show();
    }

    private void renameBook(final List<Books.Book> books, final Books.Book book) {
        final android.widget.EditText field = new android.widget.EditText(this);
        field.setText(book.title);
        field.setSingleLine(true);
        field.setSelection(book.title.length());
        android.widget.FrameLayout pad = new android.widget.FrameLayout(this);
        pad.setPadding(dp(24), dp(8), dp(24), 0);
        pad.addView(field);
        new AlertDialog.Builder(this)
                .setTitle("Rename")
                .setView(pad)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String t = field.getText().toString().trim();
                    if (!t.isEmpty()) {
                        book.title = t;
                        book.autoTitle = false; // theirs now; don't overwrite it
                    }
                    Books.save(this, books);
                    loadBooks();
                })
                .show();
    }

    /** Give back the lasting read access we took when the file was added. */
    private void releaseFile(Books.Book book) {
        try {
            getContentResolver().releasePersistableUriPermission(
                    Uri.parse(book.target), Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // already gone
        }
    }

    // ---- apps

    private void loadApps() {
        List<Apps.App> apps = Apps.load(this);
        List<String> order = prefs.favorites();
        Set<String> pins = new HashSet<>(order);
        List<Apps.App> pinned = Apps.favorites(apps, order);
        boolean favoritesOnly = !showAll && !pinned.isEmpty();

        if (pinned.isEmpty()) {
            listLabel.setText("all apps");
            editLink.setText("pick favorites \u203A");
            listToggle.setVisibility(View.GONE);
        } else {
            listLabel.setText(favoritesOnly ? "favorites" : "all apps");
            editLink.setText("edit");
            listToggle.setVisibility(View.VISIBLE);
            listToggle.setText(favoritesOnly ? "all apps \u203A" : "\u2039 favorites");
        }

        boolean appIcons = prefs.appIcons();
        appGrid.removeAllViews();
        for (final Apps.App app : favoritesOnly ? pinned : apps) {
            final boolean isPinned = pins.contains(app.key());
            // in the full list, pinned apps stand out in bold
            Tile tile = new Tile(this, app, compact, appIcons, isPinned && !favoritesOnly);
            tile.setOnClickListener(v -> open(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.component)
                    .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)));
            tile.setOnLongClickListener(v -> {
                appMenu(app, isPinned);
                return true;
            });
            appGrid.addView(tile, gridCell());
        }
    }

    private GridLayout.LayoutParams gridCell() {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = dp(TILE_HEIGHT, TILE_HEIGHT_COMPACT);
        return lp;
    }

    /** Hold an app: pin or unpin it, or open its app info. */
    private void appMenu(final Apps.App app, boolean isPinned) {
        String[] choices = {
            isPinned ? "Remove from favorites" : "Add to favorites",
            "App info"
        };
        new AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(choices, (d, which) -> {
                    if (which == 0) {
                        prefs.toggleFavorite(app.key());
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
