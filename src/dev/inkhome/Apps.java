package dev.inkhome;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The installed apps that have a launcher entry, minus us and the stock home. */
final class Apps {

    static final class App {
        final String label;
        final ComponentName component;
        final ResolveInfo info;

        App(String label, ComponentName component, ResolveInfo info) {
            this.label = label;
            this.component = component;
            this.info = info;
        }

        /** What favorites are stored as. */
        String key() {
            return component.flattenToString();
        }

        String initial() {
            return label.isEmpty() ? "?" : label.substring(0, 1).toUpperCase();
        }
    }

    private Apps() { }

    /** Alphabetical. */
    static List<App> load(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> apps = new ArrayList<>();
        for (ResolveInfo ri : pm.queryIntentActivities(query, 0)) {
            String pkg = ri.activityInfo.packageName;
            // skip ourselves and the stock launcher, which has its own tile
            if (pkg.equals(c.getPackageName()) || pkg.equals(HomeRouter.STOCK_MAIN.getPackageName())) continue;
            apps.add(new App(String.valueOf(ri.loadLabel(pm)).trim(),
                    new ComponentName(pkg, ri.activityInfo.name), ri));
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        return apps;
    }

    /**
     * The pinned apps in the order the owner chose. Pins for apps that have
     * since been uninstalled are skipped.
     */
    static List<App> favorites(List<App> all, List<String> order) {
        Map<String, App> byKey = new HashMap<>();
        for (App a : all) byKey.put(a.key(), a);
        List<App> out = new ArrayList<>();
        for (String k : order) {
            App a = byKey.get(k);
            if (a != null) out.add(a);
        }
        return out;
    }
}
