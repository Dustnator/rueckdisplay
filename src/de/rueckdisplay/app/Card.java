package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;

/** Kachel mit Bild oder Schriftprobe und ihrem Namen, vorn in der App und hinten in der Auswahl. Maße in Pixeln. */
final class Card extends FrameLayout {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path tick = new Path();
    private final String title;
    private final int radius;
    private final boolean shade; // Verlauf unter dem Namen, damit er auf jedem Bild lesbar ist
    private String note = "";
    private boolean on;

    Card(Context c, View inside, String title, int radius, float text, boolean shade) {
        super(c);
        this.title = title; this.radius = radius; this.shade = shade;
        setBackgroundColor(Ui.TILE);
        Ui.round(this, radius);
        ink.setTypeface(Fonts.bold(c));
        ink.setTextSize(text);
        if (inside != null) addView(inside, new LayoutParams(-1, -1));
        setContentDescription(title);
    }

    /** Zweite, kleine Zeile unter dem Namen. */
    void note(String s) { note = s; say(); invalidate(); }
    private void say() { Ui.say(this, note.isEmpty() ? title : title + ", " + note, on); }

    void select(boolean on) {
        this.on = on;
        say();
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (shade) p.setShader(new LinearGradient(0, h * .4f, 0, h, 0, 0xB8000000, Shader.TileMode.CLAMP));
    }

    @Override protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        float w = getWidth(), h = getHeight(), text = ink.getTextSize(), pad = text * .95f;
        if (shade) { r.set(0, h * .4f, w, h); c.drawRect(r, p); }
        ink.setColor(Ui.TEXT);
        write(c, title, pad, h - pad - (note.isEmpty() ? 0 : text * 1.25f), w - (on ? 3.6f : 2) * pad);
        if (!note.isEmpty()) {
            ink.setColor(Ui.GRAY);
            ink.setTextSize(text * .88f);
            write(c, note, pad, h - pad, w - 2 * pad);
            ink.setTextSize(text);
        }
        if (!on) return;
        float line = text * .2f, dot = text * .72f, x = w - pad * .8f - dot, y = h - pad - text * .35f; // Haken neben dem Namen
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(line);
        ink.setColor(Ui.TEXT);
        r.set(line / 2, line / 2, w - line / 2, h - line / 2);
        c.drawRoundRect(r, radius - line / 2, radius - line / 2, ink);
        ink.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, dot, ink);
        tick.reset();
        tick.moveTo(x - dot * .4f, y + dot * .02f);
        tick.lineTo(x - dot * .1f, y + dot * .32f);
        tick.lineTo(x + dot * .42f, y - dot * .3f);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(line * .8f);
        ink.setColor(Ui.BLACK);
        c.drawPath(tick, ink);
        ink.setStyle(Paint.Style.FILL);
    }
    private void write(Canvas c, String s, float x, float y, float room) { c.drawText(TextUtils.ellipsize(s, ink, room, TextUtils.TruncateAt.END).toString(), x, y, ink); }
}
