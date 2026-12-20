package dev.inkhome;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How many app updates the Play Store has waiting.
 *
 * Android gives apps no way to ask the Play Store this. What it can do, with
 * notification access the owner grants once, is read the Play Store's own
 * "updates available" notification, and the count comes from its text. With
 * no such notification (auto-update on, or Play's notifications off) the
 * count is 0 while access is on, and unknown without it.
 */
public class PlayUpdates extends NotificationListenerService {

    private static final String PLAY = "com.android.vending";
    private static final Pattern NUMBER = Pattern.compile("(\\d+)");

    /** Last count seen; -1 when we can't know (no access yet). */
    private static volatile int waiting = -1;

    static int waiting(Context c) {
        return hasAccess(c) ? Math.max(0, waiting) : -1;
    }

    static boolean hasAccess(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(new ComponentName(c, PlayUpdates.class).flattenToString());
    }

    /** Android's screen for granting notification access. */
    static Intent accessScreen() {
        return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
    }

    /** The Play Store's Manage apps screen, where updates are listed. */
    static Intent updatesScreen(Context c) {
        Intent manage = new Intent("com.google.android.finsky.VIEW_MY_DOWNLOADS").setPackage(PLAY);
        if (manage.resolveActivity(c.getPackageManager()) != null) return manage;
        Intent play = c.getPackageManager().getLaunchIntentForPackage(PLAY);
        return play != null ? play : new Intent(Intent.ACTION_VIEW,
                android.net.Uri.parse("https://play.google.com/store/apps"));
    }

    @Override
    public void onListenerConnected() {
        recount();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (PLAY.equals(sbn.getPackageName())) recount();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (PLAY.equals(sbn.getPackageName())) recount();
    }

    private void recount() {
        int found = 0;
        try {
            StatusBarNotification[] all = getActiveNotifications();
            if (all != null) {
                for (StatusBarNotification n : all) {
                    if (!PLAY.equals(n.getPackageName())) continue;
                    found = Math.max(found, countIn(n.getNotification()));
                }
            }
        } catch (RuntimeException ignored) {
            // listener not bound right now; keep the last count
            return;
        }
        waiting = found;
    }

    /** "3 updates available", "Updates for 5 apps", "Update available": the number, or 1. */
    private static int countIn(Notification n) {
        Bundle x = n.extras;
        if (x == null) return 0;
        String text = (String.valueOf(x.getCharSequence(Notification.EXTRA_TITLE)) + " "
                + x.getCharSequence(Notification.EXTRA_TEXT)).toLowerCase(java.util.Locale.ROOT);
        if (!text.contains("update")) return 0;
        if (text.contains("updated") && !text.contains("available")) return 0; // "3 apps updated"
        Matcher m = NUMBER.matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : 1;
    }
}
