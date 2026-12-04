package dev.inkhome;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shortcuts on the reading row: a Kindle book by its ASIN, or a file on the
 * device (EPUB, PDF, ...) that we were given lasting read access to.
 */
final class Books {

    static final String KINDLE_PACKAGE = "com.amazon.kindle";

    static final class Book {
        final String kind;   // "kindle" or "file"
        String title;
        /** Title is a stand-in we may replace with the real one once we find it. */
        boolean autoTitle;
        final String target; // ASIN, or content:// URI
        final String mime;   // files only

        Book(String kind, String title, String target, String mime, boolean autoTitle) {
            this.kind = kind;
            this.title = title;
            this.autoTitle = autoTitle;
            this.target = target;
            this.mime = mime;
        }

        boolean isKindle() {
            return "kindle".equals(kind);
        }

        /** The little black tag: kindle, epub, pdf, ... */
        String tag() {
            if (isKindle()) return "kindle";
            if (mime == null) return "file";
            if (mime.contains("epub")) return "epub";
            if (mime.contains("pdf")) return "pdf";
            if (mime.startsWith("text/")) return "txt";
            if (mime.contains("mobi")) return "mobi";
            return "file";
        }
    }

    private static final String KEY = "books";

    private Books() { }

    static List<Book> load(Context c) {
        List<Book> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(store(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String title = o.optString("title");
                // 1.3.0 builds saved the stand-in "Kindle book" without the flag
                boolean auto = o.optBoolean("autoTitle", "Kindle book".equals(title));
                out.add(new Book(o.getString("kind"), title,
                        o.getString("target"), o.optString("mime", null), auto));
            }
        } catch (Exception ignored) {
            // unreadable list: start again rather than crash the home screen
        }
        return out;
    }

    static void save(Context c, List<Book> books) {
        JSONArray a = new JSONArray();
        try {
            for (Book b : books) {
                JSONObject o = new JSONObject()
                        .put("kind", b.kind).put("title", b.title).put("target", b.target)
                        .put("autoTitle", b.autoTitle);
                if (b.mime != null) o.put("mime", b.mime);
                a.put(o);
            }
        } catch (Exception ignored) {
            return;
        }
        store(c).edit().putString(KEY, a.toString()).apply();
    }

    static void add(Context c, Book b) {
        List<Book> books = load(c);
        books.add(b);
        save(c, books);
    }

    private static final Pattern ASIN_IN_LINK = Pattern.compile(
            "(?:/dp/|/gp/product/|/product/|asin=)([A-Z0-9]{10})", Pattern.CASE_INSENSITIVE);
    private static final Pattern BARE_ASIN = Pattern.compile("^[A-Z0-9]{10}$", Pattern.CASE_INSENSITIVE);

    /** The ASIN from an Amazon link or a bare ASIN, or null. */
    static String asin(String input) {
        String s = input.trim();
        Matcher m = ASIN_IN_LINK.matcher(s);
        if (m.find()) return m.group(1).toUpperCase(Locale.ROOT);
        if (BARE_ASIN.matcher(s).matches()) return s.toUpperCase(Locale.ROOT);
        return null;
    }

    /**
     * Kindle: ask the app to open the book itself. If it won't take the link,
     * at least open Kindle. Files: hand them to whatever reads that type.
     */
    static void open(Context c, Book b) {
        // remembered for the volume-key "open current book" action
        store(c).edit().putString("lastBook", b.target).apply();
        if (b.isKindle()) {
            Intent book = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("kindle://book?action=open&asin=" + b.target))
                    .setPackage(KINDLE_PACKAGE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (tryStart(c, book)) return;
            Intent app = c.getPackageManager().getLaunchIntentForPackage(KINDLE_PACKAGE);
            if (app != null && tryStart(c, app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) return;
            Toast.makeText(c, "Kindle isn't installed", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent view = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse(b.target), b.mime != null ? b.mime : "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!tryStart(c, view)) {
            Toast.makeText(c, "Nothing here opens that file", Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean tryStart(Context c, Intent i) {
        try {
            c.startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private static SharedPreferences store(Context c) {
        return c.getSharedPreferences("inkhome", Context.MODE_PRIVATE);
    }

    /** The book last opened from Ink Home, or the first on the row if none is known. */
    static Book current(Context c) {
        List<Book> books = load(c);
        if (books.isEmpty()) return null;
        String last = store(c).getString("lastBook", null);
        for (Book b : books) if (b.target.equals(last)) return b;
        return books.get(0);
    }
}
