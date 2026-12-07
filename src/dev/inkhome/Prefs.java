package dev.inkhome;

import android.content.Context;
import android.content.SharedPreferences;

import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** What the owner chose on the personalize screen. */
final class Prefs {

    private final SharedPreferences store;

    Prefs(Context context) {
        store = context.getSharedPreferences("inkhome", Context.MODE_PRIVATE);
    }

    String name() {
        return store.getString("name", "");
    }

    String title() {
        return store.getString("title", "");
    }

    Glyph.Kind mark() {
        try {
            return Glyph.Kind.valueOf(store.getString("mark", Glyph.Kind.PROMPT.name()));
        } catch (IllegalArgumentException e) {
            // a mark that an older or newer version knew about
            return Glyph.Kind.PROMPT;
        }
    }

    void save(String name, String title, Glyph.Kind mark) {
        store.edit()
                .putString("name", name.trim())
                .putString("title", title.trim())
                .putString("mark", mark.name())
                .apply();
    }

    /**
     * Pinned apps in the order they're shown, as flattened component names.
     * Empty means show everything. 1.2.0 kept an unordered set; that's read
     * once, alphabetised by key, and replaced.
     */
    List<String> favorites() {
        String saved = store.getString("favoriteOrder", null);
        if (saved == null) {
            List<String> old = new ArrayList<>(store.getStringSet("favorites", new HashSet<>()));
            Collections.sort(old);
            return old;
        }
        List<String> out = new ArrayList<>();
        for (String k : saved.split("\n")) if (!k.isEmpty()) out.add(k);
        return out;
    }

    void saveFavorites(List<String> order) {
        store.edit()
                .putString("favoriteOrder", TextUtils.join("\n", order))
                .remove("favorites")
                .apply();
    }

    /** Pins at the end, or unpins. Returns whether it's pinned now. */
    boolean toggleFavorite(String component) {
        List<String> f = favorites();
        boolean pinned = !f.remove(component);
        if (pinned) f.add(component);
        saveFavorites(f);
        return pinned;
    }

    /** Real app icons in the list, or the original letters. */
    boolean appIcons() {
        return store.getBoolean("appIcons", true);
    }

    void saveAppIcons(boolean on) {
        store.edit().putBoolean("appIcons", on).apply();
    }

    /** Screen size multiplier set with the volume keys; 1 is as designed. */
    float zoom() {
        return store.getFloat("zoom", 1f);
    }

    void saveZoom(float z) {
        // commit, not apply: the screen is rebuilt straight after and reads it back
        store.edit().putFloat("zoom", z).commit();
    }

    /** Flash the screen clean when coming back home from another app. */
    boolean cleanRefresh() {
        return store.getBoolean("cleanRefresh", true);
    }

    void saveCleanRefresh(boolean on) {
        store.edit().putBoolean("cleanRefresh", on).apply();
    }

    /** What a volume key slot does; see KeyActions. */
    String keyAction(String slot) {
        return store.getString("key." + slot, KeyActions.defaultFor(slot));
    }

    void saveKeyAction(String slot, String action) {
        store.edit().putString("key." + slot, action).apply();
    }

    /** Go back to the home screen whenever the screen turns off. */
    boolean homeOnLock() {
        return store.getBoolean("homeOnLock", true);
    }

    void saveHomeOnLock(boolean on) {
        store.edit().putBoolean("homeOnLock", on).apply();
    }

    /** Reading rows set by dragging the line between sections; -1 shares automatically. */
    int bookRowsSplit() {
        return store.getInt("bookRowsSplit", -1);
    }

    void saveBookRowsSplit(int rows) {
        store.edit().putInt("bookRowsSplit", rows).apply();
    }
}
