package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;

/** Zeichnet Uhrzeit und Datum in der gewählten Schrift, samt Schein, Kontur oder dunklen Segmenten. */
final class Face {
    private static final Map<String, Typeface> FONTS = new HashMap<String, Typeface>();
    private final Look.Style s;
    private final boolean dim;
    private final Paint time = new Paint(Paint.ANTI_ALIAS_FLAG), date = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect box = new Rect();
    private float from, to; // so weit reicht der zuletzt gemessene Text links und rechts von seinem Anfang
    private int ink = Ink.WHITE, soft;

    /** dim: für das gedimmte Display, also grau und ohne Schein. */
    Face(Context c, Look.Style s, boolean dim) {
        this.s = s; this.dim = dim;
        time.setTypeface(font(c, s.time, "sans-serif-light"));
        date.setTypeface(font(c, s.date, "sans-serif"));
        if (s.effect == Look.LINE) { time.setStrokeJoin(Paint.Join.ROUND); time.setLetterSpacing(.03f); }
        ink(dim ? 0xFF9C9C9C : Ink.WHITE);
    }

    private static Typeface font(Context c, String file, String own) {
        if (file == null) return Typeface.create(own, Typeface.NORMAL);
        Typeface t = FONTS.get(file);
        if (t != null) return t;
        try { t = Typeface.createFromAsset(c.getAssets(), "schriften/" + file + ".ttf"); }
        catch (RuntimeException e) { App.log("Schrift " + file + ": " + e); t = Typeface.create(own, Typeface.NORMAL); }
        FONTS.put(file, t);
        return t;
    }

    void ink(int color) { ink = color; soft = dim ? 0xFF7E7E7E : Ink.fade(color, .95f); }

    /** Breite der Uhrzeit. size: Größe, in der die feine Schrift gezeichnet würde. */
    float timeWidth(String t, float size) { time.setTextSize(size * s.big); return measure(time, t); }
    float dateWidth(String d, float size) { date.setTextSize(size * s.small); return measure(date, d); }
    /** Samt allem, was über die Buchstaben hinausragt: Schräge Handschrift käme sonst dem Rand zu nah. */
    private float measure(Paint p, String t) {
        from = Math.min(0, bounds(p, t).left);
        to = Math.max(p.measureText(t), box.right);
        return to - from;
    }
    /** So hoch reicht die Uhrzeit über ihre Grundlinie. Mit allen Ziffern gemessen, sonst stünde sie jede Minute anders. */
    float rise(String t, float size) { time.setTextSize(size * s.big); return Math.max(size * .73f, -bounds(time, "0123456789" + t).top); }
    /** So tief hängen Buchstaben wie g und p im Datum. */
    float fall(String d, float size) { date.setTextSize(size * s.small); return Math.max(0, bounds(date, d).bottom); }
    private Rect bounds(Paint p, String t) { p.getTextBounds(t, 0, t.length(), box); return box; }

    /** Anfang des Textes, wenn er bei x steht. side: 0 rechts von x, .5 mittig, 1 links davon. area: wo er mit seinem Schein landet. */
    private float place(Paint p, String t, float x, float y, float side, float glow, RectF area) {
        float at = x - side * measure(p, t) - from;
        area.set(at + from - glow, y + box.top - glow, at + to + glow, y + box.bottom + glow);
        return at;
    }

    // Neon: helle Röhre, farbiger Schein. Auf hellem Grund leuchtet nichts, da hebt sich Weiß nur mit dunklem Schein ab.
    private int core() { return Ink.mix(ink, Ink.WHITE, Ink.dark(ink) ? 1 : .6f); }
    private int glow() { return Ink.dark(ink) ? ink : Ink.vivid(ink); }
    private int shade(int alpha) { return alpha << 24 | (Ink.dark(ink) ? 0xFFFFFF : 0); } // dunkle Schrift bekommt einen hellen Rand

    void time(Canvas c, String t, float x, float y, float size, float side, RectF area) {
        time.setTextSize(size * s.big);
        x = place(time, t, x, y, side, size * (s.effect == Look.GLOW ? .2f : .04f), area);
        time.setStyle(Paint.Style.FILL);
        time.clearShadowLayer();
        time.setColor(ink);
        if (s.effect == Look.GLOW && !dim) {
            time.setColor(core());
            for (float r : new float[]{.24f, .07f}) { time.setShadowLayer(size * r, 0, 0, glow()); c.drawText(t, x, y, time); }
            return;
        }
        if (s.effect == Look.GHOST && !dim) {
            time.setColor(Ink.fade(ink, .13f));
            c.drawText(t.replaceAll("[0-9]", "8"), x, y, time);
            time.setColor(ink);
        }
        if (s.effect == Look.LINE) {
            if (!dim) { time.setColor(Ink.fade(ink, .12f)); c.drawText(t, x, y, time); time.setColor(ink); }
            time.setStyle(Paint.Style.STROKE);
            time.setStrokeWidth(size * .024f);
        }
        if (!dim) time.setShadowLayer(size * .1f, 0, size * .015f, shade(0x80));
        c.drawText(t, x, y, time);
    }

    /** size: Größe der Uhrzeit, small: die des Datums. */
    void date(Canvas c, String d, float x, float y, float size, float small, float side, RectF area) {
        date.setTextSize(small * s.small);
        x = place(date, d, x, y, side, size * (s.effect == Look.GLOW ? .08f : .03f), area);
        date.setColor(soft);
        if (dim) date.clearShadowLayer();
        else if (s.effect == Look.GLOW) { date.setColor(core()); date.setShadowLayer(size * .08f, 0, 0, glow()); }
        else date.setShadowLayer(size * .07f, 0, size * .01f, shade(0x99));
        c.drawText(d, x, y, date);
    }
}
