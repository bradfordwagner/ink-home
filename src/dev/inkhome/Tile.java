package dev.inkhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * One app in the grid: its icon with the name underneath. Optionally a small
 * square badge at the icon's top right corner, used by the favorites editor
 * for the tick and the pin order.
 */
final class Tile extends FrameLayout {

    final Apps.App app;
    private final TextView name, badge;
    private final LinearLayout body;
    private final int stroke;
    private final boolean wide;

    Tile(Context c, Apps.App app, boolean compact, boolean appIcons, boolean bold) {
        this(c, app, compact, appIcons, bold, false);
    }

    /**
     * wide: an outlined box with the icon on the left and the name beside it,
     * up to two lines, matching the book tiles.
     */
    Tile(Context c, Apps.App app, boolean compact, boolean appIcons, boolean bold, boolean wide) {
        super(c);
        this.app = app;
        this.wide = wide;
        Fonts fonts = Fonts.get(c);
        float density = c.getResources().getDisplayMetrics().density;
        stroke = Math.max(1, Math.round(1.5f * density));
        int iconPx = Math.round((compact ? 36 : 56) * density);

        body = new LinearLayout(c);
        int pad = Math.round(6 * density);
        if (wide) {
            body.setOrientation(LinearLayout.HORIZONTAL);
            body.setGravity(Gravity.CENTER_VERTICAL);
            int wp = Math.round((compact ? 8 : 12) * density);
            body.setPadding(wp, 0, wp, 0);
        } else {
            body.setOrientation(LinearLayout.VERTICAL);
            body.setGravity(Gravity.CENTER_HORIZONTAL);
            body.setPadding(pad, Math.round((compact ? 4 : 8) * density), pad, pad);
        }

        ImageView icon = new ImageView(c);
        Bitmap bw = appIcons ? BwIcon.get(c.getPackageManager(), app, iconPx) : null;
        if (bw != null) {
            BitmapDrawable d = new BitmapDrawable(c.getResources(), bw);
            d.setFilterBitmap(false); // keep the edges hard
            d.setAntiAlias(false);
            icon.setImageDrawable(d);
            icon.setScaleType(ImageView.ScaleType.CENTER);
        } else {
            icon.setImageDrawable(new Monogram(app.initial(), fonts.monoBold, 1.25f * density));
            icon.setScaleType(ImageView.ScaleType.FIT_XY);
        }
        body.addView(icon, new LinearLayout.LayoutParams(iconPx, iconPx));

        name = new TextView(c);
        name.setText(app.label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, wide ? (compact ? 14 : 18) : (compact ? 12 : 16));
        name.setTypeface(bold ? fonts.monoBold : fonts.mono);
        name.setTextColor(Color.BLACK);
        name.setIncludeFontPadding(false);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np;
        if (wide) {
            name.setMaxLines(2);
            name.setLineSpacing(2 * density, 1f);
            name.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            np = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            np.leftMargin = Math.round((compact ? 10 : 14) * density);
        } else {
            name.setSingleLine(true);
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            np = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            np.topMargin = Math.round((compact ? 6 : 9) * density);
        }
        body.addView(name, np);
        if (wide) setPicked(false);
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        badge = new TextView(c);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, compact ? 10 : 13);
        badge.setTypeface(fonts.monoBold);
        badge.setGravity(Gravity.CENTER);
        badge.setIncludeFontPadding(false);
        int bs = Math.round((compact ? 18 : 24) * density);
        LayoutParams bp = new LayoutParams(bs, bs, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        // sits over the icon's top right corner
        bp.leftMargin = iconPx / 2;
        bp.topMargin = Math.round((compact ? 4 : 6) * density);
        badge.setVisibility(GONE);
        addView(badge, bp);
    }

    /** Empty box, or a black box with the given number (the pin order). */
    void showBadge(boolean on, int number) {
        badge.setVisibility(VISIBLE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? Color.BLACK : Color.WHITE);
        g.setStroke(stroke, Color.BLACK);
        badge.setBackground(g);
        badge.setTextColor(on ? Color.WHITE : Color.BLACK);
        badge.setText(on ? String.valueOf(number) : "");
    }

    void hideBadge() {
        badge.setVisibility(GONE);
    }

    /** Framed in black, for the first tap of a swap. */
    void setPicked(boolean picked) {
        if (picked || wide) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.WHITE);
            g.setStroke(picked ? stroke * 2 : stroke, Color.BLACK);
            body.setBackground(g);
        } else {
            body.setBackground(null);
        }
    }
}
