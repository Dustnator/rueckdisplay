package de.rueckdisplay.app;

import android.graphics.Bitmap;

/** Der Titel, der gerade läuft. Zeiten in Millisekunden. Ohne Android, damit testbar. */
final class Track {
    static final long PAUSED_MS = 60000; // so lange bleibt ein angehaltener Titel stehen
    static final long SILENT_MS = 15000; // so lange darf "spielt" gemeldet sein, ohne dass Ton kommt
    static final int GREY = 0xE0282B45;

    String pkg = "", app = "", title = "", artist = "";
    Bitmap art;
    int tint = GREY;
    long length, position, at; // position galt zum Zeitpunkt at (Zeit seit dem Einschalten des Handys)
    float speed; // 0: steht
    boolean playing, next, prev;

    /** Zustände aus android.media.session.PlaybackState: spielt, spult, lädt nach oder wechselt den Titel. */
    static boolean active(int state) { return state >= 3 && state != 7; }
    /** Nur dabei läuft auch die Zeit weiter. */
    static boolean moving(int state) { return state >= 3 && state <= 5; }

    /** Zeigen? quiet: so lange ist es schon still. open: Die Musik-App hat noch ihre Mitteilung, null: unbekannt. */
    static boolean show(int state, boolean loud, long quiet, Boolean open) {
        if (active(state)) return loud || quiet < SILENT_MS;
        return state == 2 && quiet < PAUSED_MS && !Boolean.FALSE.equals(open);
    }

    long now(long t) {
        long p = position + (long) ((t - at) * speed);
        return Math.max(0, length > 0 ? Math.min(p, length) : p);
    }
    float part(long t) { return length <= 0 ? 0 : now(t) / (float) length; }

    /** Kartenfarbe aus dem Cover: kräftige Farben zählen mehr, dunkel genug für weiße Schrift. */
    static int tint(int[] pixels) {
        double r = 0, g = 0, b = 0, n = 0;
        for (int p : pixels) {
            int x = p >> 16 & 255, y = p >> 8 & 255, z = p & 255;
            double w = 1 + (Math.max(x, Math.max(y, z)) - Math.min(x, Math.min(y, z))) / 12.0;
            r += x * w; g += y * w; b += z * w; n += w;
        }
        if (n == 0) return GREY;
        double top = Math.max(r, Math.max(g, b)) / n, k = (44 + top * .2) / Math.max(1, top) / n;
        return 0xE0000000 | (int) (r * k) << 16 | (int) (g * k) << 8 | (int) (b * k);
    }
}
