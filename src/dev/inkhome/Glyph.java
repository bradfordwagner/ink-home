package dev.inkhome;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Line icons drawn on a 24-unit grid. Drawn in code rather than shipped as
 * images so they stay sharp at any size.
 */
final class Glyph extends Drawable {

    enum Kind {
        NOTEBOOK, BOOKS, PEN, FOLDER, SLIDERS, GRID, BATTERY, WIFI, CHEVRON,
        PROMPT, BRACES, CODE, HASH, LAMBDA, BOLT, BOOK, COFFEE, LEAF, MOON, STAR, SUN,
        SPEAKER, MUTED, MUSIC, BELL, RINGING, ALARM, TAP, PHONE
    }

    /** The ones offered as a personal mark, in the order the picker shows them. */
    static final Kind[] MARKS = {
        Kind.PROMPT, Kind.BRACES, Kind.CODE, Kind.HASH, Kind.LAMBDA, Kind.BOLT,
        Kind.PEN, Kind.BOOK, Kind.COFFEE, Kind.LEAF, Kind.MOON, Kind.STAR
    };

    private final Kind kind;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private float level = 1f;

    /** weight is the stroke width in grid units */
    Glyph(Kind kind, float weight, int color) {
        this.kind = kind;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(weight);
        line.setColor(color);
        solid.setStyle(Paint.Style.FILL);
        solid.setColor(color);
        paper.setStyle(Paint.Style.FILL);
        paper.setColor(Color.WHITE);
    }

    /** Battery charge, 0 to 1. */
    void setLevel(float level) {
        this.level = Math.max(0f, Math.min(1f, level));
        invalidateSelf();
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height()) / 24f;
        c.save();
        c.translate(b.left + (b.width() - 24 * s) / 2f, b.top + (b.height() - 24 * s) / 2f);
        c.scale(s, s);
        path.rewind();
        switch (kind) {
            case NOTEBOOK: notebook(c); break;
            case BOOKS:    books(c);    break;
            case PEN:      pen(c);      break;
            case FOLDER:   folder(c);   break;
            case SLIDERS:  sliders(c);  break;
            case GRID:     grid(c);     break;
            case BATTERY:  battery(c);  break;
            case WIFI:     wifi(c);     break;
            case CHEVRON:  chevron(c);  break;
            case PROMPT:   prompt(c);   break;
            case BRACES:   braces(c);   break;
            case CODE:     code(c);     break;
            case HASH:     hash(c);     break;
            case LAMBDA:   lambda(c);   break;
            case BOLT:     bolt(c);     break;
            case BOOK:     book(c);     break;
            case COFFEE:   coffee(c);   break;
            case LEAF:     leaf(c);     break;
            case MOON:     moon(c);     break;
            case STAR:     star(c);     break;
            case SUN:      sun(c);      break;
            case SPEAKER:  speaker(c, false); break;
            case MUTED:    speaker(c, true);  break;
            case MUSIC:    music(c);    break;
            case BELL:     bell(c, false); break;
            case RINGING:  bell(c, true);  break;
            case ALARM:    alarm(c);    break;
            case TAP:      tap(c);      break;
            case PHONE:    phone(c);    break;
        }
        c.restore();
    }

    private void notebook(Canvas c) {
        path.addRoundRect(5.5f, 3, 19.5f, 21, 2, 2, Path.Direction.CW);
        path.moveTo(9.5f, 3);  path.lineTo(9.5f, 21);
        // rings
        path.moveTo(3.5f, 7.5f);  path.lineTo(7, 7.5f);
        path.moveTo(3.5f, 12);    path.lineTo(7, 12);
        path.moveTo(3.5f, 16.5f); path.lineTo(7, 16.5f);
        // title
        path.moveTo(12.5f, 8);     path.lineTo(16.5f, 8);
        path.moveTo(12.5f, 11.5f); path.lineTo(15, 11.5f);
        c.drawPath(path, line);
    }

    private void books(Canvas c) {
        path.addRoundRect(3.5f, 4, 8, 20, 0.8f, 0.8f, Path.Direction.CW);
        path.addRoundRect(8, 6.5f, 12.5f, 20, 0.8f, 0.8f, Path.Direction.CW);
        path.moveTo(3.5f, 8);  path.lineTo(8, 8);
        path.moveTo(8, 16.5f); path.lineTo(12.5f, 16.5f);
        // the one leaning over
        path.moveTo(14.3f, 7.4f);
        path.lineTo(18, 6.4f);
        path.lineTo(21, 19);
        path.lineTo(17.3f, 20);
        path.close();
        c.drawPath(path, line);
    }

    private void pen(Canvas c) {
        path.moveTo(4, 20);
        path.lineTo(5.3f, 15.2f);
        path.lineTo(15.8f, 4.7f);
        path.lineTo(19.3f, 8.2f);
        path.lineTo(8.8f, 18.7f);
        path.close();
        path.moveTo(13.4f, 7.1f); path.lineTo(16.9f, 10.6f);
        path.moveTo(13.5f, 20);   path.lineTo(20, 20);
        c.drawPath(path, line);
    }

    private void folder(Canvas c) {
        path.moveTo(3, 7);
        path.lineTo(3, 18);
        path.quadTo(3, 19.5f, 4.5f, 19.5f);
        path.lineTo(19.5f, 19.5f);
        path.quadTo(21, 19.5f, 21, 18);
        path.lineTo(21, 9.5f);
        path.quadTo(21, 8, 19.5f, 8);
        path.lineTo(12, 8);
        path.lineTo(10, 5.5f);
        path.lineTo(4.5f, 5.5f);
        path.quadTo(3, 5.5f, 3, 7);
        path.close();
        c.drawPath(path, line);
    }

    private void sliders(Canvas c) {
        float[][] rows = {{7, 9}, {12, 15.5f}, {17, 8}};   // y, knob x
        for (float[] r : rows) {
            c.drawLine(4, r[0], 20, r[0], line);
            c.drawCircle(r[1], r[0], 2.2f, paper);
            c.drawCircle(r[1], r[0], 2.2f, line);
        }
    }

    private void grid(Canvas c) {
        path.addRoundRect(4, 4, 10.5f, 10.5f, 1.5f, 1.5f, Path.Direction.CW);
        path.addRoundRect(13.5f, 4, 20, 10.5f, 1.5f, 1.5f, Path.Direction.CW);
        path.addRoundRect(4, 13.5f, 10.5f, 20, 1.5f, 1.5f, Path.Direction.CW);
        path.addRoundRect(13.5f, 13.5f, 20, 20, 1.5f, 1.5f, Path.Direction.CW);
        c.drawPath(path, line);
    }

    private void battery(Canvas c) {
        c.drawRoundRect(1.5f, 6.5f, 20, 17.5f, 2.2f, 2.2f, line);
        c.drawLine(22.6f, 10.4f, 22.6f, 13.6f, line);
        float left = 4f, right = 17.5f;
        c.drawRoundRect(left, 9, left + (right - left) * level, 15, 0.6f, 0.6f, solid);
    }

    private void wifi(Canvas c) {
        float cx = 12, cy = 18.4f;
        c.drawCircle(cx, cy, 1.4f, solid);
        for (float r : new float[]{5.5f, 10.4f}) {
            box.set(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(box, 225, 90, false, line);
        }
    }

    private void chevron(Canvas c) {
        path.moveTo(9, 3.5f);
        path.lineTo(15.5f, 12);
        path.lineTo(9, 20.5f);
        c.drawPath(path, line);
    }

    private void prompt(Canvas c) {
        path.moveTo(3.5f, 6.5f);
        path.lineTo(10, 12);
        path.lineTo(3.5f, 17.5f);
        path.moveTo(12.5f, 18.5f); path.lineTo(20.5f, 18.5f);
        c.drawPath(path, line);
    }

    private void braces(Canvas c) {
        path.moveTo(9.5f, 3.5f);
        path.quadTo(6.5f, 3.5f, 6.5f, 6.5f);
        path.lineTo(6.5f, 9.5f);
        path.quadTo(6.5f, 12, 3.5f, 12);
        path.quadTo(6.5f, 12, 6.5f, 14.5f);
        path.lineTo(6.5f, 17.5f);
        path.quadTo(6.5f, 20.5f, 9.5f, 20.5f);

        path.moveTo(14.5f, 3.5f);
        path.quadTo(17.5f, 3.5f, 17.5f, 6.5f);
        path.lineTo(17.5f, 9.5f);
        path.quadTo(17.5f, 12, 20.5f, 12);
        path.quadTo(17.5f, 12, 17.5f, 14.5f);
        path.lineTo(17.5f, 17.5f);
        path.quadTo(17.5f, 20.5f, 14.5f, 20.5f);
        c.drawPath(path, line);
    }

    private void code(Canvas c) {
        path.moveTo(8, 7);   path.lineTo(3, 12);  path.lineTo(8, 17);
        path.moveTo(16, 7);  path.lineTo(21, 12); path.lineTo(16, 17);
        path.moveTo(13.7f, 4.5f); path.lineTo(10.3f, 19.5f);
        c.drawPath(path, line);
    }

    private void hash(Canvas c) {
        path.moveTo(9.8f, 3.5f);  path.lineTo(7.4f, 20.5f);
        path.moveTo(16.6f, 3.5f); path.lineTo(14.2f, 20.5f);
        path.moveTo(4.5f, 9);     path.lineTo(20.5f, 9);
        path.moveTo(3.5f, 15);    path.lineTo(19.5f, 15);
        c.drawPath(path, line);
    }

    private void lambda(Canvas c) {
        path.moveTo(6, 4);
        path.lineTo(9, 4);
        path.lineTo(18, 20);
        path.moveTo(12.1f, 9.6f); path.lineTo(6, 20);
        c.drawPath(path, line);
    }

    private void bolt(Canvas c) {
        path.moveTo(13.5f, 3);
        path.lineTo(5.5f, 13.5f);
        path.lineTo(11.5f, 13.5f);
        path.lineTo(10.5f, 21);
        path.lineTo(18.5f, 10.5f);
        path.lineTo(12.5f, 10.5f);
        path.close();
        c.drawPath(path, line);
    }

    /** An open book, as opposed to the shelf in BOOKS. */
    private void book(Canvas c) {
        path.moveTo(12, 6.5f);
        path.quadTo(8, 4, 3.5f, 5);
        path.lineTo(3.5f, 18);
        path.quadTo(8, 17, 12, 19.5f);
        path.quadTo(16, 17, 20.5f, 18);
        path.lineTo(20.5f, 5);
        path.quadTo(16, 4, 12, 6.5f);
        path.close();
        path.moveTo(12, 6.5f); path.lineTo(12, 19.5f);
        c.drawPath(path, line);
    }

    private void coffee(Canvas c) {
        path.moveTo(4.5f, 9.5f);
        path.lineTo(4.5f, 15);
        path.quadTo(4.5f, 20, 9.5f, 20);
        path.lineTo(11, 20);
        path.quadTo(16, 20, 16, 15);
        path.lineTo(16, 9.5f);
        path.close();
        // handle
        path.moveTo(16, 11);
        path.lineTo(17.5f, 11);
        path.quadTo(20.5f, 11, 20.5f, 13.5f);
        path.quadTo(20.5f, 16, 17.5f, 16);
        path.lineTo(15.9f, 16);
        // steam
        path.moveTo(8, 3.5f);     path.lineTo(8, 6.2f);
        path.moveTo(12.5f, 3.5f); path.lineTo(12.5f, 6.2f);
        c.drawPath(path, line);
    }

    private void leaf(Canvas c) {
        path.moveTo(6, 18);
        path.quadTo(4.5f, 6.5f, 19.5f, 4.5f);
        path.quadTo(19.5f, 19.5f, 6, 18);
        path.close();
        path.moveTo(3.8f, 20.2f); path.lineTo(13, 11);
        c.drawPath(path, line);
    }

    // ---- sound

    /** Speaker cone with two sound waves, or with a cross when muted. */
    private void speaker(Canvas c, boolean muted) {
        path.moveTo(3.5f, 9);
        path.lineTo(7.5f, 9);
        path.lineTo(12.5f, 4.5f);
        path.lineTo(12.5f, 19.5f);
        path.lineTo(7.5f, 15);
        path.lineTo(3.5f, 15);
        path.close();
        if (muted) {
            path.moveTo(16, 9.5f);  path.lineTo(21, 14.5f);
            path.moveTo(21, 9.5f);  path.lineTo(16, 14.5f);
        } else {
            path.moveTo(15.5f, 9);
            path.quadTo(17.5f, 12, 15.5f, 15);
            path.moveTo(18, 6.5f);
            path.quadTo(22, 12, 18, 17.5f);
        }
        c.drawPath(path, line);
    }

    /** Two joined quavers. */
    private void music(Canvas c) {
        path.addCircle(7.5f, 17.5f, 2.6f, Path.Direction.CW);
        path.addCircle(17, 15.5f, 2.6f, Path.Direction.CW);
        path.moveTo(10.1f, 17.5f);
        path.lineTo(10.1f, 5.5f);
        path.lineTo(19.6f, 3.5f);
        path.lineTo(19.6f, 15.5f);
        path.moveTo(10.1f, 9);
        path.lineTo(19.6f, 7);
        c.drawPath(path, line);
    }

    /** Bell; ringing adds a short stroke either side. */
    private void bell(Canvas c, boolean ringing) {
        path.moveTo(7, 16);
        path.lineTo(7, 11);
        path.cubicTo(7, 7.6f, 9.4f, 5.2f, 12, 5.2f);
        path.cubicTo(14.6f, 5.2f, 17, 7.6f, 17, 11);
        path.lineTo(17, 16);
        path.moveTo(5, 16.5f);  path.lineTo(19, 16.5f);
        path.moveTo(10.3f, 19);
        path.quadTo(12, 21.2f, 13.7f, 19);
        path.moveTo(12, 3.4f);  path.lineTo(12, 5.2f);
        if (ringing) {
            path.moveTo(3.5f, 8);   path.quadTo(2.6f, 11, 3.5f, 14);
            path.moveTo(20.5f, 8);  path.quadTo(21.4f, 11, 20.5f, 14);
        }
        c.drawPath(path, line);
    }

    /** Alarm clock: face, hands, two bells on top. */
    private void alarm(Canvas c) {
        path.addCircle(12, 13, 7, Path.Direction.CW);
        path.moveTo(12, 9.3f);
        path.lineTo(12, 13);
        path.lineTo(14.6f, 14.6f);
        path.moveTo(3.8f, 6.4f);   path.lineTo(6.8f, 3.6f);
        path.moveTo(20.2f, 6.4f);  path.lineTo(17.2f, 3.6f);
        c.drawPath(path, line);
    }

    /** A tap: dot with a ring round it, for system sounds. */
    private void tap(Canvas c) {
        path.addCircle(12, 12, 2.6f, Path.Direction.CW);
        path.addCircle(12, 12, 7.5f, Path.Direction.CW);
        c.drawPath(path, line);
    }

    /** Telephone handset. */
    private void phone(Canvas c) {
        path.moveTo(6.2f, 4);
        path.lineTo(9, 4);
        path.lineTo(10.6f, 8);
        path.lineTo(8.6f, 9.6f);
        path.cubicTo(9.6f, 12, 12, 14.4f, 14.4f, 15.4f);
        path.lineTo(16, 13.4f);
        path.lineTo(20, 15);
        path.lineTo(20, 17.8f);
        path.cubicTo(20, 19, 19, 20, 17.8f, 20);
        path.cubicTo(10, 19.5f, 4.5f, 14, 4, 6.2f);
        path.cubicTo(4, 5, 5, 4, 6.2f, 4);
        path.close();
        c.drawPath(path, line);
    }

    /** Small circle and eight short rays: the front light indicator. */
    private void sun(Canvas c) {
        path.addCircle(12, 12, 4, Path.Direction.CW);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            float cx = (float) Math.cos(a), sy = (float) Math.sin(a);
            path.moveTo(12 + 7 * cx, 12 + 7 * sy);
            path.lineTo(12 + 9.5f * cx, 12 + 9.5f * sy);
        }
        c.drawPath(path, line);
    }

    private void moon(Canvas c) {
        path.moveTo(15.5f, 3.6f);
        path.cubicTo(9, 3.2f, 4, 8, 4, 13);
        path.cubicTo(4, 17.5f, 8, 20.6f, 12.2f, 20.6f);
        path.cubicTo(16.2f, 20.6f, 19.6f, 18, 20.4f, 14.2f);
        path.cubicTo(18.4f, 15.8f, 16.2f, 16.2f, 14.2f, 15.4f);
        path.cubicTo(9.8f, 13.6f, 9.6f, 7.4f, 15.5f, 3.6f);
        path.close();
        c.drawPath(path, line);
    }

    private void star(Canvas c) {
        float cx = 12, cy = 12.6f;
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(-90 + i * 36);
            float r = i % 2 == 0 ? 9.2f : 3.9f;
            float x = cx + r * (float) Math.cos(a), y = cy + r * (float) Math.sin(a);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        c.drawPath(path, line);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter filter) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
