package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** Farbfeld: links nach rechts alle Farbtöne, oben hell, unten dunkel. */
final class Spectrum extends View {
    interface Pick { void color(int c, boolean done); }
    private final Paint hues = new Paint(Paint.ANTI_ALIAS_FLAG), light = new Paint(Paint.ANTI_ALIAS_FLAG), dark = new Paint(Paint.ANTI_ALIAS_FLAG), p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Pick pick;
    private int now;
    private float x, y; // 0 bis 1

    Spectrum(Context c, int now, Pick pick) { super(c); this.pick = pick; set(now); }

    /** So liegt eine Farbe im Feld: obere Hälfte von Weiß zur vollen Farbe, untere Hälfte bis fast Schwarz. */
    static int color(float x, float y) {
        float[] h = {x * 360, Math.min(1, y * 2), y < .5f ? 1 : 1 - (y - .5f) * 1.8f};
        return Color.HSVToColor(h);
    }
    void set(int c) {
        float[] h = new float[3];
        Color.colorToHSV(c, h);
        x = h[0] / 360;
        y = h[2] < .99f ? .5f + (1 - h[2]) / 1.8f : h[1] / 2;
        now = c | 0xFF000000;
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 190)); }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        hues.setShader(new LinearGradient(0, 0, w, 0, new int[]{0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000}, null, Shader.TileMode.CLAMP));
        light.setShader(new LinearGradient(0, 0, 0, h / 2f, 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        dark.setShader(new LinearGradient(0, h / 2f, 0, h, 0x00000000, 0xE6000000, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), round = Ui.dp(getContext(), 18), dot = Ui.dp(getContext(), 15), line = Ui.dp(getContext(), 3);
        r.set(0, 0, w, h);
        for (Paint q : new Paint[]{hues, light, dark}) c.drawRoundRect(r, round, round, q);
        float cx = Math.max(dot, Math.min(w - dot, x * w)), cy = Math.max(dot, Math.min(h - dot, y * h));
        p.setColor(0x40000000);
        c.drawCircle(cx, cy, dot + line * .6f, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, cy, dot, p);
        p.setColor(now);
        c.drawCircle(cx, cy, dot - line, p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true); // sonst scrollt die Karte
        x = Math.max(0, Math.min(.9999f, e.getX() / getWidth()));
        y = Math.max(0, Math.min(1, e.getY() / getHeight()));
        now = color(x, y);
        invalidate();
        pick.color(now, a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL);
        return true;
    }
}
