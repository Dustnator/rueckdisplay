package de.rueckdisplay.app;

import java.io.File;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Farben: passend zum Hintergrund, Vorschläge aus dem Bild, der Schein ums Handy. Dazu die Liste der Schriften. */
public class InkTest {
    static int bad;
    static void check(String s, boolean ok) { if (!ok) bad++; System.out.println((ok ? "ok      " : "FEHLER  ") + s); }
    static int[] all(int c) { int[] p = new int[200]; java.util.Arrays.fill(p, c); return p; }
    static int[] half(int a, int b) { int[] p = all(a); for (int i = 0; i < 100; i++) p[i * 2] = b; return p; }
    static int[] parts(int... cn) { int n = 0, k = 0; for (int i = 1; i < cn.length; i += 2) n += cn[i]; int[] p = new int[n]; for (int i = 0; i < cn.length; i += 2) for (int j = 0; j < cn[i + 1]; j++) p[k++] = cn[i]; return p; }
    static double read(int ink, int back) { return Ink.contrast(Ink.glow(ink), Ink.glow(back)); }
    static int r(int c) { return c >> 16 & 255; }
    static int g(int c) { return c >> 8 & 255; }
    static int b(int c) { return c & 255; }

    public static void main(String[] a) {
        int n = 0, low = 0, jumps = 0;
        for (int r = 0; r < 256; r += 15) for (int g = 0; g < 256; g += 15) for (int b = 0; b < 256; b += 15) {
            int back = 0xFF000000 | r << 16 | g << 8 | b, ink = Ink.from(all(back), Ink.WHITE), again = Ink.from(all(back), ink);
            n++;
            if (read(ink, back) < 3 || read(again, back) < 3) low++;
            if (Ink.dark(ink) != Ink.dark(again)) jumps++;
        }
        check("Auf jeder Farbe lesbar, mindestens 3:1 (" + low + " von " + n + " darunter)", low == 0);
        check("und beim zweiten Blick dieselbe Entscheidung (" + jumps + ")", jumps == 0);

        check("Schwarz: weiße Schrift", Ink.from(all(0xFF000000), Ink.WHITE) == Ink.WHITE);
        int snow = Ink.from(all(0xFFFFFFFF), Ink.WHITE);
        check("Schnee: dunkle Schrift, eher blau als braun " + Integer.toHexString(snow), Ink.dark(snow) && b(snow) >= r(snow));
        int night = Ink.from(all(0xFF0A1850), Ink.WHITE), wine = Ink.from(all(0xFF50101C), Ink.WHITE), forest = Ink.from(all(0xFF0E3A18), Ink.WHITE);
        check("Nachtblau: bläulich", b(night) > r(night) && !Ink.dark(night));
        check("Weinrot: rötlich", r(wine) > b(wine) && r(wine) > g(wine));
        check("Wald: grünlich", g(forest) > r(forest) && g(forest) > b(forest));
        check("aber immer nur ein Hauch (" + (255 - g(night)) + ", " + (255 - g(wine)) + ", " + (255 - r(forest)) + ")", r(night) > 140 && g(wine) > 140 && r(forest) > 140);
        check("Helles Wiesengrün: dunkle Schrift", Ink.dark(Ink.from(all(0xFF50F060), Ink.WHITE)));
        check("Schwarze Bäume vor hellem Himmel: bleibt hell", !Ink.dark(Ink.from(half(0xFF050505, 0xFFD8ECFF), Ink.WHITE)));
        check("Rot und Türkis halb und halb: ohne Farbstich", Ink.far(Ink.from(half(0xFF602020, 0xFF206060), Ink.WHITE), Ink.WHITE) < 12);
        check("Nichts zu sehen: Farbe bleibt", Ink.from(new int[0], 0xFF123456) == 0xFF123456);

        // An der Grenze zwischen hell und dunkel darf ein flackerndes Bild die Schrift nicht umspringen lassen
        int worst = 0;
        for (int mid = 100; mid < 200; mid++) {
            Random z = new Random(mid);
            int ink = Ink.WHITE, turns = 0;
            for (int i = 0; i < 200; i++) {
                int v = mid + z.nextInt(13) - 6, next = Ink.from(all(0xFF000000 | v << 16 | v << 8 | v), ink);
                if (Ink.dark(next) != Ink.dark(ink)) turns++;
                ink = next;
            }
            worst = Math.max(worst, turns);
        }
        check("Flackerndes Bild: springt höchstens einmal um (" + worst + ")", worst <= 1);

        check("Mischen: Anfang, Mitte, Ende", Ink.mix(0xFF000000, 0xFFFFFFFF, 0) == 0xFF000000 && Ink.mix(0xFF000000, 0xFFFFFFFF, .5f) == 0xFF808080 && Ink.mix(0x80112233, 0xFFFFFFFF, 1) == 0xFFFFFFFF);
        check("Durchsichtigkeit", Ink.fade(0xFF123456, .5f) == 0x80123456);
        check("Neonschein: kräftig in derselben Farbe", r(Ink.vivid(0xFFFFB0B0)) == 255 && g(Ink.vivid(0xFFFFB0B0)) < 90 && Ink.vivid(Ink.WHITE) != Ink.WHITE);

        int[] sea = Ink.palette(parts(0xFF0A1440, 700, 0xFFC02030, 60, 0xFF808080, 200), 6);
        check("Farben aus dem Bild: Blau zuerst, dann das Rot, Grau zählt nicht (" + sea.length + ")", sea.length == 2 && b(sea[0]) > r(sea[0]) && r(sea[1]) > b(sea[1]));
        check("hell genug zum Lesen auf Schwarz", read(sea[0], 0xFF000000) > 4.5 && read(sea[1], 0xFF000000) > 4.5);
        check("Graues Bild: kein Vorschlag", Ink.palette(parts(0xFF000000, 50, 0xFF777777, 50, 0xFFFFFFFF, 50), 6).length == 0);
        int[] rainbow = new int[720];
        for (int i = 0; i < 720; i++) rainbow[i] = java.awt.Color.HSBtoRGB(i / 720f, 1, 1);
        int[] six = Ink.palette(rainbow, 6);
        int near = 255;
        for (int i = 0; i < six.length; i++) for (int k = 0; k < i; k++) near = Math.min(near, Ink.far(six[i], six[k]));
        check("Regenbogen: sechs, die sich gut unterscheiden (" + near + ")", six.length == 6 && near > 40);

        int deep = Ink.shine(all(0xFF0A1850)), glare = Ink.shine(all(0xFFFFFFFF)), dawn = Ink.shine(parts(0xFF101010, 150, 0xFFFF7030, 50));
        check("Schein ums Handy: bläulich, rötlich", b(deep) > r(deep) && r(dawn) > b(dawn));
        check("nie grell (" + r(glare) + "), bei Schwarz keiner", Math.max(r(glare), Math.max(r(dawn), b(deep))) < 140 && (Ink.shine(all(0xFF000000)) & 0xFFFFFF) == 0);

        Set<String> ids = new HashSet<String>();
        String gone = "";
        for (Look.Style s : Look.STYLES) {
            ids.add(s.id);
            for (String f : new String[]{s.time, s.date}) if (f != null && !new File("assets/schriften/" + f + ".ttf").isFile()) gone += " " + f;
        }
        check(ids.size() + " Schriften, jede Datei da" + gone, ids.size() == Look.STYLES.length && gone.isEmpty());
        check("Unbekannte Schrift: die feine", Look.style(null, "gibtsnicht").id.equals("fein"));
        Look odd = new Look(true, Look.STYLES[0], Look.AUTO, 7, 9, 9);
        check("Unsinnige Werte: kein Absturz", odd.scale() == Look.SIZES[2] && odd.pattern() != null && !odd.top(true));
        if (bad > 0) System.exit(1);
    }
}
