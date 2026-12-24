package de.rueckdisplay.app;

/** Reine Regeln ohne Android: Wischgesten erkennen. */
final class Rules {
    static final int NONE = 0, SIDE = 1, OTHER = 2;

    /**
     * Welche Wischgeste war das? Ein Finger, höchstens eine Sekunde, deutlich in eine Richtung.
     * Seitlich ist die Kamera, hoch oder runter zeigt Xiaomis Anzeige.
     */
    static int swipe(float x0, float y0, float x1, float y1, long ms, int w, int h) {
        if (w <= 0 || h <= 0 || ms > 1000) return NONE;
        float dx = x1 - x0, dy = y1 - y0, ax = Math.abs(dx), ay = Math.abs(dy);
        if (ax >= w * .28f && ax >= 1.7f * ay) return SIDE;
        if (ay >= h * .22f && ay >= 1.5f * ax) return OTHER;
        return NONE;
    }

    private Rules() {}
}
