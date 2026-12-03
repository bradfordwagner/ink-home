package dev.inkhome;

import android.content.Context;

/**
 * Which size to lay out for. The 10" tablets get the original spacing; a
 * phone-shaped panel like the Palma (824 x 1648, about 410dp wide) gets
 * smaller type, tighter margins and two app columns.
 */
final class Screen {

    /** Anything narrower than a small tablet counts as compact. */
    private static final int COMPACT_BELOW_DP = 600;

    private Screen() { }

    static boolean isCompact(Context c) {
        return c.getResources().getConfiguration().smallestScreenWidthDp < COMPACT_BELOW_DP;
    }
}
