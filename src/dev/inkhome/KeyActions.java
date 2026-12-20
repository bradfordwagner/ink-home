package dev.inkhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;


/**
 * What the volume keys do on the home screen. Each key has a press and a
 * double press, four slots in all, set in personalize. (Stored under the old
 * "hold" names: the Palma's keys can't report a hold.)
 *
 * Stored as short codes; "app:" plus a component name opens that app.
 */
final class KeyActions {

    static final String UP_PRESS = "upPress", UP_HOLD = "upHold",
            DOWN_PRESS = "downPress", DOWN_HOLD = "downHold";
    static final String[] SLOTS = {UP_PRESS, UP_HOLD, DOWN_PRESS, DOWN_HOLD};

    static final String NONE = "none", VOLUME = "volume", BIGGER = "bigger", SMALLER = "smaller",
            LIGHT = "light", BRIGHTNESS = "brightness", REFRESH = "refresh", BOOK = "book",
            FIND = "find", SCROLL_DOWN = "scrollDown", SCROLL_UP = "scrollUp", INVERT = "invert", APP = "app:";

    /** Picker order; "open an app" is added after these. */
    static final String[] CHOICES = {
        LIGHT, BRIGHTNESS, INVERT, BIGGER, SMALLER, REFRESH, BOOK, FIND, SCROLL_DOWN, SCROLL_UP, VOLUME, NONE
    };

    private KeyActions() { }

    /** Out of the box: up bigger, down smaller, holds do nothing. */
    static String defaultFor(String slot) {
        switch (slot) {
            case UP_PRESS: return BIGGER;
            case DOWN_PRESS: return SMALLER;
            default: return NONE;
        }
    }

    static String slotName(String slot) {
        switch (slot) {
            case UP_PRESS: return "up · press";
            case UP_HOLD: return "up · double";
            case DOWN_PRESS: return "down · press";
            default: return "down · double";
        }
    }

    /** Short name for an action, as shown in personalize. */
    static String name(Context c, String action) {
        if (action.startsWith(APP)) return "open " + appLabel(c, action);
        switch (action) {
            case LIGHT: return "front light on/off";
            case BRIGHTNESS: return "brightness panel";
            case INVERT: return "invert colours";
            case BIGGER: return "bigger";
            case SMALLER: return "smaller";
            case REFRESH: return "clean refresh";
            case BOOK: return "open last book";
            case FIND: return "find";
            case SCROLL_DOWN: return "next page";
            case SCROLL_UP: return "previous page";
            case VOLUME: return "volume";
            default: return "nothing";
        }
    }

    static ComponentName app(String action) {
        return action.startsWith(APP) ? ComponentName.unflattenFromString(action.substring(APP.length())) : null;
    }

    private static String appLabel(Context c, String action) {
        ComponentName cn = app(action);
        if (cn == null) return "app";
        for (Apps.App a : Apps.load(c)) {
            if (a.component.equals(cn)) return a.label;
        }
        return "app (not installed)";
    }

    // ---- the actions that talk to the firmware

    private static final String INVERSION = "accessibility_display_inversion_enabled";

    /**
     * Flips Android's colour inversion for the whole device. That's a secure
     * setting, so Ink Home needs WRITE_SECURE_SETTINGS, which can only be
     * granted once from a computer over adb. Returns false if not granted;
     * the key then opens the colour inversion screen instead.
     */
    static boolean toggleInversion(Context c) {
        try {
            android.content.ContentResolver r = c.getContentResolver();
            int on = android.provider.Settings.Secure.getInt(r, INVERSION, 0);
            return android.provider.Settings.Secure.putInt(r, INVERSION, on == 1 ? 0 : 1);
        } catch (SecurityException e) {
            return false;
        }
    }

    /**
     * Opens Android's colour inversion screen, where it's one switch. That
     * screen has no public shortcut and Boox keeps some routes private, so
     * each is tried in turn, ending with the Accessibility screen it lives in,
     * which apps may always open.
     */
    static void openInversionSettings(Context c) {
        Intent[] tries = {
            new Intent(Intent.ACTION_MAIN).setClassName("com.android.settings",
                    "com.android.settings.Settings$ColorInversionSettingsActivity"),
            new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                    .putExtra(Intent.EXTRA_COMPONENT_NAME,
                            "com.android.server.accessibility.ColorInversion"),
            new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS),
        };
        for (Intent i : tries) {
            try {
                c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (RuntimeException ignored) {
                // private or missing on this firmware: try the next
            }
        }
    }

    /** TEMPORARY: settings whose names mention dark, night, invert or reverse, in all three tables. */
    static String darkReport(Context c) {
        StringBuilder out = new StringBuilder();
        android.net.Uri[] tables = {
            android.provider.Settings.System.CONTENT_URI,
            android.provider.Settings.Secure.CONTENT_URI,
            android.provider.Settings.Global.CONTENT_URI,
        };
        String[] names = {"system", "secure", "global"};
        for (int t = 0; t < tables.length; t++) {
            out.append(names[t]).append(":\n");
            try (android.database.Cursor cur = c.getContentResolver().query(
                    tables[t], new String[]{"name", "value"}, null, null, null)) {
                if (cur == null) { out.append(" (no access)\n"); continue; }
                int n = 0;
                while (cur.moveToNext()) {
                    String k = cur.getString(0);
                    if (k == null) continue;
                    String l = k.toLowerCase(java.util.Locale.ROOT);
                    if (l.contains("dark") || l.contains("night") || l.contains("invert")
                            || l.contains("reverse") || l.contains("onyx_theme") || l.contains("ui_mode")) {
                        out.append(' ').append(k).append('=').append(cur.getString(1)).append('\n');
                        n++;
                    }
                }
                if (n == 0) out.append(" (none)\n");
            } catch (Throwable e) {
                out.append(" read failed: ").append(e.getClass().getSimpleName()).append('\n');
            }
        }
        return out.toString();
    }

    static void brightnessPanel(Context c) {
        c.sendBroadcast(new Intent("action.show.brightness.dialog"));
    }

    /** The book you last opened from Ink Home. */
    static Books.Book currentBook(Context c) {
        return Books.current(c);
    }
}
