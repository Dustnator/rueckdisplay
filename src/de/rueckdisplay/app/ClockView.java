package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.View;
import java.util.Date;
import java.util.Locale;

/** Uhrzeit und Datum über der Animation oder, gedimmt, grau auf Schwarz. Wandert jede Minute ein Stück, damit sich nichts einbrennt. */
final class ClockView extends View {
    private final Paint time = paint("sans-serif-light", 0xFFFFFFFF), date = paint("sans-serif", 0xF2FFFFFF);
    private final boolean top, cut, dim, text;
    private final int rot;
    private final Runnable tick = new Runnable() { public void run() {
        invalidate();
        postDelayed(this, 60040 - System.currentTimeMillis() % 60000);
    }};

    /** dim: für das gedimmte Display. text: false zeigt dort nur Schwarz, das Display wirkt dann aus. */
    ClockView(Context c, boolean top, int rot, boolean cut, boolean dim, boolean text) {
        super(c);
        this.top = top; this.rot = rot; this.cut = cut; this.dim = dim; this.text = text;
        if (!dim) return;
        setBackgroundColor(0xFF000000);
        time.setColor(0xFF9C9C9C);
        date.setColor(0xFF7E7E7E);
    }

    /** Sofort neu zeichnen: Während das Handy schläft, bleibt der Minutentakt stehen. */
    void refresh() { removeCallbacks(tick); tick.run(); }

    private static Paint paint(String font, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create(font, Typeface.NORMAL));
        p.setColor(color);
        return p;
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(tick); tick.run(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(tick); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w == 0 || h == 0 || !text) return;
        boolean wide = w >= h;
        Date now = new Date();
        String t = DateFormat.getTimeFormat(getContext()).format(now);
        String d = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMMM"), now).toString();
        float size = wide ? w * .15f : w * .27f, room = wide ? w * (cut ? .9f : .62f) : w * .9f;
        time.setTextSize(size);
        float tw = time.measureText(t);
        if (tw > room) { size *= room / tw; time.setTextSize(size); }
        date.setTextSize(size * .29f);
        float shadow = size * .10f;
        if (!dim) {
            time.setShadowLayer(shadow, 0, size * .015f, 0x80000000);
            date.setShadowLayer(shadow * .7f, 0, size * .01f, 0x99000000);
        }
        long m = now.getTime() / 60000;
        float k = dim ? 3 : 1, dx = (m % 5 - 2) * w * .004f * k, dy = (m / 5 % 5 - 2) * w * .003f * k, x;
        // Die Kameras sitzen links. Gedreht liegt diese Seite rechts, unten oder oben.
        Paint.Align a = !wide ? Paint.Align.CENTER : rot == 180 && !cut ? Paint.Align.LEFT : Paint.Align.RIGHT;
        x = a == Paint.Align.CENTER ? w / 2 : a == Paint.Align.LEFT ? w * .05f : w * .95f;
        time.setTextAlign(a);
        date.setTextAlign(a);
        boolean up = wide ? top : rot == 90;
        float y = up ? h * .085f + size * .73f : h * .915f - size * .43f;
        c.drawText(t, x + dx, y + dy, time);
        c.drawText(d, x + dx, y + size * .42f + dy, date);
    }
}
