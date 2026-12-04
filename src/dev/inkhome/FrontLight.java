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

    static Result toggle(Context c) {
        if (!Settings.System.canWrite(c)) return Result.NEEDS_PERMISSION;
        try {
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
            for (int t : types) ok |= callInt(dc, flip, t);
            return ok ? Result.TOGGLED : Result.UNSUPPORTED;
        } catch (Throwable e) {
            return Result.UNSUPPORTED;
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
