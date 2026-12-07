package dev.inkhome;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

/**
 * Starts with Ink Home's process. Its one job: when the screen goes off and
 * "home when locked" is on, bring the home screen to the front, so waking the
 * device lands on Ink Home rather than whatever was open.
 *
 * Screen-off is only delivered to receivers registered while running, not to
 * ones in the manifest, which is why it lives here. As the default home app,
 * Ink Home is allowed to open itself from the background. If Boox freezes or
 * kills the process the receiver goes with it, until Ink Home next starts.
 */
public class InkHomeApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        BroadcastReceiver screenOff = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                if (!Intent.ACTION_SCREEN_OFF.equals(i.getAction())) return;
                if (!new Prefs(c).homeOnLock()) return;
                try {
                    // by name, so Android never asks "which home app?"
                    c.startActivity(new Intent(c, HomeActivity.class)
                            .setAction(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_HOME)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
                } catch (RuntimeException ignored) {
                    // not allowed from the background on this device: nothing to do
                }
            }
        };
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }
}
