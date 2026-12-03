package dev.inkhome;

import android.app.Activity;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;

/**
 * Clears e-ink ghosting when you come back to the home screen.
 *
 * Covers the screen in solid black for a moment and takes it away again. The
 * panel has to repaint every pixel twice, which wipes the faint traces the
 * last app left behind, the same as a full refresh. It doesn't rely on any
 * Boox-specific call, so it works whatever the firmware.
 */
final class CleanRefresh {

    /** Long enough for the panel to finish drawing black before it goes. */
    private static final long BLACK_MS = 140;

    private CleanRefresh() { }

    static void run(Activity a) {
        final ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        final View black = new View(a);
        black.setBackgroundColor(Color.BLACK);
        black.setClickable(true); // swallow taps while it's up
        decor.addView(black, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        black.postDelayed(() -> {
            decor.removeView(black);
            decor.invalidate();
        }, BLACK_MS);
    }
}
