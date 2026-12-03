package dev.inkhome;

import android.content.Context;
import android.content.Intent;

/**
 * Turns the Boox front light on or off.
 *
 * Boox firmware listens for key events sent as a broadcast, and key 136 is
 * its "toggle front light" key. That's the same as the light button in the
 * control centre, so the brightness and warmth you'd set come back when it
 * turns on again. Not a documented interface: the key code comes from people
 * poking at the firmware, and a Boox update could change it.
 *
 * Holding the header still opens personalize; brightness itself is set in
 * Boox's control centre.
 */
final class FrontLight {

    private static final String SEND_KEY = "onyx.android.intent.send.key.event";
    private static final int TOGGLE_KEY = 136;
    private static final String BRIGHTNESS_DIALOG = "action.show.brightness.dialog";

    private FrontLight() { }

    static void toggle(Context c) {
        c.sendBroadcast(new Intent(SEND_KEY).putExtra("key_code", TOGGLE_KEY));
    }

    /** Boox's own brightness panel, for when the toggle isn't honoured. */
    static void showControls(Context c) {
        c.sendBroadcast(new Intent(BRIGHTNESS_DIALOG));
    }
}
