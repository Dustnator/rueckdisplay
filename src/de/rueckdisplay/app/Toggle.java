package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Schalter: Kapsel mit rundem Knopf. Bedient wird die ganze Zeile, er selbst zeigt nur den Stand (und sagt ihn beim Vorlesen). */
final class Toggle extends View {
    private static final long MS = 180;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private boolean on;
    private long since = -MS;

    Toggle(Context c, boolean on) { super(c); this.on = on; say(); }
    private void say() { setContentDescription(on ? Lang.of("ein", "on") : Lang.of("aus", "off")); }

    boolean on() { return on; }
    void set(boolean on) {
        if (on == this.on) return;
        this.on = on;
        since = SystemClock.uptimeMillis();
        say();
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(Ui.dp(getContext(), 50), Ui.dp(getContext(), 30)); }

    @Override protected void onDraw(Canvas c) {
        float t = Math.min(1, (SystemClock.uptimeMillis() - since) / (float) MS), k = t * t * (3 - 2 * t), at = on ? k : 1 - k;
        float w = getWidth(), h = getHeight(), edge = h * .07f;
        p.setColor(Ink.mix(Ui.RAISED, Ui.GREEN, at));
        r.set(0, 0, w, h);
        c.drawRoundRect(r, h / 2, h / 2, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(h / 2 + (w - h) * at, h / 2, h / 2 - edge, p);
        if (t < 1) postInvalidateOnAnimation();
    }
}
