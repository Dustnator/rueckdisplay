package de.rueckdisplay.app;

/**
 * Schriftfarbe passend zum Bild dahinter: hell und leicht in dessen Farbton. Ist es dafür zu hell, wird sie dunkel.
 * Lesbarkeit geht vor, die Tönung wird schwächer, sobald der Kontrast nicht reicht. Ohne Android, damit testbar.
 */
final class Ink {
    static final int WHITE = 0xFFFFFFFF;
    private static final double CONTRAST = 4.5; // Empfehlung für normalen Text (WCAG)

    /** px: Farben rund um die Uhr. before: bisherige Schriftfarbe, damit sie an der Grenze nicht hin und her springt. */
    static int from(int[] px, int before) {
        if (px.length == 0) return before;
        double x = 0, y = 0;
        double[] glow = new double[px.length];
        int n = 0;
        for (int p : px) {
            glow[n++] = glow(p);
            double r = (p >> 16 & 255) / 255., g = (p >> 8 & 255) / 255., b = (p & 255) / 255., max = Math.max(r, Math.max(g, b)), c = max - Math.min(r, Math.min(g, b));
            if (c < .02) continue; // grau hat keinen Farbton
            double h = Math.PI / 3 * (max == r ? (g - b) / c : max == g ? 2 + (b - r) / c : 4 + (r - g) / c);
            x += Math.cos(h) * c; // Buntes zählt mehr, entgegengesetzte Farben heben sich auf
            y += Math.sin(h) * c;
        }
        // Gemessen wird an der ungünstigeren Hälfte: helle Stellen hinter heller Schrift, dunkle hinter dunkler
        java.util.Arrays.sort(glow);
        double low = 0, high = 0, half = (px.length + 1) / 2;
        for (int i = 0; i < half; i++) { low += glow[i] / half; high += glow[px.length - 1 - i] / half; }
        double white = contrast(1, high), black = contrast(.01, low);
        boolean dark = dark(before) ? white < 3.6 && black > white : white < 3 && black > 1.5 * white;
        double hard = dark ? low : high;
        x /= n;
        y /= n;
        if (dark) { x -= .015; y -= .026; } // eine Spur Blau: Auf Schnee sieht Anthrazit besser aus als Braun
        double hue = Math.atan2(y, x), pull = Math.hypot(x, y);
        double tone = dark ? Math.min(.8, .3 + 1.5 * pull) : Math.min(.42, 1.6 * pull), v = dark ? .3 : 1;
        int c = hsv(hue, tone, v);
        while (contrast(glow(c), hard) < CONTRAST && (dark ? v > .08 : tone > 0)) {
            if (dark) v -= .02; else tone = Math.max(0, tone - .02);
            c = hsv(hue, tone, v);
        }
        return c;
    }

    /** Helligkeit, wie das Auge sie wahrnimmt, 0 bis 1. */
    static double glow(int c) { return .2126 * linear(c >> 16 & 255) + .7152 * linear(c >> 8 & 255) + .0722 * linear(c & 255); }
    private static double linear(int v) { double x = v / 255.; return x <= .04045 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4); }
    static double contrast(double a, double b) { return (Math.max(a, b) + .05) / (Math.min(a, b) + .05); }

    static boolean dark(int c) { return .3 * (c >> 16 & 255) + .59 * (c >> 8 & 255) + .11 * (c & 255) < 128; }

    /** Kräftiger Ton derselben Farbe, für den Schein der Neonschrift. */
    static int vivid(int c) {
        double r = (c >> 16 & 255) / 255., g = (c >> 8 & 255) / 255., b = (c & 255) / 255., max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
        if (d < .02) return 0xFF6FC3FF; // Weiß leuchtet kühl
        double h = Math.PI / 3 * (max == r ? (g - b) / d : max == g ? 2 + (b - r) / d : 4 + (r - g) / d);
        return hsv(h, Math.min(1, .35 + 1.6 * d / max), 1);
    }

    static int mix(int a, int b, float k) {
        int o = 0;
        for (int s = 0; s < 32; s += 8) { int u = a >>> s & 255, v = b >>> s & 255; o |= Math.round(u + (v - u) * k) << s; }
        return o;
    }
    static int fade(int c, float a) { return Math.round((c >>> 24) * a) << 24 | c & 0xFFFFFF; }

    /** Unterschied der stärksten Farbe, 0 bis 255. */
    static int far(int a, int b) { return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255)))); }

    private static int hsv(double hue, double s, double v) {
        double h = (hue / (Math.PI / 3) + 12) % 6, f = h - Math.floor(h), p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f)), r, g, b;
        switch ((int) h) {
            case 0: r = v; g = t; b = p; break;
            case 1: r = q; g = v; b = p; break;
            case 2: r = p; g = v; b = t; break;
            case 3: r = p; g = q; b = v; break;
            case 4: r = t; g = p; b = v; break;
            default: r = v; g = p; b = q;
        }
        return 0xFF000000 | (int) Math.round(r * 255) << 16 | (int) Math.round(g * 255) << 8 | (int) Math.round(b * 255);
    }

    private Ink() {}
}
