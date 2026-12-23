package de.rueckdisplay.app;
import java.util.*;
public class DimTest {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "ok      " : "FEHLER  ") + n); if (!ok) bad++; }
    /** Nachbau: Im Tiefschlaf (4) kommt kein Bild an, nur solange push die Sperre hält (dann Zustand 3). */
    static class Panel implements Dimmer.Screen {
        final Dimmer d = new Dimmer(this); int state = 2, minute = 0, shownMinute = 0, pushes; boolean dim, shownDim, alarm; List<String> log = new ArrayList<>();
        void draw() { if (state == 2 || state == 3) { shownMinute = minute; shownDim = dim; } }
        void set(int s) { state = s; d.changed(s); if (s == 2) draw(); }
        public void dim(boolean on) { dim = on; draw(); }
        public void push() { pushes++; if (state == 1) return; int back = state; if (back == 4) set(3); draw(); if (back == 4) set(4); }
        public void redraw() { draw(); }
        public void alarm(boolean on) { alarm = on; }
        public void log(String s) { log.add(s); }
        void pass(int min) { for (int i = 0; i < min; i++) { minute++; if (alarm) d.minute(); if (state == 2) draw(); } }
    }
    public static void main(String[] a) {
        Panel p = new Panel(); p.d.started(true); p.pass(3);
        check("An: Animation, kein Wecker", !p.dim && !p.alarm && p.pushes == 0);
        p.set(4); check("Gedimmt (direkt Tiefschlaf): schwarz mit Uhr ist angekommen", p.shownDim && p.shownMinute == p.minute && p.alarm);
        boolean right = true; for (int i = 0; i < 180; i++) { p.pass(1); right &= p.shownMinute == p.minute && p.shownDim; }
        check("3 Stunden gedimmt: Uhr stimmt jede Minute", right);
        int n = p.pushes; for (int i = 0; i < 50; i++) { p.set(3); p.set(4); }
        check("Wechsel der Helligkeit löst keine Schleife aus", p.pushes == n);
        n = p.pushes; p.d.fresh(); check("Neuer Titel: genau ein neues Bild", p.pushes == n + 1);
        p.set(1); n = p.pushes; p.d.fresh(); p.pass(60); check("Ganz aus: kein Wecker, kein Zeichnen", !p.alarm && p.pushes == n);
        p.set(3); check("Aus, dann gedimmt: aktuelle Zeit", p.shownMinute == p.minute && p.alarm);
        p.set(2); check("Wieder an: Animation und aktuelle Zeit", !p.shownDim && p.shownMinute == p.minute && !p.alarm);
        p.set(3); p.d.started(false); check("Verdeckt (Kamera, Xiaomi): kein Wecker", !p.alarm);
        p.pass(30); p.d.started(true); check("Wieder vorn und gedimmt: aktuelle Zeit", p.shownMinute == p.minute && p.alarm);
        p = new Panel(); p.set(3); p.d.started(true); check("Im Dunkeln geöffnet: gleich gedimmt", p.shownDim && p.alarm); p.set(2); check("dann eingeschaltet: Animation", !p.shownDim);
        p.set(4); p.state = 2; p.d.touched(2); check("Einschalten kommt verspätet an: Berührung zeigt gleich die Animation", !p.dim && !p.alarm); p.set(4); check("danach wird wieder normal gedimmt", p.dim && p.alarm);
        p.d.touched(4); check("Falsche Meldung: Berührung holt die Animation zurück", !p.dim && !p.alarm); p.set(3); p.d.touched(3); p.set(4); p.set(3); check("und beim zweiten Mal für immer", !p.dim && !p.alarm);
        System.out.println(bad == 0 ? "ALLES OK" : bad + " FEHLER");
    }
}
