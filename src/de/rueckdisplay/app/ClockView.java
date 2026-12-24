package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Uhrzeit und Datum über der Animation oder, gedimmt, grau auf Schwarz. Wandert jede Minute ein Stück, damit sich nichts einbrennt. */
final class ClockView extends View {
    private static final long FADE_MS = 1200;
    private final boolean top, cut, dim, text;
    private final int rot;
    private final Look look;
    private final Face face;
    private final TextPaint note = new TextPaint(new Paint(Paint.ANTI_ALIAS_FLAG));
    private List<String> lines = new ArrayList<String>();
    private int from, to;
    private long since = -FADE_MS;
    private float tight;
    final RectF timeBox = new RectF(), dateBox = new RectF(); // wo beides zuletzt stand
    private final Runnable tick = new Runnable() { public void run() {
        invalidate();
        postDelayed(this, 60040 - System.currentTimeMillis() % 60000);
    }};

    /** dim: für das gedimmte Display. text: false zeigt dort nur Schwarz, das Display wirkt dann aus. */
    ClockView(Context c, Look look, boolean top, int rot, boolean cut, boolean dim, boolean text) {
        super(c);
        this.look = look; this.top = top; this.rot = rot; this.cut = cut; this.dim = dim; this.text = text;
        face = new Face(c, look.style, dim);
        from = to = look.auto() ? Ink.WHITE : look.ink;
        note.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        note.setColor(0xFF7E7E7E);
        if (dim) setBackgroundColor(0xFF000000);
        else if (look.style.effect == Look.GLOW) setLayerType(LAYER_TYPE_HARDWARE, null); // der Schein muss nicht für jedes Bild der Animation neu entstehen
    }

    /** Zeilen unter dem Datum, bei einer Uhr unten darüber: was läuft und was sich gemeldet hat. */
    void lines(List<String> l) { lines = l; invalidate(); }

    /** Sofort neu zeichnen: Während das Handy schläft, bleibt der Minutentakt stehen. */
    void refresh() { removeCallbacks(tick); tick.run(); }

    int ink() { return to; }
    /** Neue Schriftfarbe, weich übergeblendet. */
    void ink(int color, boolean atOnce) {
        if (dim || (color == to && !atOnce)) return;
        from = atOnce ? color : now();
        to = color;
        since = SystemClock.uptimeMillis();
        invalidate();
    }
    private int now() { return Ink.mix(from, to, Math.min(1, (SystemClock.uptimeMillis() - since) / (float) FADE_MS)); }

    /** 1: Die große Musiksteuerung ist offen, dann macht die Uhr ein wenig Platz. */
    void tight(float k) { if (k != tight) { tight = k; invalidate(); } }

    // Die Kameras sitzen links. Gedreht liegt diese Seite rechts, unten oder oben.
    /** 0: Uhr links, .5: in der Mitte, 1: rechts. */
    float side() { return rot % 180 != 0 ? .5f : rot == 180 && !cut ? 0 : 1; }
    boolean up() { return rot % 180 != 0 ? rot == 90 : top; }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(tick); tick.run(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(tick); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w == 0 || h == 0 || !text) return;
        boolean wide = w >= h, up = up();
        Date now = new Date();
        Locale lang = Lang.locale();
        String t = DateFormat.getTimeFormat(getContext()).format(now);
        String d = look.date == Look.NONE ? "" : new SimpleDateFormat(DateFormat.getBestDateTimePattern(lang, look.pattern()), lang).format(now);
        float size = w * (wide ? .15f : .27f) * look.size, room = wide ? w * (cut ? .9f : .62f) : w * .9f, edge = h * (.085f - .03f * tight);
        size *= Math.min(1, room / face.timeWidth(t, size));
        if (tight > 0) {
            Place p = new Place((int) w, (int) h, rot, cut, top);
            float big = Place.BIG * p.u, at = p.top(big, 0), free = (up ? at : h - at - big) - edge - 10 * p.u;
            float need = face.rise(t, size) + (d.isEmpty() ? 0 : size * .42f + face.fall(d, size * .29f));
            size *= 1 - tight * Math.max(0, 1 - free / need);
        }
        float small = size * .29f;
        if (!d.isEmpty()) small *= Math.min(1, room / face.dateWidth(d, small));
        if (!dim) face.ink(now());

        long m = now.getTime() / 60000;
        float k = dim ? 3 : 1, dx = (m % 5 - 2) * w * .004f * k, dy = (m / 5 % 5 - 2) * w * .003f * k;
        float side = side(), x = dx + w * (.05f + .9f * side);
        float y = dy + (up ? edge + face.rise(t, size) : h - edge - size * (d.isEmpty() ? .08f : .43f));
        face.time(c, t, x, y, size, side, timeBox);
        if (d.isEmpty()) dateBox.set(timeBox); else face.date(c, d, x, y + size * .42f, size, small, side, dateBox);

        note.setTextSize(size * .24f);
        note.setTextAlign(side == .5f ? Paint.Align.CENTER : side == 0 ? Paint.Align.LEFT : Paint.Align.RIGHT);
        for (int i = 0; i < lines.size(); i++) {
            float at = up ? size * ((d.isEmpty() ? .45f : .92f) + .36f * i) : -size * (1.02f + .36f * (lines.size() - 1 - i));
            c.drawText(TextUtils.ellipsize(lines.get(i), note, room, TextUtils.TruncateAt.END).toString(), x, y + at, note);
        }
        if (!dim && SystemClock.uptimeMillis() - since < FADE_MS) postInvalidateOnAnimation();
    }
}
