package dev.inkhome;

import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.util.HashMap;
import java.util.Map;

/**
 * Turns an app's icon into pure black on white, one bit per pixel, at the exact
 * size it will be shown. No grey, no smoothing: e-ink shows grey as dither and
 * soft edges as fuzz, so every pixel is either ink or paper.
 *
 * Best source first:
 *   1. the monochrome layer apps ship for Android 13 themed icons, already a
 *      clean one-colour glyph;
 *   2. the foreground layer of an adaptive icon, as a silhouette;
 *   3. anything else, split into ink and paper at the threshold that best
 *      separates its light and dark pixels (Otsu), flipped if that leaves
 *      mostly ink.
 */
final class BwIcon {

    private static final Map<String, Bitmap> cache = new HashMap<>();

    private BwIcon() { }

    static Bitmap get(PackageManager pm, Apps.App app, int px) {
        String key = app.key() + "@" + px;
        Bitmap b = cache.get(key);
        if (b == null) {
            try {
                b = render(app.info.loadIcon(pm), px);
            } catch (Exception e) {
                return null; // caller falls back to the letter
            }
            cache.put(key, b);
        }
        return b;
    }

    /** Icons can change when apps update; cheap enough to rebuild now and then. */
    static void forget() {
        cache.clear();
    }

    private static Bitmap render(Drawable icon, int px) {
        if (icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) icon;
            Drawable mono = Build.VERSION.SDK_INT >= 33 ? a.getMonochrome() : null;
            if (mono != null) return silhouette(mono, px, true);
            if (a.getForeground() != null) return silhouette(a.getForeground(), px, true);
        }
        return threshold(draw(icon, px, false), px);
    }

    /** Ink wherever the layer is more than half opaque. */
    private static Bitmap silhouette(Drawable layer, int px, boolean adaptiveLayer) {
        Bitmap src = draw(layer, px, adaptiveLayer);
        int[] p = new int[px * px];
        src.getPixels(p, 0, px, 0, 0, px, px);
        for (int i = 0; i < p.length; i++) {
            p[i] = (p[i] >>> 24) > 127 ? Color.BLACK : Color.WHITE;
        }
        return bits(p, px);
    }

    private static Bitmap threshold(Bitmap src, int px) {
        int[] p = new int[px * px];
        src.getPixels(p, 0, px, 0, 0, px, px);

        int[] hist = new int[256];
        int[] lum = new int[p.length];
        int opaque = 0;
        for (int i = 0; i < p.length; i++) {
            int c = p[i];
            if ((c >>> 24) < 128) {
                lum[i] = -1;
                continue;
            }
            int l = (299 * ((c >> 16) & 0xFF) + 587 * ((c >> 8) & 0xFF) + 114 * (c & 0xFF)) / 1000;
            lum[i] = l;
            hist[l]++;
            opaque++;
        }
        int t = otsu(hist, opaque);

        int ink = 0;
        for (int l : lum) if (l >= 0 && l < t) ink++;
        // A dark square with a light glyph would come out as a black block;
        // flip it so the glyph is the ink.
        boolean flip = opaque > 0 && ink > opaque * 0.6f;

        for (int i = 0; i < p.length; i++) {
            int l = lum[i];
            boolean dark = l >= 0 && (flip ? l >= t : l < t);
            p[i] = dark ? Color.BLACK : Color.WHITE;
        }
        return bits(p, px);
    }

    private static int otsu(int[] hist, int total) {
        if (total == 0) return 128;
        long sum = 0;
        for (int i = 0; i < 256; i++) sum += (long) i * hist[i];
        long sumB = 0;
        int wB = 0, best = 128;
        double max = -1;
        for (int t = 0; t < 256; t++) {
            wB += hist[t];
            if (wB == 0) continue;
            int wF = total - wB;
            if (wF == 0) break;
            sumB += (long) t * hist[t];
            double mB = sumB / (double) wB, mF = (sum - sumB) / (double) wF;
            double between = (double) wB * wF * (mB - mF) * (mB - mF);
            if (between > max) {
                max = between;
                best = t + 1;
            }
        }
        return best;
    }

    /**
     * Adaptive layers are 108 units with the icon in the middle 72, so they're
     * drawn half as large again and centred, cropping the bleed.
     */
    private static Bitmap draw(Drawable d, int px, boolean adaptiveLayer) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (adaptiveLayer) {
            int pad = Math.round(px * 0.25f);
            d.setBounds(-pad, -pad, px + pad, px + pad);
        } else {
            d.setBounds(0, 0, px, px);
        }
        d.draw(c);
        return b;
    }

    private static Bitmap bits(int[] p, int px) {
        Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        out.setPixels(p, 0, px, 0, 0, px, px);
        return out;
    }
}
