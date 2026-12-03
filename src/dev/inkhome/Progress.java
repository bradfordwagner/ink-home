package dev.inkhome;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * How far through a file you are, read from Boox's library database, which
 * NeoReader keeps up to date. This isn't a documented interface: it's tried
 * quietly and if the firmware doesn't share it, there's simply no bar.
 *
 * Kindle keeps its position to itself, so Kindle shortcuts never get one.
 */
final class Progress {

    /** Places Boox firmware has kept its library metadata. First that answers wins. */
    private static final String[] TABLES = {
        "content://com.onyx.content.database.ContentProvider/Metadata",
        "content://com.onyx.android.sdk.data.provider/Metadata",
    };

    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Map<String, Float> known = new HashMap<>();

    private Progress() { }

    /** Last known fraction read, 0..1, or null for none. */
    static Float of(Books.Book b) {
        synchronized (known) {
            return known.get(b.target);
        }
    }

    /** Looks everything up again in the background; done runs if anything moved. */
    static void refresh(Context context, final Runnable done) {
        final Context c = context.getApplicationContext();
        final List<Books.Book> books = Books.load(c);
        worker.execute(() -> {
            boolean changed = false;
            for (Books.Book b : books) {
                if (b.isKindle()) continue;
                Float f = null;
                try {
                    f = lookup(c.getContentResolver(), b);
                } catch (Throwable ignored) {
                    // not shared on this firmware
                }
                synchronized (known) {
                    Float old = known.get(b.target);
                    if (f == null ? old != null : !f.equals(old)) {
                        if (f == null) known.remove(b.target);
                        else known.put(b.target, f);
                        changed = true;
                    }
                }
            }
            if (changed) main.post(done);
        });
    }

    private static Float lookup(ContentResolver r, Books.Book b) {
        String path = filePath(Uri.parse(b.target));
        String name = path == null ? null : path.substring(path.lastIndexOf('/') + 1);
        if (name == null) return null;
        for (String table : TABLES) {
            try (Cursor cur = r.query(Uri.parse(table), null, null, null, null)) {
                if (cur == null) continue;
                int pathCol = column(cur, "nativeAbsolutePath", "path", "filePath");
                int progCol = column(cur, "progress", "readingProgress");
                if (pathCol < 0 || progCol < 0) continue;
                while (cur.moveToNext()) {
                    String p = cur.getString(pathCol);
                    if (p == null) continue;
                    // exact path if we know it, else the same file name
                    if (p.equals(path) || p.endsWith("/" + name)) {
                        return parse(cur.getString(progCol));
                    }
                }
            } catch (SecurityException | IllegalArgumentException ignored) {
                // this table isn't there or isn't ours to read
            }
        }
        return null;
    }

    /** "45/320", "0.14", "14%" -> 0.14 */
    static Float parse(String s) {
        if (s == null) return null;
        s = s.trim();
        try {
            int slash = s.indexOf('/');
            if (slash > 0) {
                float a = Float.parseFloat(s.substring(0, slash).trim());
                float t = Float.parseFloat(s.substring(slash + 1).trim());
                return t > 0 ? clamp(a / t) : null;
            }
            if (s.endsWith("%")) return clamp(Float.parseFloat(s.substring(0, s.length() - 1)) / 100f);
            float f = Float.parseFloat(s);
            return clamp(f > 1f ? f / 100f : f);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static float clamp(float f) {
        return Math.max(0f, Math.min(1f, f));
    }

    private static int column(Cursor c, String... names) {
        for (String n : names) {
            for (int i = 0; i < c.getColumnCount(); i++) {
                if (c.getColumnName(i).equalsIgnoreCase(n)) return i;
            }
        }
        return -1;
    }

    /** "content://...externalstorage.documents/document/primary:Books/Dune.epub" -> /storage/emulated/0/Books/Dune.epub */
    private static String filePath(Uri uri) {
        try {
            String id = DocumentsContract.getDocumentId(uri);
            int colon = id.indexOf(':');
            if (colon < 0) return id.startsWith("/") ? id : null;
            String volume = id.substring(0, colon), rest = id.substring(colon + 1);
            if ("primary".equals(volume.toLowerCase(Locale.ROOT))) return "/storage/emulated/0/" + rest;
            if ("raw".equals(volume)) return rest;
            return "/storage/" + volume + "/" + rest;
        } catch (Exception e) {
            String last = uri.getLastPathSegment();
            return last == null ? null : "/" + last;
        }
    }
}
