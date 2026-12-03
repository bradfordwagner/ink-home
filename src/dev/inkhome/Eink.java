package dev.inkhome;

import android.graphics.Bitmap;
import android.graphics.Color;

/**
 * Pictures prepared for a black and white e-ink panel. The Palma and the other
 * Carta panels show 16 levels of grey; anything in between gets dithered by
 * the panel's own driver, badly. So we do it ourselves:
 *
 *   1. luminance only, no colour;
 *   2. contrast stretched so the darkest and lightest 1% become black and
 *      white (book covers are often low-contrast once the colour is gone);
 *   3. a gentle gamma lift, since e-ink greys read darker than on a screen;
 *   4. Floyd-Steinberg error diffusion to exactly 16 levels.
 */
final class Eink {

    private static final int LEVELS = 16;
    private static final float GAMMA = 0.85f;

    private Eink() { }

    static Bitmap grey(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight();
        int[] p = new int[w * h];
        src.getPixels(p, 0, w, 0, 0, w, h);
        for (int i = 0; i < p.length; i++) {
            int l = lum(p[i]);
            p[i] = Color.rgb(l, l, l);
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(p, 0, w, 0, 0, w, h);
        return out;
    }

    static Bitmap dither16(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight();
        int[] p = new int[w * h];
        src.getPixels(p, 0, w, 0, 0, w, h);

        // levels: find the 1st and 99th percentile
        int[] hist = new int[256];
        float[] v = new float[p.length];
        for (int i = 0; i < p.length; i++) {
            int l = lum(p[i]);
            v[i] = l;
            hist[l]++;
        }
        int lo = percentile(hist, p.length, 0.01f), hi = percentile(hist, p.length, 0.99f);
        if (hi - lo < 32) { // nearly flat picture: don't blow it up
            lo = 0;
            hi = 255;
        }
        float range = hi - lo;
        for (int i = 0; i < v.length; i++) {
            float x = Math.max(0f, Math.min(1f, (v[i] - lo) / range));
            v[i] = (float) Math.pow(x, GAMMA) * 255f;
        }

        // Floyd-Steinberg to 16 levels
        float step = 255f / (LEVELS - 1);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                float old = v[i];
                float q = Math.round(Math.max(0f, Math.min(255f, old)) / step) * step;
                float err = old - q;
                v[i] = q;
                if (x + 1 < w) v[i + 1] += err * 7 / 16f;
                if (y + 1 < h) {
                    if (x > 0) v[i + w - 1] += err * 3 / 16f;
                    v[i + w] += err * 5 / 16f;
                    if (x + 1 < w) v[i + w + 1] += err / 16f;
                }
            }
        }
        for (int i = 0; i < p.length; i++) {
            int g = Math.round(v[i]);
            p[i] = Color.rgb(g, g, g);
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(p, 0, w, 0, 0, w, h);
        return out;
    }

    private static int lum(int c) {
        return (299 * ((c >> 16) & 0xFF) + 587 * ((c >> 8) & 0xFF) + 114 * (c & 0xFF)) / 1000;
    }

    private static int percentile(int[] hist, int total, float f) {
        int target = Math.round(total * f), seen = 0;
        for (int i = 0; i < 256; i++) {
            seen += hist[i];
            if (seen >= target) return i;
        }
        return 255;
    }
}
