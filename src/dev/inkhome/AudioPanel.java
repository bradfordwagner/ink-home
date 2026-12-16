package dev.inkhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

/**
 * The audio box from the bottom bar: one row per kind of sound, each a strip of
 * boxes, one box per step that sound has. Tap or slide along a row to set the
 * level; tap the icon to mute, and again to bring back the level it had.
 *
 * Ringtone and calls only show on devices that can make calls (the Palma
 * can't). Fully muting notifications or the ringtone can need Do Not Disturb
 * access; if Android refuses, its settings screen for that opens.
 */
final class AudioPanel {

    private static final int INK = HomeActivity.INK;
    private static final int GRAPHITE = HomeActivity.GRAPHITE;

    /** Level a sound had before it was muted from here, to come back to. */
    private static final Map<Integer, Integer> beforeMute = new HashMap<>();

    private final Activity a;
    private final AudioManager audio;
    private final Fonts fonts;
    private final boolean compact;
    private LinearLayout rows;

    private AudioPanel(Activity a) {
        this.a = a;
        audio = a.getSystemService(AudioManager.class);
        fonts = Fonts.get(a);
        compact = Screen.isCompact(a);
    }

    static void show(Activity a) {
        new AudioPanel(a).open();
    }

    private void open() {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(Color.WHITE);
        sheet.setPadding(dp(32, 18), dp(22, 14), dp(32, 18), dp(20, 12));

        View top = new View(a);
        top.setBackgroundColor(INK);
        sheet.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3, 2)));

        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, dp(14, 10), 0, dp(6, 4));
        TextView title = text("Audio", sp(30, 20), fonts.display, INK);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView done = link("done");
        done.setOnClickListener(v -> d.dismiss());
        head.addView(done);
        sheet.addView(head);

        rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        sheet.addView(rows);
        fill();

        View rule = new View(a);
        rule.setBackgroundColor(INK);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        rp.topMargin = dp(12, 8);
        sheet.addView(rule, rp);

        LinearLayout foot = new LinearLayout(a);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(0, dp(10, 8), 0, 0);
        foot.addView(text("tap a step to set · tap the icon to mute", sp(13, 10), fonts.mono, GRAPHITE),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView more = link("sound settings ›");
        more.setOnClickListener(v -> {
            d.dismiss();
            start(new Intent(Settings.ACTION_SOUND_SETTINGS));
        });
        foot.addView(more);
        sheet.addView(foot);

        d.setContentView(sheet);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.WHITE));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.5f);
            w.setWindowAnimations(0); // no slide: e-ink smears animations
        }
        d.show();
    }

    /** Rebuilt after every change, so each row shows the real level. */
    private void fill() {
        rows.removeAllViews();
        boolean phone = a.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
        row(AudioManager.STREAM_MUSIC, Glyph.Kind.MUSIC, "media");
        row(AudioManager.STREAM_NOTIFICATION, Glyph.Kind.BELL, "notifications");
        row(AudioManager.STREAM_ALARM, Glyph.Kind.ALARM, "alarms");
        if (phone) row(AudioManager.STREAM_RING, Glyph.Kind.RINGING, "ringtone");
        row(AudioManager.STREAM_SYSTEM, Glyph.Kind.TAP, "system");
        if (phone) row(AudioManager.STREAM_VOICE_CALL, Glyph.Kind.PHONE, "calls");
        if (audio.isVolumeFixed()) {
            rows.addView(text("This device doesn't let apps change volume.", sp(14, 11), fonts.mono, GRAPHITE));
        }
    }

    private void row(final int stream, Glyph.Kind kind, String name) {
        final int max = audio.getStreamMaxVolume(stream);
        final int min = audio.getStreamMinVolume(stream);
        final int now = audio.getStreamVolume(stream);
        boolean muted = now <= min;

        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(10, 7), 0, dp(10, 7));

        // icon: tap to mute / unmute
        ImageView icon = new ImageView(a);
        icon.setImageDrawable(new Glyph(muted ? Glyph.Kind.MUTED : kind, 1.6f, INK));
        int is = dp(30, 22);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(is, is);
        ip.rightMargin = dp(12, 8);
        icon.setPadding(dp(2), dp(2), dp(2), dp(2));
        icon.setOnClickListener(v -> {
            if (now > min) {
                beforeMute.put(stream, now);
                set(stream, min);
            } else {
                Integer back = beforeMute.get(stream);
                set(stream, back != null && back > min ? back : Math.max(min + 1, max / 2));
            }
        });
        r.addView(icon, ip);

        TextView label = text(name, sp(15, 11), fonts.mono, INK);
        r.addView(label, new LinearLayout.LayoutParams(dp(130, 86), ViewGroup.LayoutParams.WRAP_CONTENT));

        // one box per step; the boxes up to the level are filled
        final LinearLayout steps = new LinearLayout(a);
        steps.setOrientation(LinearLayout.HORIZONTAL);
        final int levels = Math.max(1, max - min);
        int gap = levels > 15 ? dp(1) : dp(2);
        for (int i = 1; i <= levels; i++) {
            View box = new View(a);
            box.setBackground(boxFill(min + i <= now));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(22, 16), 1f);
            if (i < levels) bp.rightMargin = gap;
            steps.addView(box, bp);
        }
        // taller touch area than the boxes, so a finger can stay on the row
        steps.setPadding(0, dp(10, 8), 0, dp(10, 8));
        r.addView(steps, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView value = text(muted ? "off" : String.valueOf(now), sp(14, 11), fonts.mono, INK);

        // Tap or slide: the level follows the finger. While sliding only this
        // row's boxes change, and only when the level does, so e-ink keeps up.
        steps.setOnTouchListener(new View.OnTouchListener() {
            int shown = now;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                int action = e.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (action == android.view.MotionEvent.ACTION_DOWN
                        || action == android.view.MotionEvent.ACTION_MOVE
                        || action == android.view.MotionEvent.ACTION_UP) {
                    float x = e.getX() - v.getPaddingLeft();
                    float width = Math.max(1, v.getWidth() - v.getPaddingLeft() - v.getPaddingRight());
                    // left of the first box is off; each box is one step
                    int step = (int) Math.ceil(Math.max(0f, Math.min(1f, x / width)) * levels);
                    int level = min + step;
                    if (level != shown) {
                        shown = level;
                        try {
                            audio.setStreamVolume(stream, level, 0);
                        } catch (SecurityException ex) {
                            Toast.makeText(a, "Allow Ink Home Do Not Disturb access to mute this",
                                    Toast.LENGTH_LONG).show();
                            start(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                            return true;
                        }
                        int actual = audio.getStreamVolume(stream);
                        for (int i = 0; i < steps.getChildCount(); i++) {
                            steps.getChildAt(i).setBackground(boxFill(min + i + 1 <= actual));
                        }
                        value.setText(actual <= min ? "off" : String.valueOf(actual));
                    }
                    if (action == android.view.MotionEvent.ACTION_UP) fill(); // icon and mute state
                    return true;
                }
                return action == android.view.MotionEvent.ACTION_CANCEL;
            }
        });
        value.setGravity(Gravity.END);
        r.addView(value, new LinearLayout.LayoutParams(dp(40, 28), ViewGroup.LayoutParams.WRAP_CONTENT));

        rows.addView(r);
    }

    private GradientDrawable boxFill(boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? INK : Color.WHITE);
        g.setStroke(dp(1), INK);
        return g;
    }

    private void set(int stream, int level) {
        try {
            audio.setStreamVolume(stream, level, 0);
        } catch (SecurityException e) {
            // muting notifications or the ringtone is a Do Not Disturb change
            Toast.makeText(a, "Allow Ink Home Do Not Disturb access to mute this",
                    Toast.LENGTH_LONG).show();
            start(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        }
        fill();
    }

    private void start(Intent i) {
        try {
            a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) {
            // no such settings screen on this device
        }
    }

    private TextView link(String s) {
        TextView t = text(s, sp(15, 12), fonts.mono, INK);
        t.setPaintFlags(t.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        t.setPadding(dp(12), dp(8), 0, dp(8));
        return t;
    }

    private TextView text(String s, float sp, android.graphics.Typeface face, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(sp);
        t.setTypeface(face);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    private int dp(float full, float small) {
        return dp(compact ? small : full);
    }

    private float sp(float full, float small) {
        return compact ? small : full;
    }

    private int dp(float v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }
}
