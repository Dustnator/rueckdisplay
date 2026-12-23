package de.rueckdisplay.app;

/** Wo die Karten liegen: neben den Kameras und gegenüber der Uhr. Ohne Android, damit testbar. */
final class Place {
    static final float SMALL = 124, BIG = 336, GAP = 14, EDGE = 26; // auf dem 976x596-Display in Pixeln
    static final float CAMERA = .303f;
    final float u, left, right; // u: ein Pixel des 976x596-Displays
    final boolean low;          // Karten unten, weil die Uhr oben steht
    private final float top, bottom;

    /** rot: so weit ist die Fläche gedreht. Die Kameras sitzen dann rechts, unten oder oben. */
    Place(int w, int h, int rot, boolean cut, boolean clockTop) {
        u = Math.min(w, h) / 596f;
        boolean wide = w >= h;
        float cam = cut ? 0 : CAMERA, e = EDGE * u;
        left = (wide && rot != 180 ? w * cam : 0) + e;
        right = w - (wide && rot == 180 ? w * cam : 0) - e;
        top = (!wide && rot != 90 ? h * cam : 0) + e;
        bottom = h - (!wide && rot == 90 ? h * cam : 0) - e;
        low = wide ? clockTop : rot == 90;
    }

    /** Oberkante einer Karte dieser Höhe, um away vom Rand weggerückt. */
    float top(float high, float away) { return low ? bottom - away - high : top + away; }
}
