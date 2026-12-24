package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Einfaches Linienzeichen oben links auf einer Kachel. */
final class Icon extends View {
    static final int PLUS = 0, FOLDER = 1;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final int what;

    Icon(Context c, int what) {
        super(c);
        this.what = what;
        p.setColor(Ui.TEXT);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.dp(c, 2));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override protected void onDraw(Canvas c) {
        float u = Ui.dp(getContext(), 1), x = 15 * u, y = 15 * u;
        path.reset();
        if (what == PLUS) {
            r.set(x, y, x + 24 * u, y + 24 * u);
            c.drawOval(r, p);
            path.moveTo(x + 12 * u, y + 7 * u);
            path.lineTo(x + 12 * u, y + 17 * u);
            path.moveTo(x + 7 * u, y + 12 * u);
            path.lineTo(x + 17 * u, y + 12 * u);
        } else {
            path.moveTo(x, y + 5 * u);
            path.lineTo(x, y + 2 * u);
            path.lineTo(x + 9 * u, y + 2 * u);
            path.lineTo(x + 12 * u, y + 5 * u);
            path.lineTo(x + 25 * u, y + 5 * u);
            path.lineTo(x + 25 * u, y + 21 * u);
            path.lineTo(x, y + 21 * u);
            path.close();
        }
        c.drawPath(path, p);
    }
}
