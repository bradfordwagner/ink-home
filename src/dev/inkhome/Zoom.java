package dev.inkhome;

import android.content.Context;
import android.content.res.Configuration;

/**
 * How big everything is drawn, set with the volume keys on the home screen.
 *
 * Works by telling our screens the display is denser (or less dense) than it
 * is, the same thing Android's own "display size" setting does, so every
 * margin, icon and letter grows or shrinks together and nothing has to know
 * about it. The phone/tablet switch in Screen follows along: zoom far enough
 * in on a tablet and it gets the compact layout.
 */
final class Zoom {

    static final float MIN = 0.7f, MAX = 1.5f, STEP = 0.1f;

    private Zoom() { }

    /** Wrap an activity's base context so it lays out at the chosen size. */
    static Context apply(Context base) {
        float z = level(base);
        if (Math.abs(z - 1f) < 0.01f) return base;
        Configuration c = new Configuration(base.getResources().getConfiguration());
        c.densityDpi = Math.round(c.densityDpi * z);
        c.screenWidthDp = Math.round(c.screenWidthDp / z);
        c.screenHeightDp = Math.round(c.screenHeightDp / z);
        c.smallestScreenWidthDp = Math.round(c.smallestScreenWidthDp / z);
        return base.createConfigurationContext(c);
    }

    static float level(Context c) {
        return new Prefs(c).zoom();
    }

    /** One step bigger (+1) or smaller (-1). Returns the new level, or -1 if already at the end. */
    static float step(Context c, int direction) {
        Prefs prefs = new Prefs(c);
        float z = Math.round((prefs.zoom() + direction * STEP) * 10f) / 10f;
        if (z < MIN - 0.001f || z > MAX + 0.001f) return -1f;
        prefs.saveZoom(z);
        return z;
    }
}
