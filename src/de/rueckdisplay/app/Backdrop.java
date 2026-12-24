package de.rueckdisplay.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.PixelCopy;
import android.view.View;

/**
 * Farbe "Passend zum Hintergrund": sieht alle paar Sekunden nach, was rund um die Uhr gerade zu sehen ist, und färbt
 * sie danach. Gelesen wird nur ein winziges Bild vom eigenen Fenster, gespeichert nichts.
 */
final class Backdrop implements PixelCopy.OnPixelCopyFinishedListener {
    private static final int W = 28, H = 18;
    private static final long FIRST_MS = 900, EVERY_MS = 2500; // zuerst muss die Animation da sein
    private final View page, stage;
    private final ClockView clock;
    private final Bitmap small = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final RectF area = new RectF(), time = new RectF(), date = new RectF();
    private final boolean tell;
    private boolean on, held, busy, seen, told;
    private int fails; // hintereinander, seit dem Einschalten
    private final Runnable look = new Runnable() { public void run() { look(); }};

    /** page: die ganze Fläche, stage: die darin vielleicht gedrehte Bühne mit der Uhr. tell: im Protokoll Bescheid geben. */
    Backdrop(View page, View stage, ClockView clock, boolean tell) { this.page = page; this.stage = stage; this.clock = clock; this.tell = tell; }

    void run(boolean on) {
        this.on = on;
        fails = 0;
        App.MAIN.removeCallbacks(look);
        if (on) App.MAIN.postDelayed(look, FIRST_MS);
    }
    /** Etwas liegt über der Animation, zum Beispiel die Auswahl: solange nicht hinschauen. */
    void hold(boolean held) { this.held = held; }

    /** Bis die Animation zu sehen ist: Farbe aus dem Vorschaubild. */
    void start(Scene s) {
        Thumbs.get(page.getContext(), s, new Thumbs.Done() { public void ready(Bitmap b) { if (!seen) clock.ink(guess(b, clock.side(), clock.up()), true); }});
    }
    /** side: 0 Uhr links, .5 in der Mitte, 1 rechts. */
    static int guess(Bitmap b, float side, boolean top) {
        int w = b.getWidth(), h = b.getHeight(), x = (int) (w * (.05f + .5f * side)), y = top ? h / 20 : h * 11 / 20, n = 0;
        int[] px = new int[240];
        for (int i = 0; i < 20; i++) for (int k = 0; k < 12; k++) px[n++] = b.getPixel(x + i * w * 2 / 100, y + k * h * 3 / 100);
        return Ink.from(px, Ink.WHITE);
    }

    /** Farbe, in der dieses Bild seine Umgebung anleuchtet. */
    static int shine(Bitmap b) { return Ink.shine(grid(b, 20, 12)); }
    /** Schriftfarben, die im Bild vorkommen. */
    static int[] palette(Bitmap b) { return Ink.palette(grid(b, 60, 36), 6); }
    private static int[] grid(Bitmap b, int nx, int ny) {
        int w = b.getWidth(), h = b.getHeight(), n = 0;
        int[] px = new int[nx * ny];
        for (int i = 0; i < nx; i++) for (int k = 0; k < ny; k++) px[n++] = b.getPixel((2 * i + 1) * w / (2 * nx), (2 * k + 1) * h / (2 * ny));
        return px;
    }

    private void look() {
        if (!on || fails >= 5) return;
        App.MAIN.postDelayed(look, EVERY_MS);
        if (busy || held || clock.timeBox.isEmpty()) return;
        time.set(clock.timeBox);
        date.set(clock.dateBox);
        area.set(time);
        area.union(date);
        float edge = clock.up() ? area.bottom : area.top, more = area.height() * .35f;
        area.inset(-more, -more);
        if (clock.up()) area.bottom = edge; else area.top = edge; // zur Mitte hin nicht: Dort liegen die Karten
        int[] at = new int[2];
        page.getLocationInWindow(at);
        for (RectF r : new RectF[]{time, date, area}) { stage.getMatrix().mapRect(r); r.offset(at[0] + stage.getLeft(), at[1] + stage.getTop()); }
        if (!area.intersect(at[0], at[1], at[0] + page.getWidth(), at[1] + page.getHeight())) return;
        busy = true;
        try { PixelCopy.request(((Activity) page.getContext()).getWindow(), new Rect((int) area.left, (int) area.top, (int) area.right, (int) area.bottom), small, this, App.MAIN); }
        catch (Throwable t) { busy = false; failed(t.toString()); }
    }

    @Override public void onPixelCopyFinished(int result) {
        busy = false;
        if (result != PixelCopy.SUCCESS) { failed("Fehler " + result); return; }
        if (!on || held) return;
        int[] all = new int[W * H], px = new int[W * H];
        small.getPixels(all, 0, W, 0, 0, W, H);
        int n = 0;
        boolean black = true;
        for (int i = 0; i < all.length; i++) { // die Schrift selbst zählt nicht mit, Durchsichtiges auch nicht
            float x = area.left + (i % W + .5f) * area.width() / W, y = area.top + (i / W + .5f) * area.height() / H;
            if (all[i] >>> 24 < 128 || time.contains(x, y) || date.contains(x, y)) continue;
            px[n++] = all[i];
            black &= (all[i] & 0xFFFFFF) == 0;
        }
        if (n == 0 || black && !seen) return; // die Animation lädt noch, oder das Handy gibt sie nicht her
        int to = Ink.from(java.util.Arrays.copyOf(px, n), clock.ink());
        if (!seen && tell) App.log("Uhr passt sich dem Hintergrund an");
        seen = true;
        fails = 0;
        if (Ink.far(to, clock.ink()) > 10) clock.ink(to, false); // Kleinigkeiten nicht nachziehen, das sieht nur unruhig aus
    }

    /** Geht es nicht, bleibt die Farbe, wie sie ist, zuerst also die aus dem Vorschaubild. Beim nächsten Einschalten neuer Versuch. */
    private void failed(String why) {
        if (++fails < 5 || told || !tell) return;
        told = true;
        App.log("Farbe hinter der Uhr nicht lesbar: " + why);
    }
}
