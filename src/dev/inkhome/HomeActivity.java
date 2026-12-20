package dev.inkhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;


import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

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

    private final Handler handler = new Handler(Looper.getMainLooper());

    private Fonts fonts;
    private Prefs prefs;
    /** Phone-sized panel (Palma and friends): smaller type, tighter spacing, two app columns. */
    private boolean compact;

    private GridLayout appGrid, bookGrid;
    private TextView readingLabel, reorderLink, removeLink, addLink;
    /** Reading row in tap-to-swap mode, and the book picked for the swap. */
    private boolean reorderingBooks, removingBooks;
    /** Section options (add, reorder / find, edit, all apps) shown; title tap toggles. */
    private boolean readingOpen, appsOpen;
    private int pickedBook = -1;
    private TextView listLabel, listToggle, editLink;
    /** Showing every app rather than just the pinned ones. */
    private boolean showAll;
    private TextView batteryText;
    private float builtAtZoom;
    private Glyph batteryGlyph;
    private ImageView lightMark;
    private LinearLayout searchRow, updatesLine;
    private View searchWrap;
    private TextView updatesText, updatesAccess;
    private EditText searchField;
    private TextView findLink;
    /** What's typed in find, or null when find is closed. */
    private String query;
    /** App list loaded once when find opens, so typing doesn't re-scan. */
    private List<Apps.App> findApps;
    /** Reading row and bottom tiles: tucked away so find's results sit above the keyboard. */
    private final List<View> hideWhileFinding = new ArrayList<>();

    private final BroadcastReceiver ticker = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            showBattery(intent);
        }
    };

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Zoom.apply(base));
    }

    // ---- volume keys: a press and a double press each, set in personalize

    /**
     * Second press within this long makes a double press. The Palma's volume
     * keys report press and release together, when the key is let go, so a
     * hold can't be told apart; the second action is a double press instead.
     */
    private static final long DOUBLE_MS = 350;
    /** Key whose single press is waiting to see if a second follows, or 0. */
    private int pendingKey;
    private final Runnable singlePress = () -> {
        int k = pendingKey;
        pendingKey = 0;
        if (k != 0) runKeyAction(prefs.keyAction(slot(k, false)), k);
    };

    private static boolean isVolume(int keyCode) {
        return keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN;
    }

    /** The "hold" slots hold the double-press actions (same saved keys as before). */
    private String slot(int keyCode, boolean second) {
        boolean up = keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP;
        return second ? (up ? KeyActions.UP_HOLD : KeyActions.DOWN_HOLD)
                : (up ? KeyActions.UP_PRESS : KeyActions.DOWN_PRESS);
    }

    @Override
    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (!isVolume(keyCode)) return super.onKeyDown(keyCode, event);
        String press = prefs.keyAction(slot(keyCode, false));
        String twice = prefs.keyAction(slot(keyCode, true));
        if (KeyActions.VOLUME.equals(press) && KeyActions.VOLUME.equals(twice)) {
            return super.onKeyDown(keyCode, event); // plain volume, system handles it
        }
        if (event.getRepeatCount() > 0) return true;
        if (pendingKey == keyCode) {
            // second press in time: the double-press action, and no single
            appGrid.removeCallbacks(singlePress);
            pendingKey = 0;
            runKeyAction(twice, keyCode);
            return true;
        }
        if (pendingKey != 0) {
            // the other key was waiting: let its single press happen now
            appGrid.removeCallbacks(singlePress);
            singlePress.run();
        }
        if (KeyActions.NONE.equals(twice)) {
            runKeyAction(press, keyCode); // nothing on double: act straight away
            return true;
        }
        pendingKey = keyCode;
        appGrid.postDelayed(singlePress, DOUBLE_MS);
        return true;
    }

    @Override
    public boolean onKeyUp(int keyCode, android.view.KeyEvent event) {
        if (!isVolume(keyCode)) return super.onKeyUp(keyCode, event);
        String press = prefs.keyAction(slot(keyCode, false));
        String twice = prefs.keyAction(slot(keyCode, true));
        if (KeyActions.VOLUME.equals(press) && KeyActions.VOLUME.equals(twice)) {
            return super.onKeyUp(keyCode, event);
        }
        return true; // swallowed, so the system volume panel doesn't show
    }

    private void runKeyAction(String action, int keyCode) {
        if (action.startsWith(KeyActions.APP)) {
            android.content.ComponentName cn = KeyActions.app(action);
            if (cn != null) open(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER).setComponent(cn)
                    .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            return;
        }
        switch (action) {
            case KeyActions.BIGGER: resize(1); break;
            case KeyActions.SMALLER: resize(-1); break;
            case KeyActions.LIGHT: {
                FrontLight.Result r = FrontLight.toggle(this);
                if (r == FrontLight.Result.TOGGLED) {
                    appGrid.postDelayed(this::showLight, 300); // let the panel settle
                } else if (r == FrontLight.Result.NEEDS_PERMISSION) {
                    Toast.makeText(this, "Allow Ink Home to modify system settings, then press again",
                            Toast.LENGTH_LONG).show();
                    open(FrontLight.permissionScreen(this));
                } else if (r == FrontLight.Result.UNSUPPORTED) {
                    // show what the firmware said, so it can be fixed for this device
                    TextView report = new TextView(this);
                    report.setText(FrontLight.diagnose(this));
                    report.setTextSize(11);
                    report.setTypeface(android.graphics.Typeface.MONOSPACE);
                    report.setTextIsSelectable(true);
                    report.setPadding(dp(20), dp(8), dp(20), 0);
                    ScrollView box = new ScrollView(this);
                    box.addView(report);
                    new AlertDialog.Builder(this)
                            .setTitle("Front light didn't switch")
                            .setView(box)
                            .setPositiveButton("Brightness panel", (d, w) -> FrontLight.showPanel(this))
                            .setNegativeButton("Close", null)
                            .show();
                }
                break;
            }
            case KeyActions.BRIGHTNESS: KeyActions.brightnessPanel(this); break;
            case KeyActions.INVERT:
                if (!KeyActions.toggleInversion(this)) {
                    // no permission to flip it directly: open Android's colour
                    // inversion screen (or Accessibility), one tap from there
                    // TEMPORARY: show dark-mode related settings, to find Boox's switch
                    TextView rep = new TextView(this);
                    rep.setText(KeyActions.darkReport(this));
                    rep.setTextSize(11);
                    rep.setTypeface(android.graphics.Typeface.MONOSPACE);
                    rep.setTextIsSelectable(true);
                    rep.setPadding(dp(20), dp(8), dp(20), 0);
                    android.widget.ScrollView sv = new android.widget.ScrollView(this);
                    sv.addView(rep);
                    new AlertDialog.Builder(this)
                            .setTitle("Dark mode settings")
                            .setView(sv)
                            .setPositiveButton("Accessibility", (d, w) -> KeyActions.openInversionSettings(this))
                            .setNegativeButton("Close", null)
                            .show();
                }
                break;
            case KeyActions.REFRESH: CleanRefresh.run(this); break;
            case KeyActions.FIND: openFind(); break;
            case KeyActions.SCROLL_DOWN: appPage++; loadApps(); break; // next page of apps
            case KeyActions.SCROLL_UP: appPage--; loadApps(); break;
            case KeyActions.BOOK: {
                Books.Book b = KeyActions.currentBook(this);
                if (b != null) Books.open(this, b);
                else Toast.makeText(this, "No books on the reading row", Toast.LENGTH_SHORT).show();
                break;
            }
            case KeyActions.VOLUME: {
                android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
                if (am != null) am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC,
                        keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP
                                ? android.media.AudioManager.ADJUST_RAISE : android.media.AudioManager.ADJUST_LOWER,
                        android.media.AudioManager.FLAG_SHOW_UI);
                break;
            }
            default: break; // nothing
        }
    }

    /** Sun beside the battery while the front light is on. Asked off the main thread. */
    private void showLight() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            final Boolean on = FrontLight.isOn(app);
            runOnUiThread(() -> {
                if (lightMark != null) {
                    lightMark.setVisibility(Boolean.TRUE.equals(on) ? View.VISIBLE : View.GONE);
                }
            });
        }).start();
    }

    private void resize(int dir) {
        float z = Zoom.step(this, dir);
        if (z < 0) {
            Toast.makeText(this, dir > 0 ? "Largest size" : "Smallest size", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Size " + Math.round(z * 100) + "%", Toast.LENGTH_SHORT).show();
            recreate();
        }
    }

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
        builtAtZoom = Zoom.level(this);
        setContentView(fitBars(buildUi()));
    }

    /** Coming back from another app (not a dialog, not first start). */
    private boolean returning;

    @Override
    protected void onRestart() {
        super.onRestart();
        returning = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // size changed on the personalize screen: rebuild at the new size
        if (Math.abs(Zoom.level(this) - builtAtZoom) > 0.001f) {
            recreate();
            return;
        }
        loadApps();
        loadBooks();
        // covers, titles and progress arrive in the background
        Covers.fillIn(this, this::loadBooks);
        Progress.refresh(this, this::loadBooks);
        if (returning && prefs.cleanRefresh()) {
            // wait for the first frame so the flash wipes the real screen
            getWindow().getDecorView().post(() -> CleanRefresh.run(this));
        }
        returning = false;
        showLight();
        // the clock redraws itself once a minute; the battery when it changes
        showBattery(registerReceiver(ticker, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    @Override
    protected void onPause() {
        super.onPause();
        // leaving with a press still waiting: drop it
        if (appGrid != null) appGrid.removeCallbacks(singlePress);
        pendingKey = 0;
        try {
            unregisterReceiver(ticker);
        } catch (IllegalArgumentException ignored) {
            // onResume left early to rebuild at a new size, before registering
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home pressed while already here: back to favorites, back to the top
        if (showAll) {
            showAll = false;
            loadApps();
        }
        closeFind();
        if (readingOpen || appsOpen) {
            readingOpen = appsOpen = false;
            loadBooks();
            loadApps();
        }
                if (reorderingBooks || removingBooks) {
            removingBooks = false;
            reorderingBooks = false;
            pickedBook = -1;
            loadBooks();
        }
        // and back to the first page of each section
        if (bookPage != 0 || appPage != 0) {
            bookPage = appPage = 0;
            if (body != null) {
                loadBooks();
                loadApps();
            }
        }
    }

    @Override
    public void onBackPressed() {
        // nowhere to go back to
    }

    // ---- layout

    /**
     * Draw to the top edge and leave room only for system bars that are
     * actually on screen. Boox can hide the status bar, but a window laid out
     * the usual way still keeps an empty strip where it would be.
     */
    private View fitBars(final View root) {
        if (android.os.Build.VERSION.SDK_INT < 30) return root;
        getWindow().setDecorFitsSystemWindows(false);
        // Boox can hide the status bar, but Android still keeps room for it.
        // Hiding it here gives that room back; a swipe down shows it briefly.
        android.view.WindowInsetsController barCtl = getWindow().getInsetsController();
        if (barCtl != null) {
            barCtl.hide(android.view.WindowInsets.Type.statusBars());
            barCtl.setSystemBarsBehavior(
                    android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
        final int left = root.getPaddingLeft(), top = root.getPaddingTop(),
                right = root.getPaddingRight(), bottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.ime());
            v.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom + bars.bottom);
            return android.view.WindowInsets.CONSUMED;
        });
        return root;
    }


    private View buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(58, 20), dp(56, 4), dp(58, 20), 0);

        page.addView(header());
        page.addView(rule(), ruleParams(dp(3, 2), dp(26, 14), dp(18, 8)));

        // Reading and favorites share everything between the header and the
        // bottom bar. Each gets whole rows (see allocate()); what doesn't fit
        // goes on further pages, swiped sideways. Nothing scrolls.
        LinearLayout lists = new LinearLayout(this);
        lists.setOrientation(LinearLayout.VERTICAL);
        View rh = readingHeader();
        lists.addView(rh, widthMatch(dp(36, 30)));
        hideWhileFinding.add(rh);
        bookGrid = new GridLayout(this);
        bookGrid.setColumnCount(compact ? 2 : 4);
        bookPager = new SwipeFrame(this);
        bookPager.addView(bookGrid);
        bookPager.setListener(dir -> {
            bookPage += dir;
            loadBooks();
        });
        lists.addView(bookPager, widthMatch(0));
        hideWhileFinding.add(bookPager);
        View handle = splitHandle();
        lists.addView(handle, widthMatch(dp(HANDLE_PAD * 2 + 1)));
        hideWhileFinding.add(handle);
        lists.addView(listHeader(), widthMatch(dp(36, 30)));
        lists.addView(searchRow(), widthMatch(LinearLayout.LayoutParams.WRAP_CONTENT));

        appGrid = new GridLayout(this);
        appGrid.setColumnCount(compact ? COLUMNS_COMPACT : COLUMNS);
        appPager = new SwipeFrame(this);
        appPager.addView(appGrid);
        appPager.setListener(dir -> {
            appPage += dir;
            loadApps();
        });
        lists.addView(appPager, widthMatch(0));

        body = lists;
        // share out the rows again whenever the space changes (first layout,
        // keyboard up or down, size change)
        lists.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot) v.post(() -> {
                loadBooks();
                loadApps();
            });
        });
        page.addView(lists, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Files, Library and Settings: one slim line along the bottom
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.addView(rule(), ruleParams(dp(3, 2), dp(10, 6), 0));
        bar.addView(row(
                secondary(Glyph.Kind.FOLDER, "Files", new Intent("com.onyx.action.STORAGE")),
                secondary(Glyph.Kind.BOOKS, "Library", new Intent("com.onyx.action.LIBRARY")),
                secondary(Glyph.Kind.SLIDERS, "Settings", new Intent("com.onyx.action.SETTING")),
                audioButton()),
                widthMatch(dp(76, 52)));
        page.addView(bar, widthMatch(LinearLayout.LayoutParams.WRAP_CONTENT));
        hideWhileFinding.add(bar);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.addView(page, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    // ---- sharing the height between reading and favorites

    private LinearLayout body;
    private SwipeFrame bookPager, appPager;
    private int bookRows = 1, appRows = 1, bookCount, appCount, bookPage, appPage;
    /** Actual row heights after stretching to fill the space; 0 before the first layout. */
    private int bookRowPx, appRowPx;

    private int bookTileHeight() {
        return (bookRowPx > 0 ? bookRowPx : bookRowHeight()) - dp(12, 6);
    }
    private LinearLayout bookDots, appDots;

    private int bookRowHeight() {
        return dp(BOOK_HEIGHT, BOOK_HEIGHT_COMPACT) + dp(12, 6);
    }

    private int appRowHeight() {
        return dp(TILE_HEIGHT, TILE_HEIGHT_COMPACT);
    }

    /**
     * Each section starts with one row. Spare rows then go, one at a time, to
     * whichever section has more left over for later pages, until the space
     * is used or both fit. Returns true if anything changed.
     */
    private boolean allocate() {
        if (body == null || body.getHeight() == 0) return false;
        boolean finding = query != null;
        int bc = bookGrid.getColumnCount(), ac = appGrid.getColumnCount();
        int header = dp(36, 30);
        int fixed = header; // favorites header
        if (finding) {
            fixed += searchWrap.getHeight() > 0 ? searchWrap.getHeight() : dp(100, 84);
        } else {
            fixed += header + dpInt(HANDLE_PAD * 2 + 1); // reading header and the handle between
            if (bookCount == 0) fixed += dp(40, 30); // the "add a book" hint
        }
        int avail = body.getHeight() - fixed;
        int bh = bookRowHeight(), ah = appRowHeight();
        int needB = finding ? 0 : (bookCount + bc - 1) / bc;
        int needA = Math.max(1, (appCount + ac - 1) / ac);
        int b = needB > 0 ? 1 : 0, a = 1;
        int split = finding || needB == 0 ? -1 : prefs.bookRowsSplit();
        if (split > 0) {
            // dragged by hand: reading gets that many rows (as far as they fit,
            // leaving favorites one), favorites everything else that fits
            int maxB = Math.max(1, (avail - ah) / bh);
            b = Math.max(1, Math.min(split, maxB));
            a = Math.max(1, (avail - b * bh) / ah);
            avail -= b * bh + a * ah;
            return finish(b, a, Math.max(0, avail), bh, ah, finding);
        }
        avail -= b * bh + a * ah;
        while (true) {
            boolean canB = b < needB && avail >= bh;
            boolean canA = a < needA && avail >= ah;
            if (!canB && !canA) break;
            int overB = bookCount - b * bc, overA = appCount - a * ac;
            if (canB && (!canA || overB > overA)) {
                b++;
                avail -= bh;
            } else {
                a++;
                avail -= ah;
            }
        }
        return finish(b, a, Math.max(0, avail), bh, ah, finding);
    }

    /**
     * Rows are whole, so some height is usually left over. Rather than leave it
     * as a gap between the sections, the book rows are stretched to take it,
     * so the line sits right under the books. Stretch is capped at half a row; anything past that
     * (say, two apps and a big screen) stays as space under favorites.
     */
    private boolean finish(int b, int a, int spare, int bh, int ah, boolean finding) {
        // Books take the spare height (bigger covers read better); app rows
        // keep their natural height so favorites stays as tight as reading.
        // Only with no books on screen do the app rows stretch.
        int bookExtra = b > 0 ? spare : 0;
        int appExtra = b > 0 ? 0 : spare;
        int bRow = b > 0 ? bh + Math.min(bh / 2, bookExtra / b) : bh;
        int aRow = a > 0 ? ah + Math.min(ah / 2, appExtra / a) : ah;
        boolean changed = b != bookRows || a != appRows || bRow != bookRowPx || aRow != appRowPx;
        bookRows = b;
        appRows = a;
        bookRowPx = bRow;
        appRowPx = aRow;
        // no books: just room for the "add a book" line
        setHeight(bookPager, b > 0 ? b * bRow : finding ? 0 : dp(40, 30));
        setHeight(appPager, a * aRow);
        return changed;
    }

    /** Space above and below the line in the handle, in dp. */
    private static final int HANDLE_PAD = 10;

    private int dpInt(float v) {
        return dp(v);
    }

    /**
     * The line between reading and favorites, with a small grip in the
     * middle. Drag it to move rows between the two; it snaps to whole rows.
     * Double-tap to go back to sharing automatically.
     */
    private View splitHandle() {
        final android.widget.FrameLayout h = new android.widget.FrameLayout(this);
        View line = rule();
        h.addView(line, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT, dp(1), Gravity.CENTER_VERTICAL));
        View grip = new View(this);
        grip.setBackgroundColor(INK);
        h.addView(grip, new android.widget.FrameLayout.LayoutParams(dp(40, 32), dp(5, 4), Gravity.CENTER));
        final android.view.GestureDetector taps = new android.view.GestureDetector(this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onDown(android.view.MotionEvent e) { return true; }
                    @Override public boolean onDoubleTap(android.view.MotionEvent e) {
                        prefs.saveBookRowsSplit(-1);
                        Toast.makeText(HomeActivity.this, "Sharing rows automatically", Toast.LENGTH_SHORT).show();
                        loadBooks();
                        loadApps();
                        return true;
                    }
                });
        h.setOnTouchListener(new View.OnTouchListener() {
            float startY;
            int startRows;
            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                taps.onTouchEvent(e);
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        startY = e.getRawY();
                        startRows = bookRows;
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        int rows = Math.max(1, startRows + Math.round((e.getRawY() - startY) / (float) Math.max(1, bookRowPx > 0 ? bookRowPx : bookRowHeight())));
                        if (rows != bookRows) {
                            prefs.saveBookRowsSplit(rows);
                            loadBooks();
                            loadApps();
                        }
                        return true;
                    }
                    default:
                        return true;
                }
            }
        });
        return h;
    }

    private static void setHeight(View v, int h) {
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp != null && lp.height != h) {
            lp.height = h;
            v.setLayoutParams(lp);
        }
    }

    /** Clamp a page number to the pages there are. */
    private static int clampPage(int pageNo, int count, int perPage) {
        int pages = perPage <= 0 ? 1 : Math.max(1, (count + perPage - 1) / perPage);
        return Math.max(0, Math.min(pageNo, pages - 1));
    }

    /** Small dots for the pages, filled for the one showing; tap one to go there. */
    private void showDots(LinearLayout dots, int count, int perPage, int current,
                          final java.util.function.IntConsumer go) {
        dots.removeAllViews();
        int pages = perPage <= 0 ? 1 : (count + perPage - 1) / perPage;
        if (pages <= 1) {
            dots.setVisibility(View.GONE);
            return;
        }
        dots.setVisibility(View.VISIBLE);
        int size = dp(9, 7), pad = dp(5, 4);
        for (int i = 0; i < pages; i++) {
            final int target = i;
            View d = new View(this);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(i == current ? INK : Color.WHITE);
            g.setStroke(dp(1.2f), INK);
            d.setBackground(g);
            // the tap target is bigger than the dot
            android.widget.FrameLayout hit = new android.widget.FrameLayout(this);
            hit.setPadding(pad, pad, pad, pad);
            hit.addView(d, new android.widget.FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            hit.setOnClickListener(v -> go.accept(target));
            dots.addView(hit);
        }
    }

    private View header() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.BOTTOM);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(clock("EEEE", "EEEE", sp(62, 30), fonts.display, INK));
        left.addView(clock("d MMMM yyyy", "d MMMM yyyy", sp(25, 15), fonts.serif, GRAPHITE));
        box.addView(left, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // time, with the battery tucked underneath
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        // The time column takes all the room right of the day name and the
        // time sits right-aligned in it, so a longer time ("10:12 AM") never
        // has to resize anything to fit.
        TextClock time = clock("h:mm a", "HH:mm", sp(34, 22), fonts.serif, INK);
        time.setSingleLine(true);
        time.setGravity(Gravity.END);
        right.addView(time, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout batt = new LinearLayout(this);
        batt.setOrientation(LinearLayout.HORIZONTAL);
        batt.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        // thin sun when the front light is on; nothing when it's off
        lightMark = icon(new Glyph(Glyph.Kind.SUN, 1.4f, INK));
        lightMark.setVisibility(View.GONE);
        batt.addView(lightMark, sized(dp(20, 14), dp(20, 14), 0, dp(8, 5)));
        batteryGlyph = new Glyph(Glyph.Kind.BATTERY, 1.6f, INK);
        batt.addView(icon(batteryGlyph), sized(dp(24, 17), dp(24, 17), 0, dp(6, 4)));
        batteryText = text("", sp(17, 12), fonts.mono, INK);
        batt.addView(batteryText);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(6, 4);
        right.addView(batt, bp);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rp.leftMargin = dp(12, 8);
        box.addView(right, rp);

        // hold the date and time to personalize
        box.setOnLongClickListener(v -> {
            startActivity(new Intent(this, PersonalizeActivity.class));
            return true;
        });
        return box;
    }

    /** Bottom bar button: icon over its name, centred, so four fit at any size. */
    private View secondary(Glyph.Kind kind, String title, final Intent intent) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(28, 20), dp(28, 20));
        ip.bottomMargin = dp(5, 3);
        cell.addView(icon(new Glyph(kind, 1.7f, INK)), ip);
        TextView t = text(title, sp(16, 11), fonts.monoMedium, INK);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        cell.addView(t);
        cell.setOnClickListener(v -> open(intent));
        return cell;
    }

    /** Bottom bar: opens the audio box with a slider per kind of sound. */
    private View audioButton() {
        View cell = secondary(Glyph.Kind.SPEAKER, "Audio", null);
        cell.setOnClickListener(v -> AudioPanel.show(this));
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

    /** Find: a line to type in, and cancel. Hidden until "find" is tapped. */
    private View searchRow() {
        searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(0, dp(4), 0, dp(10, 8));

        searchField = new EditText(this);
        searchField.setHint("app name");
        searchField.setHintTextColor(GRAPHITE);
        searchField.setTextColor(INK);
        searchField.setTextSize(sp(20, 15));
        searchField.setTypeface(fonts.mono);
        searchField.setSingleLine(true);
        // visible-password input skips the keyboard's word guessing, so each
        // letter reaches the field (and the list) the moment it's typed
        searchField.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        android.graphics.drawable.GradientDrawable line = new android.graphics.drawable.GradientDrawable();
        line.setColor(Color.WHITE);
        line.setStroke(dp(1.5f), INK);
        searchField.setBackground(line);
        searchField.setPadding(dp(12, 8), dp(8, 6), dp(12, 8), dp(8, 6));
        searchField.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence t, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable t) {
                if (query == null) return;
                query = t.toString().trim();
                appPage = 0;
                showUpdates();
                loadApps();
            }
        });
        // Enter / Go opens the top match
        searchField.setOnEditorActionListener((v, action, e) -> {
            if (appGrid.getChildCount() > 0) appGrid.getChildAt(0).performClick();
            return true;
        });
        searchRow.addView(searchField, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView cancel = text("cancel", sp(15, 12), fonts.mono, INK);
        cancel.setPaintFlags(cancel.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        cancel.setPadding(dp(16), dp(8), 0, dp(8));
        cancel.setOnClickListener(v -> closeFind());
        searchRow.addView(cancel);

        // a second line under the field: Play Store updates, with the count
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(searchRow);
        updatesLine = new LinearLayout(this);
        updatesLine.setGravity(Gravity.CENTER_VERTICAL);
        updatesLine.setPadding(0, 0, 0, dp(10, 8));
        updatesText = text("", sp(16, 12), fonts.monoMedium, INK);
        updatesText.setPaintFlags(updatesText.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        updatesText.setOnClickListener(v -> open(PlayUpdates.updatesScreen(this)));
        updatesLine.addView(updatesText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        updatesAccess = text("show count", sp(14, 11), fonts.mono, GRAPHITE);
        updatesAccess.setPaintFlags(updatesAccess.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        updatesAccess.setPadding(dp(12), dp(6), 0, dp(6));
        updatesAccess.setOnClickListener(v -> open(PlayUpdates.accessScreen()));
        updatesLine.addView(updatesAccess);
        wrap.addView(updatesLine);
        searchWrap = wrap;
        wrap.setVisibility(View.GONE);
        return wrap;
    }

    /**
     * The "Update apps" line in find: shown with nothing typed, or when what's
     * typed fuzzily matches "update". Carries the waiting count when known.
     */
    private void showUpdates() {
        if (updatesLine == null) return;
        boolean show = query == null || query.isEmpty()
                || fuzzyScore("update apps", query.toLowerCase(Locale.ROOT).replace(" ", "")) > Integer.MIN_VALUE;
        updatesLine.setVisibility(show ? View.VISIBLE : View.GONE);
        int n = PlayUpdates.waiting(this);
        updatesText.setText(n < 0 ? "Update apps \u203A"
                : n == 0 ? "Update apps \u00B7 none waiting \u203A"
                : "Update apps \u00B7 " + n + " waiting \u203A");
        updatesAccess.setVisibility(n < 0 ? View.VISIBLE : View.GONE);
    }

    private void openFind() {
        findApps = Apps.load(this);
        query = "";
        searchField.setText("");
        searchWrap.setVisibility(View.VISIBLE);
        showUpdates();
        for (View v : hideWhileFinding) v.setVisibility(View.GONE);
        appPage = 0;
        searchField.requestFocus();
        keyboard(true);
        loadApps();
    }

    private void closeFind() {
        if (query == null) return;
        query = null;
        findApps = null;
        keyboard(false);
        searchField.clearFocus();
        searchWrap.setVisibility(View.GONE);
        for (View v : hideWhileFinding) v.setVisibility(View.VISIBLE);
        loadApps();
    }

    private void keyboard(boolean show) {
        android.view.inputmethod.InputMethodManager im =
                getSystemService(android.view.inputmethod.InputMethodManager.class);
        if (im == null) return;
        if (show) im.showSoftInput(searchField, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        else im.hideSoftInputFromWindow(searchField.getWindowToken(), 0);
    }

    /**
     * Fuzzy matching, best first. Every typed letter has to appear in the name,
     * in order, but not next to each other: "kdl" finds Kindle, "gm" finds
     * Gmail and Google Maps. Scores favour letters at the start of the name or
     * of a word, and runs of letters together, so the obvious app comes first.
     */
    static List<Apps.App> matches(List<Apps.App> apps, String q) {
        String needle = q.toLowerCase(Locale.ROOT).replace(" ", "");
        List<Apps.App> hits = new ArrayList<>();
        final java.util.Map<Apps.App, Integer> scores = new java.util.HashMap<>();
        for (Apps.App a : apps) {
            int sc = fuzzyScore(a.label.toLowerCase(Locale.ROOT), needle);
            if (sc > Integer.MIN_VALUE) {
                hits.add(a);
                scores.put(a, sc);
            }
        }
        // highest score first; ties stay alphabetical (the list arrives sorted)
        hits.sort((x, y) -> Integer.compare(scores.get(y), scores.get(x)));
        return hits;
    }

    /** MIN_VALUE when not every letter is there in order. */
    private static int fuzzyScore(String name, String needle) {
        if (needle.isEmpty()) return 0;
        int score = 0, at = 0, run = 0, first = -1;
        for (int n = 0; n < needle.length(); n++) {
            char ch = needle.charAt(n);
            int found = -1;
            for (int i = at; i < name.length(); i++) {
                if (name.charAt(i) == ch) {
                    found = i;
                    break;
                }
            }
            if (found < 0) return Integer.MIN_VALUE;
            if (first < 0) first = found;
            boolean wordStart = found == 0 || !Character.isLetterOrDigit(name.charAt(found - 1));
            if (wordStart) score += 30;
            if (n > 0 && found == at) {
                run++;
                score += 15 * run; // letters together count for more and more
            } else {
                run = 0;
                score -= Math.min(found - at, 10); // small cost for each skipped letter
            }
            at = found + 1;
        }
        if (first == 0) score += 50;   // starts the name
        if (name.startsWith(needle)) score += 60; // typed exactly as the name begins
        score -= first;                // the earlier the better
        score -= name.length() / 4;    // shorter names edge ahead
        return score;
    }

    /** "favorites" on the left, a switch to the other list on the right. */
    private View listHeader() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);

        listLabel = text("", sp(15, 12), fonts.monoBold, INK);
        listLabel.setOnClickListener(v -> {
            if (query != null) return; // find has its own cancel
            appsOpen = !appsOpen;
            loadApps();
        });
        // the whole left side of the header is the tap target
        listLabel.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(listLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        appDots = new LinearLayout(this);
        appDots.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(appDots, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        findLink = text("find", sp(15, 12), fonts.mono, INK);
        findLink.setPaintFlags(findLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        findLink.setGravity(Gravity.CENTER_VERTICAL);
        findLink.setPadding(dp(16), 0, dp(8), 0);
        findLink.setOnClickListener(v -> openFind());
        box.addView(findLink, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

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
            appPage = 0;
            loadApps();
        });
        box.addView(listToggle, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    // ---- reading row

    private View readingHeader() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        readingLabel = text("reading", sp(15, 12), fonts.monoBold, INK);
        readingLabel.setOnClickListener(v -> {
            readingOpen = !readingOpen;
            loadBooks();
        });
        // the whole left side of the header is the tap target
        readingLabel.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(readingLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        bookDots = new LinearLayout(this);
        bookDots.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(bookDots, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        reorderLink = text("reorder", sp(15, 12), fonts.mono, INK);
        reorderLink.setPaintFlags(reorderLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        reorderLink.setGravity(Gravity.CENTER_VERTICAL);
        reorderLink.setPadding(dp(16), 0, dp(8), 0);
        reorderLink.setOnClickListener(v -> {
            reorderingBooks = !reorderingBooks;
            pickedBook = -1;
            loadBooks();
        });
        box.addView(reorderLink, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        removeLink = text("remove", sp(15, 12), fonts.mono, INK);
        removeLink.setPaintFlags(removeLink.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        removeLink.setGravity(Gravity.CENTER_VERTICAL);
        removeLink.setPadding(dp(16), 0, dp(8), 0);
        removeLink.setOnClickListener(v -> {
            removingBooks = !removingBooks;
            loadBooks();
        });
        box.addView(removeLink, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        TextView add = text("add", sp(15, 12), fonts.mono, INK);
        addLink = add;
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

        // reorder needs two or more, remove needs one; leave a mode that no longer fits
        if (books.size() < 2) reorderingBooks = false;
        if (books.isEmpty()) removingBooks = false;
        boolean busy = reorderingBooks || removingBooks;
        // options stay hidden until the title is tapped; a mode's "done" always shows
        reorderLink.setVisibility(books.size() > 1 && (reorderingBooks || readingOpen && !busy)
                ? View.VISIBLE : View.GONE);
        reorderLink.setText(reorderingBooks ? "done" : "reorder");
        removeLink.setVisibility(!books.isEmpty() && (removingBooks || readingOpen && !busy)
                ? View.VISIBLE : View.GONE);
        removeLink.setText(removingBooks ? "done" : "remove");
        addLink.setVisibility(readingOpen && !busy ? View.VISIBLE : View.GONE);
        readingLabel.setText(removingBooks ? "tap a book to remove"
                : !reorderingBooks ? "reading"
                : pickedBook < 0 ? "tap a book to move" : "tap where it goes");
        if (books.isEmpty()) {
            TextView hint = text(readingOpen ? "A Kindle book or an EPUB, one tap from here."
                    : "Tap \u201Creading\u201D to add a Kindle book or an EPUB.",
                    sp(15, 12), fonts.mono, GRAPHITE);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(0, bookGrid.getColumnCount()));
            bookGrid.addView(hint, lp);
            bookCount = 0;
            if (allocate()) loadApps();
            bookDots.setVisibility(View.GONE);
            return;
        }
        bookCount = books.size();
        if (allocate()) loadApps();
        int gap = dp(12, 6);
        int columns = bookGrid.getColumnCount();
        int perPage = Math.max(1, bookRows) * columns;
        bookPage = clampPage(bookPage, books.size(), perPage);
        showDots(bookDots, books.size(), perPage, bookPage, pg -> {
            bookPage = pg;
            loadBooks();
        });
        int start = bookPage * perPage, end = Math.min(books.size(), start + perPage);
        for (int i = start; i < end; i++) {
            final int index = i;
            final Books.Book book = books.get(i);
            View tile = bookTile(book);
            if (removingBooks) {
                // heavier frame: in this mode a tap removes instead of opening
                tile.setBackground(outlined(Color.WHITE, dp(3, 2)));
                tile.setOnClickListener(v -> confirmRemove(books, index));
                tile.setOnLongClickListener(null);
                GridLayout.LayoutParams rlp = new GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                rlp.width = 0;
                rlp.height = bookTileHeight();
                rlp.setMargins(0, 0, (i - start) % columns == columns - 1 ? 0 : gap, gap);
                bookGrid.addView(tile, rlp);
                continue;
            }
            if (reorderingBooks) {
                // the picked book gets a heavy frame until it's swapped or let go
                if (i == pickedBook) tile.setBackground(outlined(Color.WHITE, dp(4, 3)));
                tile.setOnClickListener(v -> swapBook(books, index));
                tile.setOnLongClickListener(null);
                GridLayout.LayoutParams rlp = new GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                rlp.width = 0;
                rlp.height = bookTileHeight();
                rlp.setMargins(0, 0, (i - start) % columns == columns - 1 ? 0 : gap, gap);
                bookGrid.addView(tile, rlp);
                continue;
            }
            tile.setOnClickListener(v -> Books.open(this, book));
            tile.setOnLongClickListener(v -> {
                bookMenu(books, index);
                return true;
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = bookTileHeight();
            lp.setMargins(0, 0, (i - start) % columns == columns - 1 ? 0 : gap, gap);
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

        int coverH = bookTileHeight() - 2 * pad;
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

    /** Remove mode: tap a book, confirm, it's gone. */
    private void confirmRemove(final List<Books.Book> books, final int index) {
        final Books.Book book = books.get(index);
        new AlertDialog.Builder(this)
                .setTitle("Remove from reading?")
                .setMessage(book.title)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> removeBook(books, index))
                .show();
    }

    private void removeBook(List<Books.Book> books, int index) {
        Books.Book book = books.remove(index);
        if (!book.isKindle()) releaseFile(book);
        //noinspection ResultOfMethodCallIgnored
        Covers.file(this, book).delete();
        Books.save(this, books);
        loadBooks();
    }

    /** Reorder mode: first tap picks a book, second tap swaps it there. */
    private void swapBook(List<Books.Book> books, int index) {
        if (pickedBook < 0) {
            pickedBook = index;
        } else if (pickedBook == index) {
            pickedBook = -1;
        } else {
            java.util.Collections.swap(books, pickedBook, index);
            Books.save(this, books);
            pickedBook = -1;
        }
        loadBooks();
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
                        removeBook(books, index);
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
        List<Apps.App> apps = query != null && findApps != null ? findApps : Apps.load(this);
        List<String> order = prefs.favorites();
        Set<String> pins = new HashSet<>(order);
        List<Apps.App> pinned = Apps.favorites(apps, order);
        boolean favoritesOnly = !showAll && !pinned.isEmpty();
        boolean finding = query != null;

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

        if (finding) {
            listLabel.setText("find");
            editLink.setVisibility(View.GONE);
            listToggle.setVisibility(View.GONE);
            findLink.setVisibility(View.GONE);
        } else {
            // options stay hidden until the title is tapped; while the full
            // list is showing, keep the way back to favorites in view
            boolean open = appsOpen || showAll;
            editLink.setVisibility(open ? View.VISIBLE : View.GONE);
            findLink.setVisibility(open ? View.VISIBLE : View.GONE);
            if (!open) listToggle.setVisibility(View.GONE);
        }

        List<Apps.App> shown = finding ? (query.isEmpty() ? apps : matches(apps, query))
                : favoritesOnly ? pinned : apps;
        appCount = shown.size();
        if (allocate()) loadBooks();
        int perPage = Math.max(1, appRows) * appGrid.getColumnCount();
        appPage = clampPage(appPage, shown.size(), perPage);
        showDots(appDots, shown.size(), perPage, appPage, pg -> {
            appPage = pg;
            loadApps();
        });
        int start = appPage * perPage;
        List<Apps.App> onPage = shown.subList(start, Math.min(shown.size(), start + perPage));
        boolean appIcons = prefs.appIcons();
        appGrid.removeAllViews();
        boolean first = true;
        for (final Apps.App app : onPage) {
            final boolean isPinned = pins.contains(app.key());
            // in the full list, pinned apps stand out in bold
            Tile tile = new Tile(this, app, compact, appIcons, isPinned && !favoritesOnly && !finding);
            // while finding, the top match is framed: Enter opens it
            if (finding && first && !query.isEmpty()) tile.setPicked(true);
            first = false;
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
        lp.height = appRowPx > 0 ? appRowPx : appRowHeight();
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

    // ---- opening things

    private void open(final Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "Can't open that here", Toast.LENGTH_SHORT).show();
            return;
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
