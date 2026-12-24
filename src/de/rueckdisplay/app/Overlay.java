package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Karten über der Animation: Musik mit Cover und Tasten, daneben Anrufe, Timer und neue Nachrichten.
 * Gezeichnet wird in den Maßen des 976x596-Displays, Place rechnet um.
 */
final class Overlay extends View {
    private static final int NOTHING = 0, PLAY = 1, NEXT = 2, PREV = 3, MUSIC = 4, NOTE = 5;
    private static final int WHITE = 0xFFFFFFFF, SOFT = 0xC4FFFFFF, FAINT = 0x99FFFFFF, GREEN = 0xE0124534;
    private static final long BIG_MS = 10000;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Typeface bold = Typeface.create("sans-serif-medium", Typeface.NORMAL), plain = Typeface.create("sans-serif", Typeface.NORMAL);
    private final Path path = new Path();
    private final RectF r = new RectF();
    private final int rot;
    /** Wer die Uhr zeichnet: neuer Text fürs gedimmte Display, und wie weit die große Steuerung offen ist (0 bis 1). */
    interface Host { void lines(); void big(float k); }
    private final boolean cut;
    private boolean clockTop;
    private final Host host;
    private final Music music;
    private final Slide shown = new Slide(260), big = new Slide(240), hint = new Slide(260);
    private Place place;
    private Track track;  // bleibt bis zum Ende des Ausblendens
    private Notice note;
    private List<String> lines = new ArrayList<String>();
    private boolean running, moving;
    private int pressed;
    private long last;
    private float driftX, driftY;
    private final Runnable refresh = new Runnable() { public void run() { refresh(); }};
    private final Runnable inbox = new Runnable() { public void run() { if (music != null) music.look(false); refresh(); }};
    private final Runnable beat = new Runnable() { public void run() { invalidate(); }};
    private final Runnable shrink = new Runnable() { public void run() { grow(false); }};

    /** Weicher Übergang zwischen 0 und 1. */
    private static final class Slide {
        final float ms;
        float at, to;
        Slide(float ms) { this.ms = ms; }
        boolean step(long dt) {
            at = at < to ? Math.min(to, at + dt / ms) : Math.max(to, at - dt / ms);
            return at != to;
        }
        float soft() { return at * at * (3 - 2 * at); }
    }

    Overlay(Context c, boolean clockTop, int rot, boolean cut, Host host) {
        super(c);
        this.clockTop = clockTop; this.rot = rot; this.cut = cut; this.host = host;
        music = App.music(c) ? new Music(c, refresh) : null;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Inbox.open(getContext(), inbox); // zuerst, damit die Musik weiß, welche App noch offen ist
        if (music != null) music.start();
        refresh();
    }
    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        running = false;
        if (music != null) music.stop();
        Inbox.DECK.leave(inbox);
        for (Runnable x : new Runnable[]{refresh, beat, shrink}) App.MAIN.removeCallbacks(x);
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { place = w > 0 && h > 0 ? new Place(w, h, rot, cut, clockTop) : null; }
    /** Die Uhr ist umgezogen: Die Karten liegen immer gegenüber. */
    void clockTop(boolean top) { clockTop = top; onSizeChanged(getWidth(), getHeight(), 0, 0); invalidate(); }

    /** false: verdeckt, gedimmt oder aus. */
    void run(boolean on) {
        running = on;
        if (!on) { App.MAIN.removeCallbacks(beat); grow(false); }
        Inbox.DECK.lit(inbox, on, System.currentTimeMillis());
        check();
        if (shown.to == 0) shown.at = 0; // im Dunkeln beendet: nicht erst noch ausblenden
    }

    /** Stimmt noch alles? Nach dem Einschalten und auf dem gedimmten Display jede Minute. */
    void check() { if (music != null) music.look(true); refresh(); }

    /** Fürs gedimmte Display: was läuft und was sich gemeldet hat. */
    List<String> lines() { return lines; }

    private void refresh() {
        App.MAIN.removeCallbacks(refresh);
        long now = System.currentTimeMillis();
        Track t = music == null ? null : music.track();
        Notice n = Inbox.DECK.top(now);
        if (t != null) track = t; else grow(false);
        if (n != null && n != note && n.kind == Notice.CALL) grow(false); // sonst verdeckt die große Karte den Anruf
        if (n != null) note = n;
        shown.to = t != null ? 1 : 0;
        hint.to = n != null ? 1 : 0;
        long next = Inbox.DECK.next(now);
        if (next >= 0) App.MAIN.postDelayed(refresh, next + 20);
        List<String> l = new ArrayList<String>();
        if (t != null && t.playing) l.add("\u266a " + t.title + (t.artist.isEmpty() ? "" : " \u00b7 " + t.artist));
        l.addAll(Inbox.DECK.lines(2, android.text.format.DateFormat.is24HourFormat(getContext()) ? "HH:mm" : "h:mm a"));
        setContentDescription(t == null ? null : Lang.of("Musik: ", "Music: ") + t.title + ", " + t.artist);
        invalidate();
        if (l.equals(lines)) return;
        lines = l;
        host.lines();
    }

    private void grow(boolean on) {
        App.MAIN.removeCallbacks(shrink);
        if (on) App.MAIN.postDelayed(shrink, BIG_MS);
        if (big.to == (on ? 1 : 0)) return;
        big.to = on ? 1 : 0;
        invalidate();
    }

    // Zeichnen

    @Override protected void onDraw(Canvas c) {
        if (place == null) return;
        long t = SystemClock.uptimeMillis(), dt = moving ? Math.min(50, t - last) : 16;
        last = t;
        moving = shown.step(dt) | big.step(dt) | hint.step(dt);
        host.big(big.soft());
        long min = System.currentTimeMillis() / 60000; // wandert wie die Uhr, damit sich nichts einbrennt
        driftX = (min % 5 - 2) * getWidth() * .004f;
        driftY = (min / 5 % 5 - 2) * getWidth() * .003f;
        c.save();
        c.translate(driftX, driftY);
        if (note != null && hint.at > 0) drawNote(c);
        if (track != null && shown.at > 0) drawMusic(c);
        c.restore();
        if (moving) postInvalidateOnAnimation();
        App.MAIN.removeCallbacks(beat);
        if (!running || moving) return;
        long wait = -1;
        if (shown.at > 0 && track.speed != 0) wait = 1000 - track.now(SystemClock.elapsedRealtime()) % 1000 + 10;
        if (hint.at > 0 && note.when > 0) {
            long off = (System.currentTimeMillis() - note.when) % 1000, w = 1000 - (off < 0 ? off + 1000 : off) + 10;
            wait = wait < 0 ? w : Math.min(wait, w);
        }
        if (wait >= 0) App.MAIN.postDelayed(beat, wait);
    }

    private static float mix(float a, float b, float k) { return a + (b - a) * k; }
    private float width() { return (place.right - place.left) / place.u; }
    private float high() { return mix(Place.SMALL, Place.BIG, big.soft()); }
    private float top() { return place.top(high() * place.u, 0); }
    private boolean hasNext() { return track.next && width() >= 600; } // sonst bleibt kein Platz für den Titel
    private float playX(float k) { return mix(width() - 62 - (hasNext() ? 106 : 0), width() / 2, k); }

    /** Fängt eine Karte an: Platte in Kartenfarbe, danach gilt ihr eigenes Maß ab links oben. */
    private void begin(Canvas c, float top, float high, float seen, int color) {
        float u = place.u, slide = (place.low ? 1 : -1) * (1 - seen) * 30 * u;
        c.save();
        c.translate(place.left, top + slide);
        c.scale(u, u);
        r.set(0, 0, width(), high);
        if (seen < 1) c.saveLayerAlpha(-2, -2, width() + 2, high + 2, Math.round(255 * seen));
        else c.save();
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRoundRect(r, 42, 42, p);
        r.inset(1, 1);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor(0x24FFFFFF);
        c.drawRoundRect(r, 41, 41, p);
        p.setStyle(Paint.Style.FILL);
    }
    private void end(Canvas c) { c.restore(); c.restore(); }

    private void drawMusic(Canvas c) {
        float k = big.soft(), w = width(), high = high();
        long now = SystemClock.elapsedRealtime();
        Track t = track;
        begin(c, top(), high, shown.soft(), Math.round(mix(0xE0, 0xF4, k)) << 24 | t.tint & 0xFFFFFF);
        float at = mix(14, 24, k), size = mix(96, 132, k);
        if (t.art != null) picture(c, t.art, at, at, size, mix(20, 24, k));
        else {
            p.setColor(0x26FFFFFF);
            r.set(at, at, at + size, at + size);
            c.drawRoundRect(r, 20, 20, p);
            text(c, "\u266a", at + size / 2, at + size * .68f, size * .55f, SOFT, plain, size, Paint.Align.CENTER, 1);
        }

        float a = Math.max(0, 1 - 2.5f * k), room = playX(0) - 50 - 10 - 128;
        if (a > 0) {
            boolean one = t.artist.isEmpty();
            text(c, t.title, 128, one ? 74 : 57, 33, WHITE, bold, room, Paint.Align.LEFT, a);
            if (!one) text(c, t.artist, 128, 94, 26, SOFT, plain, room, Paint.Align.LEFT, a);
        }
        a = Math.max(0, 2 * k - 1);
        if (a > 0) {
            float x = 180, wide = w - x - 28, y = 66;
            if (!t.app.isEmpty()) { text(c, t.app, x, 48, 22, FAINT, plain, wide, Paint.Align.LEFT, a); y = 92; }
            String[] two = split(t.title, 34, wide);
            text(c, two[0], x, y, 34, WHITE, bold, wide, Paint.Align.LEFT, a);
            if (two.length > 1) text(c, two[1], x, y += 39, 34, WHITE, bold, wide, Paint.Align.LEFT, a);
            text(c, t.artist, x, y + 37, 26, SOFT, plain, wide, Paint.Align.LEFT, a);
            if (t.length > 0) {
                bar(c, 28, w - 28, 194, 1, 0x3DFFFFFF, a);
                bar(c, 28, w - 28, 194, t.part(now), WHITE, a);
                text(c, Notice.time(t.now(now)), 28, 230, 22, SOFT, plain, 160, Paint.Align.LEFT, a);
                text(c, Notice.time(t.length), w - 28, 230, 22, SOFT, plain, 160, Paint.Align.RIGHT, a);
            }
        }

        // Klein: Fortschritt als Ring um die Taste. Groß: weiße Taste, der Balken zeigt den Fortschritt.
        float x = playX(k), y = mix(62, 270, k), ring = mix(38, 50, k);
        if (pressed == PLAY) dot(c, x, y, ring + 10, 0x33FFFFFF);
        if (k < 1) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(fade(0x3DFFFFFF, 1 - k));
            c.drawCircle(x, y, ring, p);
            p.setColor(fade(WHITE, 1 - k));
            r.set(x - ring, y - ring, x + ring, y + ring);
            if (t.length > 0) c.drawArc(r, -90, 360 * t.part(now), false, p);
            p.setStyle(Paint.Style.FILL);
        }
        if (k > 0) dot(c, x, y, ring, fade(WHITE, k));
        int ink = (int) mix(255, 20, k);
        sign(c, PLAY, x, y, mix(17, 21, k), 0xFF000000 | ink << 16 | ink << 8 | (int) mix(255, 40, k));
        if (hasNext() || k > 0) {
            float nx = mix(w - 58, w * .82f, k);
            if (pressed == NEXT) dot(c, nx, y, 48, 0x33FFFFFF);
            sign(c, NEXT, nx, y, mix(17, 24, k), fade(WHITE, (t.next ? 1 : .3f) * (hasNext() ? 1 : k)));
        }
        if (k > 0) {
            if (pressed == PREV) dot(c, w * .18f, y, 48, 0x33FFFFFF);
            sign(c, PREV, w * .18f, y, 24, fade(WHITE, (t.prev ? 1 : .3f) * k));
        }
        end(c);
    }

    private float noteTop() { return place.top(Place.SMALL * place.u, shown.soft() * (Place.SMALL + Place.GAP) * place.u); }

    private void drawNote(Canvas c) {
        Notice n = note;
        float seen = hint.soft() * (1 - big.soft());
        if (seen <= 0) return;
        begin(c, noteTop(), Place.SMALL, seen, n.kind == Notice.CALL ? GREEN : Track.GREY);
        if (pressed == NOTE) { r.set(0, 0, width(), Place.SMALL); p.setColor(0x1AFFFFFF); c.drawRoundRect(r, 42, 42, p); }
        if (n.picture != null) {
            picture(c, n.picture, 16, 16, 92, 46);
            if (n.icon != null) picture(c, n.icon, 74, 74, 40, 10);
        } else if (n.icon != null) picture(c, n.icon, 20, 20, 84, 20);
        else dot(c, 62, 62, 42, 0x26FFFFFF);
        String clock = n.clock(System.currentTimeMillis());
        float w = width(), room = w - 128 - 28;
        if (!clock.isEmpty()) {
            text(c, clock, w - 28, 77, 42, WHITE, plain, 220, Paint.Align.RIGHT, 1);
            p.setTextSize(42);
            room -= p.measureText(clock) + 18;
        }
        boolean one = n.text.isEmpty();
        text(c, n.title, 128, one ? 74 : 57, 33, WHITE, bold, room, Paint.Align.LEFT, 1);
        if (!one) text(c, n.text, 128, 94, 26, SOFT, plain, room, Paint.Align.LEFT, 1);
        end(c);
    }

    private static int fade(int color, float a) { return Math.round((color >>> 24) * Math.max(0, Math.min(1, a))) << 24 | color & 0xFFFFFF; }

    private void text(Canvas c, String s, float x, float y, float size, int color, Typeface f, float room, Paint.Align align, float a) {
        p.setTypeface(f);
        p.setTextSize(size);
        p.setTextAlign(align);
        p.setColor(fade(color, a));
        c.drawText(fit(s, room), x, y, p);
    }
    /** Kürzt mit Auslassungspunkten. Schrift und Größe müssen schon eingestellt sein. */
    private String fit(String s, float room) {
        if (p.measureText(s) <= room) return s;
        int n = p.breakText(s, true, Math.max(0, room - p.measureText("\u2026")), null);
        if (n > 0 && n < s.length() && Character.isLowSurrogate(s.charAt(n))) n--;
        return s.substring(0, n).trim() + "\u2026";
    }
    /** Auf höchstens zwei Zeilen verteilen, möglichst zwischen zwei Wörtern. */
    private String[] split(String s, float size, float room) {
        p.setTypeface(bold);
        p.setTextSize(size);
        if (p.measureText(s) <= room) return new String[]{s};
        int n = p.breakText(s, true, room, null), gap = s.lastIndexOf(' ', n);
        if (gap > n / 3) return new String[]{s.substring(0, gap), s.substring(gap + 1)};
        if (n > 0 && n < s.length() && Character.isLowSurrogate(s.charAt(n))) n--;
        return new String[]{s.substring(0, n), s.substring(n)};
    }

    private void picture(Canvas c, Bitmap b, float x, float y, float size, float round) {
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        float k = size / Math.min(b.getWidth(), b.getHeight());
        m.setScale(k, k);
        m.postTranslate(x + (size - b.getWidth() * k) / 2, y + (size - b.getHeight() * k) / 2);
        s.setLocalMatrix(m);
        p.setColor(WHITE);
        p.setShader(s);
        r.set(x, y, x + size, y + size);
        c.drawRoundRect(r, round, round, p);
        p.setShader(null);
    }
    private void dot(Canvas c, float x, float y, float radius, int color) { p.setColor(color); c.drawCircle(x, y, radius, p); }
    private void bar(Canvas c, float x0, float x1, float y, float part, int color, float a) {
        p.setColor(fade(color, a));
        r.set(x0, y - 4, Math.max(x0 + 8, mix(x0, x1, part)), y + 4);
        c.drawRoundRect(r, 4, 4, p);
    }

    /** Zeichen auf den Tasten, etwa 2s hoch. */
    private void sign(Canvas c, int what, float x, float y, float s, int color) {
        p.setColor(color);
        if (what == PLAY && track.playing) {
            r.set(x - s * .78f, y - s, x - s * .2f, y + s);
            c.drawRoundRect(r, s * .18f, s * .18f, p);
            r.set(x + s * .2f, y - s, x + s * .78f, y + s);
            c.drawRoundRect(r, s * .18f, s * .18f, p);
            return;
        }
        float d = what == PREV ? -1 : 1, off = what == PLAY ? .1f : -.28f;
        path.reset();
        path.moveTo(x + d * s * (off - .66f), y - s * .84f);
        path.lineTo(x + d * s * (off + .74f), y);
        path.lineTo(x + d * s * (off - .66f), y + s * .84f);
        path.close();
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeWidth(s * .28f);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        if (what == PLAY) return;
        r.set(x + d * s * .82f - s * .15f, y - s * .95f, x + d * s * .82f + s * .15f, y + s * .95f);
        c.drawRoundRect(r, s * .13f, s * .13f, p);
    }

    // Berühren: Was keine Karte trifft, geht an die Animation

    private int hit(float ex, float ey) {
        if (place == null) return NOTHING;
        float x = (ex - driftX - place.left) / place.u, w = width();
        if (x < 0 || x > w) return NOTHING;
        if (shown.to == 1 && track != null) {
            float y = (ey - driftY - top()) / place.u;
            if (y >= 0 && y <= high()) {
                if (big.to == 1) return y < 208 ? MUSIC : x < w / 3 ? (track.prev ? PREV : MUSIC) : x > w * 2 / 3 ? (track.next ? NEXT : MUSIC) : PLAY;
                float play = playX(0);
                return x < play - 54 ? MUSIC : hasNext() && x > play + 53 ? NEXT : PLAY;
            }
        }
        float y = (ey - driftY - noteTop()) / place.u;
        return hint.to == 1 && big.to == 0 && y >= 0 && y <= Place.SMALL ? NOTE : NOTHING;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(), h = hit(e.getX(), e.getY());
        if (a == MotionEvent.ACTION_DOWN) {
            if (h == NOTHING) return false;
            pressed = h;
        } else if (a == MotionEvent.ACTION_UP) {
            int was = pressed;
            pressed = NOTHING;
            if (h == was) tap(h);
        } else if (a == MotionEvent.ACTION_CANCEL || h != pressed) pressed = NOTHING;
        invalidate();
        return true;
    }

    private void tap(int what) {
        if (what == NOTHING) return;
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (what == NOTE) { if (note != null) Inbox.DECK.hide(note.key); return; }
        if (what == MUSIC) { grow(big.to == 0); return; }
        if (big.to == 1) grow(true); // neue Frist
        if (what == PLAY) music.toggle(); else if (what == NEXT) music.next(); else music.previous();
    }
}
