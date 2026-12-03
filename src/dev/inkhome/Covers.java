package dev.inkhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Covers and titles for the reading row, fetched once and kept on the device.
 *
 *   Kindle: the cover from Amazon's image server by ASIN, the title from the
 *   book's Amazon page. Both need the network once; after that they're local.
 *   EPUB: cover image and title out of the file itself.
 *   PDF: the first page, drawn.
 *
 * What's stored is a plain greyscale picture. The e-ink version is made at
 * display time, at the exact size shown: contrast stretched, then dithered to
 * the panel's 16 grey levels so it doesn't band or smear.
 */
final class Covers {

    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Set<String> inFlight = new HashSet<>();
    /** Amazon title lookups tried since the app started; one go each, not every resume. */
    private static final Set<String> titleTried = new HashSet<>();
    private static final Map<String, Bitmap> shown = new HashMap<>();

    /** Stored covers are no taller than this; the tile is smaller. */
    private static final int STORE_HEIGHT = 480;

    private Covers() { }

    static File file(Context c, Books.Book b) {
        File dir = new File(c.getFilesDir(), "covers");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return new File(dir, Integer.toHexString(b.target.hashCode()) + ".png");
    }

    /** The cover, dithered for e-ink at exactly w x h, or null if there isn't one yet. */
    static Bitmap forDisplay(Context c, Books.Book b, int w, int h) {
        File f = file(c, b);
        if (!f.exists()) return null;
        String key = f.getName() + "@" + w + "x" + h + "@" + f.lastModified();
        Bitmap out = shown.get(key);
        if (out == null) {
            Bitmap src = BitmapFactory.decodeFile(f.getPath());
            if (src == null) return null;
            out = Eink.dither16(cropToFill(src, w, h));
            shown.put(key, out);
        }
        return out;
    }

    /**
     * Fetches whatever covers and titles are missing, in the background, then
     * runs done on the main thread if anything changed. Safe to call on every
     * resume: books already done or in progress are skipped, and a book that
     * failed (offline, say) is tried again next time.
     */
    static void fillIn(Context context, Runnable done) {
        final Context c = context.getApplicationContext();
        final List<Books.Book> books = Books.load(c);
        for (final Books.Book b : books) {
            boolean needCover = !file(c, b).exists();
            boolean needTitle;
            synchronized (inFlight) {
                needTitle = b.autoTitle && (!b.isKindle() || titleTried.add(b.target));
            }
            if (!needCover && !needTitle) continue;
            final String id = b.target;
            synchronized (inFlight) {
                if (!inFlight.add(id)) continue;
            }
            worker.execute(() -> {
                boolean changed = false;
                try {
                    changed = b.isKindle() ? kindle(c, b, needCover, needTitle)
                            : localFile(c, b, needCover, needTitle);
                } catch (Throwable ignored) {
                    // offline, moved file, odd book: leave it for next time
                } finally {
                    synchronized (inFlight) {
                        inFlight.remove(id);
                    }
                }
                if (changed) main.post(done);
            });
        }
    }

    // ---- Kindle

    private static final String UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    private static boolean kindle(Context c, Books.Book b, boolean needCover, boolean needTitle) throws Exception {
        boolean changed = false;
        if (needCover) {
            byte[] img = get("https://images-na.ssl-images-amazon.com/images/P/" + b.target
                    + ".01._SCLZZZZZZZ_.jpg");
            Bitmap bmp = img == null ? null : BitmapFactory.decodeByteArray(img, 0, img.length);
            // a missing cover comes back as a 1x1 placeholder
            if (bmp != null && bmp.getWidth() > 40 && bmp.getHeight() > 40) {
                store(c, b, bmp);
                changed = true;
            }
        }
        if (needTitle) {
            byte[] page = get("https://www.amazon.com/dp/" + b.target);
            String title = page == null ? null : amazonTitle(new String(page, StandardCharsets.UTF_8));
            if (title != null) changed |= setTitle(c, b, title);
        }
        return changed;
    }

    private static final Pattern PRODUCT_TITLE =
            Pattern.compile("id=\"productTitle\"[^>]*>\\s*([^<]+?)\\s*<", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAGE_TITLE =
            Pattern.compile("<title>\\s*(?:Amazon\\.[a-z.]+:\\s*)?([^<]+?)\\s*</title>", Pattern.CASE_INSENSITIVE);

    /** The book's name from its Amazon page, or null (captcha, layout change). */
    static String amazonTitle(String html) {
        Matcher m = PRODUCT_TITLE.matcher(html);
        String t = m.find() ? m.group(1) : null;
        if (t == null) {
            m = PAGE_TITLE.matcher(html);
            if (m.find()) {
                t = m.group(1);
                // "Dune eBook : Herbert, Frank: Kindle Store" -> "Dune"
                int cut = t.indexOf(" eBook");
                if (cut < 0) cut = t.indexOf(" : ");
                if (cut > 0) t = t.substring(0, cut);
            }
        }
        if (t == null) return null;
        t = unescape(t).trim();
        // the captcha page and the "page not found" page have their own titles
        if (t.isEmpty() || t.startsWith("Amazon.com") || t.toLowerCase().contains("robot")
                || t.toLowerCase().contains("page not found")) return null;
        return t.replaceAll("\\s*\\((?:Kindle Edition|English Edition)\\)$", "");
    }

    private static String unescape(String s) {
        return s.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ");
    }

    private static byte[] get(String url) throws Exception {
        HttpURLConnection http = (HttpURLConnection) new URL(url).openConnection();
        http.setConnectTimeout(10000);
        http.setReadTimeout(15000);
        http.setRequestProperty("User-Agent", UA);
        http.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
        http.setInstanceFollowRedirects(true);
        try {
            if (http.getResponseCode() != 200) return null;
            try (InputStream in = http.getInputStream()) {
                return readAll(in, 4 << 20);
            }
        } finally {
            http.disconnect();
        }
    }

    // ---- files on the device

    private static boolean localFile(Context c, Books.Book b, boolean needCover, boolean needTitle) throws Exception {
        String tag = b.tag();
        if ("epub".equals(tag)) return epub(c, b, needCover, needTitle);
        if ("pdf".equals(tag) && needCover) {
            try (ParcelFileDescriptor fd = c.getContentResolver().openFileDescriptor(Uri.parse(b.target), "r");
                 PdfRenderer pdf = new PdfRenderer(fd)) {
                if (pdf.getPageCount() == 0) return false;
                try (PdfRenderer.Page page = pdf.openPage(0)) {
                    int h = STORE_HEIGHT;
                    int w = Math.max(1, Math.round(h * page.getWidth() / (float) page.getHeight()));
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    bmp.eraseColor(Color.WHITE);
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    store(c, b, bmp);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * An EPUB is a zip: META-INF/container.xml names the package file, which
     * has the title and says which image is the cover.
     */
    private static boolean epub(Context c, Books.Book b, boolean needCover, boolean needTitle) throws Exception {
        Map<String, byte[]> wanted = new HashMap<>();
        String container = new String(entry(c, b, "META-INF/container.xml"), StandardCharsets.UTF_8);
        String opfPath = attr(container, "rootfile", "full-path");
        if (opfPath == null) return false;
        String opf = new String(entry(c, b, opfPath), StandardCharsets.UTF_8);
        String base = opfPath.contains("/") ? opfPath.substring(0, opfPath.lastIndexOf('/') + 1) : "";

        boolean changed = false;
        if (needTitle) {
            String title = elementText(opf, "title");
            if (title != null && !title.trim().isEmpty()) changed |= setTitle(c, b, title.trim());
        }
        if (needCover) {
            String href = coverHref(opf);
            if (href != null) {
                byte[] img = entry(c, b, resolve(base, href));
                Bitmap bmp = img == null ? null : BitmapFactory.decodeByteArray(img, 0, img.length);
                if (bmp != null) {
                    store(c, b, bmp);
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** EPUB 3 marks the item with properties="cover-image"; EPUB 2 uses <meta name="cover">. */
    private static String coverHref(String opf) throws Exception {
        XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
        p.setInput(new StringReader(opf));
        String coverId = null;
        Map<String, String> hrefById = new HashMap<>();
        String epub3 = null;
        for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
            if (ev != XmlPullParser.START_TAG) continue;
            String name = p.getName();
            if ("meta".equals(name) && "cover".equals(p.getAttributeValue(null, "name"))) {
                coverId = p.getAttributeValue(null, "content");
            } else if ("item".equals(name)) {
                String id = p.getAttributeValue(null, "id");
                String href = p.getAttributeValue(null, "href");
                String props = p.getAttributeValue(null, "properties");
                String type = p.getAttributeValue(null, "media-type");
                if (id != null && href != null) hrefById.put(id, href);
                if (props != null && props.contains("cover-image")) epub3 = href;
                // some books just call it "cover"
                if (epub3 == null && coverId == null && id != null && id.toLowerCase().contains("cover")
                        && type != null && type.startsWith("image/")) {
                    coverId = id;
                }
            }
        }
        if (epub3 != null) return epub3;
        return coverId == null ? null : hrefById.get(coverId);
    }

    private static String elementText(String xml, String local) throws Exception {
        XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
        p.setInput(new StringReader(xml));
        for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
            if (ev == XmlPullParser.START_TAG) {
                String n = p.getName();
                if (n.equals(local) || n.endsWith(":" + local)) return p.nextText();
            }
        }
        return null;
    }

    private static String attr(String xml, String tag, String attribute) throws Exception {
        XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
        p.setInput(new StringReader(xml));
        for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
            if (ev == XmlPullParser.START_TAG && tag.equals(p.getName())) {
                return p.getAttributeValue(null, attribute);
            }
        }
        return null;
    }

    private static String resolve(String base, String href) {
        String path = base + Uri.decode(href);
        // fold "a/b/../c" into "a/c"
        java.util.ArrayDeque<String> parts = new java.util.ArrayDeque<>();
        for (String s : path.split("/")) {
            if (s.isEmpty() || s.equals(".")) continue;
            if (s.equals("..")) {
                if (!parts.isEmpty()) parts.removeLast();
            } else {
                parts.addLast(s);
            }
        }
        return String.join("/", parts);
    }

    /** One file out of the EPUB, read straight from the zip stream. */
    private static byte[] entry(Context c, Books.Book b, String name) throws Exception {
        try (InputStream raw = c.getContentResolver().openInputStream(Uri.parse(b.target));
             ZipInputStream zip = new ZipInputStream(raw)) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                if (e.getName().equals(name)) return readAll(zip, 16 << 20);
            }
        }
        return null;
    }

    // ---- storage

    private static boolean setTitle(Context c, Books.Book b, String title) {
        List<Books.Book> books = Books.load(c);
        for (Books.Book x : books) {
            if (x.target.equals(b.target) && x.autoTitle) {
                x.title = title;
                x.autoTitle = false;
                Books.save(c, books);
                return true;
            }
        }
        return false;
    }

    /** Greyscale, at most STORE_HEIGHT tall. */
    private static void store(Context c, Books.Book b, Bitmap src) throws Exception {
        Bitmap scaled = src;
        if (src.getHeight() > STORE_HEIGHT) {
            int w = Math.max(1, Math.round(src.getWidth() * STORE_HEIGHT / (float) src.getHeight()));
            scaled = Bitmap.createScaledBitmap(src, w, STORE_HEIGHT, true);
        }
        Bitmap grey = Eink.grey(scaled);
        File f = file(c, b);
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            grey.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        if (!tmp.renameTo(f)) throw new java.io.IOException("couldn't save cover");
    }

    /** Scales to cover w x h and trims the overflow, like centerCrop. */
    private static Bitmap cropToFill(Bitmap src, int w, int h) {
        float scale = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
        int sw = Math.max(w, Math.round(src.getWidth() * scale));
        int sh = Math.max(h, Math.round(src.getHeight() * scale));
        Bitmap scaled = Bitmap.createScaledBitmap(src, sw, sh, true);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(scaled, -(sw - w) / 2f, -(sh - h) / 2f, null);
        return out;
    }

    private static byte[] readAll(InputStream in, int limit) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > limit) throw new java.io.IOException("too big");
        }
        return out.toByteArray();
    }
}
