package de.rueckdisplay.app;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reine Regeln ohne Android: Wischgesten erkennen und "am stack list" lesen. */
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

    private static final Pattern ROOT = Pattern.compile("^RootTask id=\\d+ .*\\bdisplayId=(\\d+)\\b.*");
    private static final Pattern TASK = Pattern.compile("^\\s+taskId=\\d+: ([\\w.$]+/[\\w.$]+).*");

    /** Die Komponente der vordersten App auf einem Display, sonst "". */
    static String front(String out, int display) { return find(out, display, null, null); }

    /** Die Komponente einer App (Paket, Klassenname enthält word) auf einem Display, sonst "". */
    static String find(String out, int display, String pkg, String word) {
        boolean here = false;
        for (String line : out.split("\n")) {
            Matcher r = ROOT.matcher(line);
            if (r.matches()) { here = Integer.parseInt(r.group(1)) == display; continue; }
            Matcher t = here ? TASK.matcher(line) : null;
            if (t == null || !t.matches()) continue;
            String c = t.group(1);
            if (pkg == null) return c;
            if (c.startsWith(pkg + "/") && (word == null || c.toLowerCase().contains(word))) return c;
        }
        return "";
    }

    static String pkg(String component) { int i = component.indexOf('/'); return i < 0 ? component : component.substring(0, i); }

    /** Nur unverdächtige Komponentennamen dürfen in einen Befehl. */
    static boolean safe(String component) { return component != null && component.matches("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+"); }

    private Rules() {}
}
