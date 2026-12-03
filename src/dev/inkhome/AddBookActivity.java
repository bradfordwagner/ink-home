package dev.inkhome;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Adds a shortcut to the reading row: paste a Kindle link, or pick a file.
 * Opened from "add" on the home screen.
 */
public class AddBookActivity extends Activity {

    private static final int PICK_FILE = 1;
    private static final int INK = HomeActivity.INK;
    private static final int GRAPHITE = HomeActivity.GRAPHITE;
    private static final String[] READABLE = {
        "application/epub+zip", "application/pdf", "text/plain",
        "application/x-mobipocket-ebook", "application/vnd.amazon.ebook"
    };

    private Fonts fonts;
    private boolean compact;
    private boolean kindle = true;
    private EditText linkField, titleField;
    private TextView kindleOption, fileOption, fileName, error;
    private View linkBlock, fileBlock;
    private Uri file;
    private String fileMime;
    /** The title field holds what we guessed from the file name, not what was typed. */
    private boolean titleFromFileName;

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
        compact = Screen.isCompact(this);
        setContentView(buildUi());
        refresh();
    }

    private View buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.WHITE);
        page.setPadding(dp(58, 20), dp(56, 20), dp(58, 20), dp(48, 20));

        page.addView(text("Add shortcut", sp(46, 28), fonts.display, INK));
        page.addView(text("One tap from home to the page.", sp(20, 14), fonts.serif, GRAPHITE),
                below(dp(14, 6)));
        page.addView(rule(dp(3, 2)), below(dp(24, 14), dp(3, 2)));

        kindleOption = option(Glyph.Kind.BOOK, "Kindle book", "paste its Amazon link");
        kindleOption.setOnClickListener(v -> {
            kindle = true;
            refresh();
        });
        page.addView(kindleOption, below(dp(24, 14)));

        LinearLayout lb = new LinearLayout(this);
        lb.setOrientation(LinearLayout.VERTICAL);
        linkField = field("amazon.com/dp/...", InputType.TYPE_TEXT_VARIATION_URI);
        lb.addView(linkField, below(dp(14, 10)));
        lb.addView(rule(dp(1)), below(dp(8, 6), dp(1)));
        TextView how = text("In the Kindle store or on amazon.com, Share the book and copy "
                + "the link. The ten-letter code after /dp/ works too.", sp(15, 11), fonts.mono, GRAPHITE);
        how.setLineSpacing(dp(3, 2), 1f);
        lb.addView(how, below(dp(8, 6)));
        linkBlock = lb;
        page.addView(lb);

        fileOption = option(Glyph.Kind.FOLDER, "File on device", "epub, pdf, txt");
        fileOption.setOnClickListener(v -> {
            kindle = false;
            refresh();
            pickFile();
        });
        page.addView(fileOption, below(dp(20, 14)));

        fileName = text("", sp(16, 12), fonts.mono, INK);
        fileName.setPaintFlags(fileName.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        fileName.setOnClickListener(v -> pickFile());
        fileBlock = fileName;
        page.addView(fileName, below(dp(14, 10)));

        page.addView(text("title", sp(15, 12), fonts.mono, GRAPHITE), below(dp(30, 20)));
        titleField = field("filled in for you if left blank", InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        titleField.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                // typing over our guess makes it theirs
                if (titleField.hasFocus()) titleFromFileName = false;
            }
        });
        page.addView(titleField, below(dp(10, 6)));
        page.addView(rule(dp(1)), below(dp(8, 6), dp(1)));

        error = text("", sp(15, 12), fonts.monoBold, INK);
        page.addView(error, below(dp(14, 10)));

        page.addView(new View(this), new LinearLayout.LayoutParams(0, dp(24, 16), 1f));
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

    private void refresh() {
        style(kindleOption, kindle);
        style(fileOption, !kindle);
        linkBlock.setVisibility(kindle ? View.VISIBLE : View.GONE);
        fileBlock.setVisibility(kindle ? View.GONE : View.VISIBLE);
        fileName.setText(file == null ? "choose a file ›" : displayName(file) + "  (change)");
    }

    private void pickFile() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, READABLE);
        try {
            startActivityForResult(pick, PICK_FILE);
        } catch (Exception e) {
            error.setText("This device has no file picker.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_FILE || result != RESULT_OK || data == null || data.getData() == null) return;
        file = data.getData();
        try {
            // keep access after a reboot, or the shortcut stops working
            getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // some providers don't offer lasting access; it still opens for now
        }
        fileMime = getContentResolver().getType(file);
        if (titleField.getText().toString().trim().isEmpty()) {
            String n = displayName(file);
            int dot = n.lastIndexOf('.');
            titleField.setText(dot > 0 ? n.substring(0, dot) : n);
            titleFromFileName = true;
        }
        error.setText("");
        refresh();
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
            // fall through to the last part of the URI
        }
        String last = uri.getLastPathSegment();
        return last != null ? last : "file";
    }

    private void add() {
        String title = titleField.getText().toString().trim();
        Books.Book book;
        if (kindle) {
            String asin = Books.asin(linkField.getText().toString());
            if (asin == null) {
                error.setText("Paste the book's Amazon link first.");
                return;
            }
            // left blank: a stand-in until the real title is fetched
            book = new Books.Book("kindle", title.isEmpty() ? "Kindle book" : title, asin, null,
                    title.isEmpty());
        } else {
            if (file == null) {
                error.setText("Choose a file first.");
                return;
            }
            // the file name until the book's own title is read out of it
            book = new Books.Book("file", title.isEmpty() ? displayName(file) : title,
                    file.toString(), fileMime, title.isEmpty() || titleFromFileName);
        }
        Books.add(this, book);
        finish();
    }

    private View buttons() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView cancel = button("Cancel", Color.WHITE, INK);
        cancel.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(68, 50), 1f);
        cp.rightMargin = dp(16, 10);
        row.addView(cancel, cp);
        TextView add = button("Add", INK, Color.WHITE);
        add.setOnClickListener(v -> add());
        row.addView(add, new LinearLayout.LayoutParams(0, dp(68, 50), 2f));
        return row;
    }

    // ---- helpers

    /** A choice box: glyph, bold name, grey hint. Black when chosen. */
    private TextView option(Glyph.Kind kind, String name, String hint) {
        TextView t = text(name + "\n" + hint, sp(18, 14), fonts.monoBold, INK);
        t.setTag(kind);
        t.setLineSpacing(dp(4, 3), 1f);
        t.setPadding(dp(18, 12), dp(16, 11), dp(18, 12), dp(16, 11));
        t.setCompoundDrawablePadding(dp(16, 10));
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private void style(TextView t, boolean chosen) {
        int fg = chosen ? Color.WHITE : INK;
        t.setBackground(outline(chosen ? INK : Color.WHITE));
        t.setTextColor(fg);
        Glyph g = new Glyph((Glyph.Kind) t.getTag(), 1.6f, fg);
        int s = dp(30, 22);
        g.setBounds(0, 0, s, s);
        t.setCompoundDrawables(g, null, null, null);
    }

    private EditText field(String hint, int variation) {
        EditText f = new EditText(this);
        f.setHint(hint);
        f.setHintTextColor(0xFF9A9A9A);
        f.setTextSize(sp(22, 16));
        f.setTextColor(INK);
        f.setTypeface(fonts.mono);
        f.setBackground(null);
        f.setPadding(0, 0, 0, 0);
        f.setSingleLine(true);
        f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | variation);
        f.setImeOptions(EditorInfo.IME_ACTION_DONE);
        return f;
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

    private View rule(int h) {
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
