package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Eine Farbe zum Antippen. Ohne Farbe (0) ein Regenbogenring: Er öffnet das Farbfeld. */
final class Dot extends View {
    final int color;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final String name;
    private boolean on;

    Dot(Context c, int color, String name, OnClickListener tap) {
        super(c);
        this.color = color; this.name = name;
        setContentDescription(name);
        setOnClickListener(tap);
        Ui.press(this);
    }

    void select(boolean on) {
        this.on = on;
        Ui.say(this, name, on);
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 52)); }

    @Override protected void onDraw(Canvas c) {
        float x = getWidth() / 2f, y = getHeight() / 2f, u = Ui.dp(getContext(), 1), size = 18 * u;
        p.setStyle(Paint.Style.FILL);
        if (color != 0) {
            p.setColor(color);
            c.drawCircle(x, y, size, p);
        } else {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5 * u);
            r.set(x - size + 2.5f * u, y - size + 2.5f * u, x + size - 2.5f * u, y + size - 2.5f * u);
            for (int i = 0; i < 360; i += 6) { p.setColor(Color.HSVToColor(new float[]{i, .75f, 1})); c.drawArc(r, i, 7, false, p); }
            p.setColor(Ui.TEXT);
            p.setStrokeWidth(2 * u);
            c.drawLine(x - 5 * u, y, x + 5 * u, y, p);
            c.drawLine(x, y - 5 * u, x, y + 5 * u, p);
        }
        if (!on) return;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * u);
        p.setColor(Ui.TEXT);
        c.drawCircle(x, y, size + 4.5f * u, p);
    }
}
