package dev.inkhome;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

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

    /** Pinned apps, as flattened component names. Empty means show everything. */
    Set<String> favorites() {
        // copy: the set SharedPreferences hands back must not be modified
        return new HashSet<>(store.getStringSet("favorites", new HashSet<>()));
    }

    /** Pins the app if it isn't pinned, unpins it if it is. Returns whether it's pinned now. */
    boolean toggleFavorite(String component) {
        Set<String> f = favorites();
        boolean pinned = f.add(component) || !f.remove(component);
        store.edit().putStringSet("favorites", f).apply();
        return pinned;
    }

    /** Real app icons in the list, or the original letters. */
    boolean appIcons() {
        return store.getBoolean("appIcons", true);
    }

    void saveAppIcons(boolean on) {
        store.edit().putBoolean("appIcons", on).apply();
    }
}
