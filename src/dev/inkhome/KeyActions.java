package dev.inkhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import java.util.List;

/**
 * What the volume keys do on the home screen. Each key has a press and a hold,
 * four slots in all, set in personalize.
 *
 * Stored as short codes; "app:" plus a component name opens that app.
 */
final class KeyActions {

    static final String UP_PRESS = "upPress", UP_HOLD = "upHold",
            DOWN_PRESS = "downPress", DOWN_HOLD = "downHold";
    static final String[] SLOTS = {UP_PRESS, UP_HOLD, DOWN_PRESS, DOWN_HOLD};

    static final String NONE = "none", VOLUME = "volume", BIGGER = "bigger", SMALLER = "smaller",
            LIGHT = "light", BRIGHTNESS = "brightness", REFRESH = "refresh", BOOK = "book",
            FIND = "find", SCROLL_DOWN = "scrollDown", SCROLL_UP = "scrollUp", APP = "app:";

    /** Picker order; "open an app" is added after these. */
    static final String[] CHOICES = {
        LIGHT, BRIGHTNESS, BIGGER, SMALLER, REFRESH, BOOK, FIND, SCROLL_DOWN, SCROLL_UP, VOLUME, NONE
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
            case UP_HOLD: return "up · hold";
            case DOWN_PRESS: return "down · press";
            default: return "down · hold";
        }
    }

    /** Short name for an action, as shown in personalize. */
    static String name(Context c, String action) {
        if (action.startsWith(APP)) return "open " + appLabel(c, action);
        switch (action) {
            case LIGHT: return "front light on/off";
            case BRIGHTNESS: return "brightness panel";
            case BIGGER: return "bigger";
            case SMALLER: return "smaller";
            case REFRESH: return "clean refresh";
            case BOOK: return "open current book";
            case FIND: return "find";
            case SCROLL_DOWN: return "scroll down";
            case SCROLL_UP: return "scroll up";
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

    /**
     * Boox firmware takes key events sent as a broadcast; 136 is its
     * "toggle front light" key. Undocumented, and a firmware update could
     * change it, so "brightness panel" is there as a fallback.
     */
    static void toggleLight(Context c) {
        c.sendBroadcast(new Intent("onyx.android.intent.send.key.event").putExtra("key_code", 136));
    }

    static void brightnessPanel(Context c) {
        c.sendBroadcast(new Intent("action.show.brightness.dialog"));
    }

    static Books.Book currentBook(Context c) {
        List<Books.Book> books = Books.load(c);
        return books.isEmpty() ? null : books.get(0);
    }
}
