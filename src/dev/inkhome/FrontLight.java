package dev.inkhome;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import java.lang.reflect.Method;

/**
 * Switches the Boox front light on and off.
 *
 * Boox firmware has a class, android.onyx.hardware.DeviceController, with
 * static methods that drive the light. Boox's own SDK calls them by
 * reflection; so do we, so there's no SDK to bundle:
 *
 *   hasCTMBrightness(Context) / hasFLBrightness(Context): which kind of light
 *   isLightOn(int type), openFrontLight(int type), closeFrontLight(int type)
 *
 * Types, from the SDK: 1 plain front light, 2 warm, 3 cold, 7 brightness on
 * devices that set brightness and colour temperature separately.
 *
 * The firmware keeps the light state in system settings, so this needs
 * Android's "modify system settings" permission, which the user grants once.
 */
final class FrontLight {

    private static final String CONTROLLER = "android.onyx.hardware.DeviceController";
    private static final int FL = 1, WARM = 2, COLD = 3, CTM_BRIGHTNESS = 7;

    enum Result { TOGGLED, NEEDS_PERMISSION, UNSUPPORTED }

    private FrontLight() { }

    /** Boox's own record of whether the light is on, and how bright. */
    private static final String STATE = "ctm_brightness_state_key", LEVEL = "screen_ctm_brightness";
    /** What the last settings write did, for the report. */
    static String lastWrite = "not tried";
    /** What the controller calls answered, for the report. */
    static String lastController = "not tried";

    static Result toggle(Context c) {
        if (!Settings.System.canWrite(c)) return Result.NEEDS_PERMISSION;
        // Palma 3 (Android 16): the controller's methods are hidden from apps,
        // but the light's on/off state is a system setting. Flip that.
        try {
            int on = Settings.System.getInt(c.getContentResolver(), STATE, -1);
            if (on >= 0) {
                boolean ok = Settings.System.putInt(c.getContentResolver(), STATE, on == 0 ? 1 : 0);
                lastWrite = "state " + on + " -> " + (on == 0 ? 1 : 0) + ", put returned " + ok;
                if (ok) return Result.TOGGLED;
            } else {
                lastWrite = "no " + STATE;
            }
        } catch (Throwable e) {
            lastWrite = "write refused: " + e;
        }
        try {
            unhide();
            Class<?> dc = Class.forName(CONTROLLER);
            int[] types;
            if (call(dc, "hasCTMBrightness", c)) {
                types = new int[]{CTM_BRIGHTNESS};
            } else if (call(dc, "hasFLBrightness", c)) {
                types = new int[]{FL};
            } else {
                types = new int[]{WARM, COLD}; // older warm/cold panels: both together
            }
            boolean anyOn = false;
            for (int t : types) anyOn |= callInt(dc, "isLightOn", t);
            String flip = anyOn ? "closeFrontLight" : "openFrontLight";
            boolean ok = false;
            StringBuilder said = new StringBuilder();
            for (int t : types) {
                // one call per type: the answer goes in the report and decides ok
                String r = raw(dc, flip, new Class<?>[]{int.class}, t);
                said.append(flip).append('(').append(t).append(") ").append(r).append("; ");
                ok |= "true".equals(r);
            }
            lastController = "types " + java.util.Arrays.toString(types) + ", on " + anyOn + ": " + said;
            return ok ? Result.TOGGLED : Result.UNSUPPORTED;
        } catch (Throwable e) {
            return Result.UNSUPPORTED;
        }
    }

    private static String unhidden;

    /**
     * Android 9+ hides internal system functions from apps, the Boox light
     * controller's included. HiddenApiBypass (bundled, see tools/fetch-libs.sh)
     * lifts that for this app. Called by name so the code still builds and
     * runs without it; then the light just falls back to the panel.
     */
    static String unhide() {
        if (unhidden != null) return unhidden;
        try {
            Class<?> bypass = Class.forName("org.lsposed.hiddenapibypass.HiddenApiBypass");
            Object r = bypass.getMethod("addHiddenApiExemptions", String[].class)
                    .invoke(null, (Object) new String[]{"L"});
            unhidden = "bypass " + r;
        } catch (ClassNotFoundException e) {
            unhidden = "bypass not bundled";
        } catch (Throwable e) {
            unhidden = "bypass failed: " + (e.getCause() != null ? e.getCause() : e);
        }
        return unhidden;
    }

    /**
     * Whether the light is on, asked of the controller itself (Boox's settings
     * record goes stale when we switch it). Null when it can't be told.
     */
    static Boolean isOn(Context c) {
        try {
            unhide();
            Class<?> dc = Class.forName(CONTROLLER);
            int[] types = call(dc, "hasCTMBrightness", c) ? new int[]{CTM_BRIGHTNESS}
                    : call(dc, "hasFLBrightness", c) ? new int[]{FL} : new int[]{WARM, COLD};
            boolean any = false, answered = false;
            for (int t : types) {
                String r = raw(dc, "isLightOn", new Class<?>[]{int.class}, t);
                if ("true".equals(r) || "false".equals(r)) answered = true;
                any |= "true".equals(r);
            }
            return answered ? any : null;
        } catch (Throwable e) {
            return null;
        }
    }

    /** Android's screen for granting "modify system settings" to Ink Home. */
    static Intent permissionScreen(Context c) {
        return new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:" + c.getPackageName()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** Boox's own brightness panel, the fallback when the light can't be driven. */
    static void showPanel(Context c) {
        c.sendBroadcast(new Intent("action.show.brightness.dialog"));
    }

    /**
     * What the firmware actually offers and answers, for when toggle() fails.
     * Shown on screen so it can be read back; changes nothing except the
     * one toggle attempt at the end.
     */
    static String diagnose(Context c) {
        StringBuilder out = new StringBuilder();
        out.append("model ").append(android.os.Build.MODEL)
                .append(" / ").append(android.os.Build.HARDWARE)
                .append(" / sdk ").append(android.os.Build.VERSION.SDK_INT).append('\n');
        out.append("write settings: ").append(Settings.System.canWrite(c)).append('\n');
        out.append("settings write: ").append(lastWrite).append('\n');
        out.append("controller calls: ").append(lastController).append('\n');
        Class<?> dc;
        try {
            dc = Class.forName(CONTROLLER);
            out.append("controller: found\n");
        } catch (Throwable e) {
            out.append("controller: ").append(e.getClass().getSimpleName()).append('\n');
            return out.toString();
        }
        try {
            out.append("public methods ").append(dc.getMethods().length)
                    .append(", declared ").append(dc.getDeclaredMethods().length).append('\n');
        } catch (Throwable e) {
            out.append("counting failed: ").append(e.getClass().getSimpleName()).append('\n');
        }
        out.append("lift hidden-api: ").append(unhide()).append('\n');
        try {
            out.append("after: public ").append(dc.getMethods().length)
                    .append(", declared ").append(dc.getDeclaredMethods().length).append('\n');
        } catch (Throwable e) {
            out.append("after: ").append(e.getClass().getSimpleName()).append('\n');
        }
        out.append(lightSettings(c));
        out.append("methods:\n");
        try {
            java.util.List<String> sigs = new java.util.ArrayList<>();
            for (Method m : dc.getMethods()) {
                String n = m.getName().toLowerCase(java.util.Locale.ROOT);
                if (!n.contains("light") && !n.contains("bright") && !n.contains("ctm")) continue;
                StringBuilder sig = new StringBuilder(" ").append(m.getName()).append('(');
                Class<?>[] ps = m.getParameterTypes();
                for (int i = 0; i < ps.length; i++) sig.append(i > 0 ? "," : "").append(ps[i].getSimpleName());
                sigs.add(sig.append(')').toString());
            }
            java.util.Collections.sort(sigs);
            for (String sg : sigs) out.append(sg).append('\n');
        } catch (Throwable e) {
            out.append(" listing failed: ").append(e).append('\n');
        }
        out.append("hasCTM ").append(raw(dc, "hasCTMBrightness", new Class<?>[]{Context.class}, c))
                .append(", hasFL ").append(raw(dc, "hasFLBrightness", new Class<?>[]{Context.class}, c)).append('\n');
        for (int t : new int[]{1, 2, 3, 4, 5, 7}) {
            out.append("isLightOn(").append(t).append(") ")
                    .append(raw(dc, "isLightOn", new Class<?>[]{int.class}, t)).append('\n');
        }
        return out.toString();
    }

    /**
     * The usual way to lift Android's hidden-API filter for this app: reach
     * VMRuntime.setHiddenApiExemptions through reflection on reflection.
     * Newer Android versions refuse it; the report says which.
     */
    static String liftHiddenApi() {
        try {
            Method forName = Class.class.getDeclaredMethod("forName", String.class);
            Method getDeclared = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
            Class<?> vmRuntime = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
            Method getRuntime = (Method) getDeclared.invoke(vmRuntime, "getRuntime", null);
            Method exempt = (Method) getDeclared.invoke(vmRuntime, "setHiddenApiExemptions",
                    new Object[]{new Class<?>[]{String[].class}});
            Object runtime = getRuntime.invoke(null);
            exempt.invoke(runtime, new Object[]{new String[]{"L"}});
            return "done";
        } catch (java.lang.reflect.InvocationTargetException e) {
            return "refused: " + e.getCause();
        } catch (Throwable e) {
            return "refused: " + e.getClass().getSimpleName();
        }
    }

    /** System settings whose names mention light, brightness or ctm. */
    private static String lightSettings(Context c) {
        StringBuilder out = new StringBuilder("settings:\n");
        try (android.database.Cursor cur = c.getContentResolver().query(
                Settings.System.CONTENT_URI, new String[]{"name", "value"}, null, null, null)) {
            if (cur == null) return out.append(" (no access)\n").toString();
            int n = 0;
            while (cur.moveToNext()) {
                String name = cur.getString(0);
                if (name == null) continue;
                String l = name.toLowerCase(java.util.Locale.ROOT);
                if (l.contains("light") || l.contains("bright") || l.contains("ctm")) {
                    out.append(' ').append(name).append('=').append(cur.getString(1)).append('\n');
                    n++;
                }
            }
            if (n == 0) out.append(" (none matching)\n");
        } catch (Throwable e) {
            out.append(" read failed: ").append(e.getClass().getSimpleName()).append('\n');
        }
        return out.toString();
    }

    /** Result of a call as text: the value, "null", or the error. */
    private static String raw(Class<?> dc, String name, Class<?>[] types, Object arg) {
        try {
            Object r = dc.getMethod(name, types).invoke(null, arg);
            return String.valueOf(r);
        } catch (java.lang.reflect.InvocationTargetException e) {
            return "threw " + e.getCause();
        } catch (Throwable e) {
            return e.getClass().getSimpleName();
        }
    }

    private static boolean call(Class<?> dc, String name, Context c) {
        try {
            Method m = dc.getMethod(name, Context.class);
            Object r = m.invoke(null, c);
            return r instanceof Boolean && (Boolean) r;
        } catch (Throwable e) {
            return false;
        }
    }

    private static boolean callInt(Class<?> dc, String name, int type) {
        try {
            Method m = dc.getMethod(name, int.class);
            Object r = m.invoke(null, type);
            return r instanceof Boolean && (Boolean) r;
        } catch (Throwable e) {
            return false;
        }
    }
}
