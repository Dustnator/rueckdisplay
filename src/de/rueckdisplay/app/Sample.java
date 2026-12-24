package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.text.format.DateFormat;
import android.view.View;
import java.util.Date;

/** Die Uhrzeit in einer der Schriften, als Probe auf einer Kachel. */
final class Sample extends View {
    private final Face face;
    private final float side;
    private final String now;
    private final RectF area = new RectF();

    /** side: .5 in der Mitte, 1 rechts. */
    Sample(Context c, Look.Style s, int ink, float side) {
        super(c);
        this.side = side;
        now = DateFormat.getTimeFormat(c).format(new Date());
        face = new Face(c, s, false);
        ink(ink);
    }
    /** Dunkle Schrift wäre auf der Kachel nicht zu sehen. */
    void ink(int color) { face.ink(color == Look.AUTO || Ink.dark(color) ? Ink.WHITE : color); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight() * .72f, edge = h * .22f, size = h * .62f; // unten steht der Name
        size *= Math.min(1, (w - 2 * edge) / face.timeWidth(now, size));
        face.time(c, now, edge + (w - 2 * edge) * side, h / 2 + size * .4f, size, side, area);
    }
}
