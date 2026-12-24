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
            double[] t = tone(p);
            if (t[1] < .02) continue; // grau hat keinen Farbton
            x += Math.cos(t[0]) * t[1]; // Buntes zählt mehr, entgegengesetzte Farben heben sich auf
            y += Math.sin(t[0]) * t[1];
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

    /** Mittlere Farbe, kräftiger als im Durchschnitt und nie grell: So leuchtet ein Bild seine Umgebung an. */
    static int shine(int[] px) {
        double[] c = new double[3];
        for (int p : px) for (int i = 0; i < 3; i++) c[i] += (p >> 16 - 8 * i & 255) / (double) px.length;
        for (int i = 0; i < 3; i++) c[i] = linear(c[i]);
        double grey = .2126 * c[0] + .7152 * c[1] + .0722 * c[2], max = .0001;
        for (int i = 0; i < 3; i++) max = Math.max(max, c[i] = Math.max(0, grey + 2.3 * (c[i] - grey)));
        int out = 0xFF;
        for (double x : c) out = out << 8 | (int) Math.round(255 * Math.pow(x * .25 / (max + .02), 1 / 2.2)); // dunkle Bilder leuchten weniger
        return out;
    }

    /** Bis zu n verschiedene Farbtöne aus einem Bild, die auffälligsten zuerst und hell genug zum Lesen. */
    static int[] palette(int[] px, int n) {
        double[] much = new double[24], x = new double[24], y = new double[24], full = new double[24];
        for (int p : px) {
            double[] t = tone(p);
            if (t[1] < .12) continue;
            double w = t[1] * t[2];
            int i = (int) Math.floor((t[0] / (2 * Math.PI) + 1) * 24) % 24;
            much[i] += w; x[i] += Math.cos(t[0]) * w; y[i] += Math.sin(t[0]) * w; full[i] += t[1] / t[2] * w;
        }
        int[] out = new int[n];
        int k = 0;
        double first = 0;
        while (k < n) {
            int best = 0;
            for (int i = 1; i < 24; i++) if (much[i] > much[best]) best = i;
            if (much[best] <= 0 || much[best] < first * .02) break; // nur noch Reste
            first = Math.max(first, much[best]);
            out[k++] = hsv(Math.atan2(y[best], x[best]), Math.min(.62, full[best] / much[best] * .8), 1);
            much[best] = 0;
            for (int d : new int[]{1, 23}) much[(best + d) % 24] *= .15; // der Nachbarton sähe fast gleich aus
        }
        return java.util.Arrays.copyOf(out, k);
    }

    /** Farbton als Winkel, Buntheit (0: grau) und stärkste Farbe. */
    private static double[] tone(int c) {
        double r = (c >> 16 & 255) / 255., g = (c >> 8 & 255) / 255., b = (c & 255) / 255., max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
        return new double[]{d == 0 ? 0 : Math.PI / 3 * (max == r ? (g - b) / d : max == g ? 2 + (b - r) / d : 4 + (r - g) / d), d, max};
    }
    /** Helligkeit, wie das Auge sie wahrnimmt, 0 bis 1. */
    static double glow(int c) { return .2126 * linear(c >> 16 & 255) + .7152 * linear(c >> 8 & 255) + .0722 * linear(c & 255); }
    private static double linear(double v) { double x = v / 255; return x <= .04045 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4); }
    static double contrast(double a, double b) { return (Math.max(a, b) + .05) / (Math.min(a, b) + .05); }

    static boolean dark(int c) { return .3 * (c >> 16 & 255) + .59 * (c >> 8 & 255) + .11 * (c & 255) < 128; }

    /** Kräftiger Ton derselben Farbe, für den Schein der Neonschrift. */
    static int vivid(int c) {
        double[] t = tone(c);
        return t[1] < .02 ? 0xFF6FC3FF : hsv(t[0], Math.min(1, .35 + 1.6 * t[1] / t[2]), 1); // Weiß leuchtet kühl
    }

    static int mix(int a, int b, float k) {
        int o = 0;
        for (int s = 0; s < 32; s += 8) { int u = a >>> s & 255, v = b >>> s & 255; o |= Math.round(u + (v - u) * k) << s; }
        return o;
    }
    /** Dieselbe Farbe, durchsichtiger. */
    static int fade(int c, float a) { return Math.round((c >>> 24) * Math.max(0, Math.min(1, a))) << 24 | c & 0xFFFFFF; }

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
