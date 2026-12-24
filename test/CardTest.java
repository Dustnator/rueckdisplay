package de.rueckdisplay.app;
import java.util.*;
/** Karten: welche Mitteilung ein Hinweis wird, wie lange er steht und wo die Karten liegen. */
public class CardTest {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "ok      " : "FEHLER  ") + n); if (!ok) bad++; }
    static Notice note(String key, int kind, String title, String text, long when) { Notice n = new Notice(key, kind, "WhatsApp", title, "", when, when > 0, null, null); n.print = (title + text).hashCode(); return n; }
    static int kind(String pkg, String category, int flags, int importance) { return Notice.kind(pkg, category, null, flags, false, false, false, importance); }
    public static void main(String[] a) {
        Lang.use("de");
        check("Nachricht", kind("com.whatsapp", "msg", 0, 3) == Notice.MESSAGE && kind("com.shop", null, 0, 4) == Notice.MESSAGE);
        check("Stumm, Sammelzeile, dauerhaft, Werbung: nichts", kind("x", "msg", 0, 2) + kind("x", "msg", 512, 4) + kind("x", null, 2, 4) + kind("x", "service", 64, 4) + kind("x", "promo", 0, 4) == 0);
        check("Musik ist kein Hinweis", Notice.kind("com.spotify.music", "transport", "android.app.Notification$MediaStyle", 2, true, false, false, 3) == Notice.NONE);
        check("Anruf klingelt oder läuft", kind("com.dialer", "call", 2, 4) == Notice.CALL && Notice.kind("x", null, "android.app.Notification$CallStyle", 0, false, false, false, 4) == Notice.CALL);
        check("Verpasster Anruf ist eine Nachricht", kind("com.dialer", "call", 0, 3) == Notice.MESSAGE);
        check("Timer, auch stumm", kind("x", "alarm", 0, 2) == Notice.TIMER && Notice.kind("x", null, null, 2, false, true, false, 2) == Notice.TIMER && kind("com.android.deskclock", null, 2, 2) == Notice.TIMER);
        check("Navigation und Live-Mitteilung", kind("com.google.android.apps.maps", null, 2, 2) == Notice.ROUTE && Notice.kind("x", null, null, 2, false, false, true, 2) == Notice.LIVE);
        check("Zeiten", Notice.time(65000).equals("1:05") && Notice.time(3729000).equals("1:02:09") && Notice.time(-5).equals("0:00"));
        check("Fremder Text wird eine Zeile", Notice.clean(" a\n\tb\u00a0c\u200f ").equals("a b c") && Notice.clean(null).isEmpty() && Notice.clean(new String(new char[999]).replace('\0', 'x')).length() == 140);

        Deck d = new Deck(); final int[] changes = {0}; Runnable me = new Runnable() { public void run() { changes[0]++; } };
        d.post(note("m", Notice.MESSAGE, "Mama", "1", 0), 0); check("Schaut niemand zu, wird nichts gemerkt", d.lines(5, "HH:mm").isEmpty());
        d.watch(me); d.lit(me, true, 0); d.post(note("m", Notice.MESSAGE, "Mama", "1", 0), 0);
        check("Nachricht ist 8 Sekunden da", d.top(7999) != null && d.top(8001) == null && d.next(0) == 8000 && changes[0] == 1);
        check("Wiederholung ist nicht neu, zweite Nachricht schon", !d.post(note("m", Notice.MESSAGE, "Mama", "1", 0), 9000) && d.top(9001) == null && d.post(note("m", Notice.MESSAGE, "Mama", "2", 0), 9000) && d.top(9001) != null);
        d.lit(me, false, 20000); d.post(note("n", Notice.MESSAGE, "Papa", "1", 0), 20000); check("Im Dunkeln: wartet", d.top(20001) == null && d.lines(2, "HH:mm").equals(Arrays.asList("WhatsApp: Papa", "WhatsApp: Mama")));
        d.lit(me, true, 50000); check("und erscheint beim Einschalten", d.top(50001).title.equals("Papa"));
        d.post(note("t", Notice.TIMER, "Timer", "", 99000), 50000); d.post(note("c", Notice.CALL, "Chef", "", 0), 50000); check("Reihenfolge: Anruf, Nachricht, Timer", d.top(50001).key.equals("c")); d.gone("c"); check("  danach", d.top(50001).key.equals("n")); d.hide("n"); check("  weggetippt", d.top(50001).key.equals("t"));
        for (int i = 0; i < 500; i++) d.post(note("x" + i, Notice.MESSAGE, "Nr. " + i, "", 0), 60000); d.lit(me, false, 0); check("Sehr viele Nachrichten: begrenzt, Timer bleibt", d.lines(999, "HH:mm").size() <= 20 && d.lines(999, "HH:mm").toString().contains("Timer bis"));
        d.leave(me); check("Niemand mehr da: vergessen", d.lines(5, "HH:mm").isEmpty() && !d.watched());

        boolean in = true; float cam = 976 * Place.CAMERA;
        for (boolean top : new boolean[]{true, false}) for (int rot = 0; rot < 360; rot += 90) {
            boolean wide = rot % 180 == 0; int w = wide ? 976 : 596, h = wide ? 596 : 976; Place p = new Place(w, h, rot, false, top); float y0 = p.top(Place.BIG, 0), y1 = y0 + Place.BIG;
            in &= p.left >= (rot == 0 ? cam : 0) && p.right <= (rot == 180 ? w - cam : w) && y0 >= (rot == 270 ? cam : 0) && y1 <= (rot == 90 ? h - cam : h);
        }
        check("Große Karte liegt in jeder Drehung neben den Kameras", in);
        Place p = new Place(976, 596, 0, false, true); check("Uhr oben: Karten unten, der Hinweis darüber", p.low && p.top(124, 138) + 124 + Place.GAP == p.top(124, 0));

        Track t = new Track(); t.length = 200000; t.position = 50000; t.at = 1000; t.speed = 1; check("Stand läuft mit", t.now(11000) == 60000 && t.now(999000) == 200000 && t.part(51000) == .5f); t.speed = 0; check("Angehalten steht er", t.now(99000) == 50000);
        check("Musik zeigen: spielt mit Ton, auch lange", Track.show(3, true, 0, true) && Track.show(3, true, 0, null));
        check("Meldet 'spielt' oder 'lädt' ohne Ton: nur kurz", Track.show(3, false, 5000, true) && !Track.show(3, false, 15000, true) && !Track.show(6, false, 20000, null));
        check("Pause: eine Minute, geschlossene App gar nicht", Track.show(2, false, 59000, true) && Track.show(2, false, 59000, null) && !Track.show(2, false, 60000, true) && !Track.show(2, false, 100, false));
        check("Gestoppt oder Fehler: nie", !Track.show(0, false, 0, true) && !Track.show(1, false, 0, true) && !Track.show(7, false, 0, true));
        int max = 0; for (int c : new int[]{0xFFFFFFFF, 0xFFFFFF00, 0xFF00FF00, 0xFF000000, 0xFF336699}) { int v = Track.tint(new int[]{c, c}); max = Math.max(max, Math.max(v >> 16 & 255, Math.max(v >> 8 & 255, v & 255))); } check("Kartenfarbe bleibt dunkel genug für weiße Schrift (" + max + ")", max <= 96);
        check("Farbton bleibt erhalten", (Track.tint(new int[]{0xFFE04030}) >> 16 & 255) > 2 * (Track.tint(new int[]{0xFFE04030}) & 255));
        System.out.println(bad == 0 ? "ALLES OK" : bad + " FEHLER");
    }
}
