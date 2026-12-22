package de.rueckdisplay.app;
import java.io.*;
public class Pick {
    static int bad;
    static void eq(String n, int a, int b) { System.out.println((a == b ? "ok      " : "FEHLER  ") + n + " " + a); if (a != b) bad++; }
    public static void main(String[] x) throws Exception {
        int s = 474, n = 8;
        eq("Ruhe auf 0", Picker.target(0, 0, s, n), 0);
        eq("Losgelassen kurz nach 1", Picker.target(s + 60, 0, s, n), 1);
        eq("Losgelassen knapp vor 2", Picker.target(2 * s - 100, 0, s, n), 2);
        eq("Kleiner Wisch vor", Picker.target(s + 40, 900, s, n), 2);
        eq("Kleiner Wisch zurück", Picker.target(2 * s - 40, -900, s, n), 1);
        eq("Kräftiger Wisch vor", Picker.target(s + 90, 8000, s, n), 4);
        eq("Sehr kräftig, 15 Karten", Picker.target(s, 20000, s, 15), 6);
        eq("Sehr kräftig zurück", Picker.target(9 * s, -20000, s, 15), 4);
        eq("Ende rechts", Picker.target(7 * s, 9000, s, n), 7);
        eq("Ende links", Picker.target(0, -3000, s, n), 0);
        // Wischregeln am Fenster: Auswahl zu mit hoch, Kamera nur ohne Auswahl
        eq("Seitlich", Rules.swipe(800, 300, 400, 320, 200, 976, 596), Rules.SIDE);
        eq("Hoch", Rules.swipe(700, 450, 710, 200, 200, 976, 596), Rules.OTHER);
        eq("Tippen", Rules.swipe(700, 450, 706, 452, 90, 976, 596), Rules.NONE);
        PrintWriter w = new PrintWriter(x[0] + "/cmd.sh"); w.println(Commands.setup("de.rueckdisplay.app")); w.println("echo ===="); w.println(Commands.restore(x[0] + "/slots")); w.println("echo ===="); w.println(Commands.look()); w.close();
        System.out.println(bad == 0 ? "ALLES OK" : bad + " FEHLER");
    }
}
