package de.rueckdisplay.app;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;

/** Eigene Schriften: Name und Zeichen werden aus der Datei gelesen, und kaputte Dateien richten nichts an. */
public class FontTest {
    static int bad;
    static void check(String s, boolean ok) { if (!ok) bad++; System.out.println((ok ? "ok " : "FEHLER ") + s); }
    static FontFile read(byte[] b) { return FontFile.read(ByteBuffer.wrap(b)); }
    static byte[] file(String name) throws Exception { return Files.readAllBytes(new File("assets/schriften/" + name + ".ttf").toPath()); }

    /** Dieselbe Schrift in einer Sammlung (TTC): Kopf davor, alle Tabellen entsprechend weiter hinten. */
    static byte[] collection(byte[] font) {
        ByteBuffer b = ByteBuffer.allocate(font.length + 16);
        b.putInt(0x74746366).putInt(0x00010000).putInt(1).putInt(16).put(font);
        for (int i = 0, n = b.getShort(20); i < n; i++) { int at = 16 + 12 + 16 * i + 8; b.putInt(at, b.getInt(at) + 16); }
        return b.array();
    }

    public static void main(String[] a) throws Exception {
        int n = 0;
        StringBuilder names = new StringBuilder(), wrong = new StringBuilder();
        for (Look.Style s : Look.STYLES) {
            if (s.time == null) continue;
            FontFile time = read(file(s.time)), date = read(file(s.date));
            n++;
            if (time == null || !time.digits || date == null || !date.letters || !date.digits) wrong.append(' ').append(s.id);
            else names.append(names.length() > 0 ? ", " : "").append(time.name);
        }
        check(n + " mitgelieferte Schriften erkannt" + wrong + ": " + names, wrong.length() == 0);

        byte[] inter = file("app-titel");
        FontFile f = read(inter), all = read(collection(inter));
        check("Name und Zeichen: " + (f == null ? null : f.name), f != null && f.name.equals("Rueckdisplay App Titel") && f.digits && f.letters);
        check("Sammlung (TTC): dasselbe", all != null && all.name.equals(f.name) && all.digits && all.letters);

        check("Leere Datei, Text, Bild: keine Schrift", read(new byte[0]) == null && read("Das ist nur ein langer Text und keine Schrift.".getBytes("UTF-8")) == null
                && read(Files.readAllBytes(new File("assets/p_wal.jpg").toPath())) == null);
        int cut = 0;
        for (int i = 0; i < inter.length; i += 97) if (read(Arrays.copyOf(inter, i)) != null) cut++;
        check("Abgeschnitten an jeder Stelle: kein Absturz (" + cut + " davon noch lesbar)", true);
        Random z = new Random(5);
        for (int i = 0; i < 20000; i++) {
            byte[] x = inter.clone();
            for (int k = 0; k < 6; k++) x[z.nextInt(k < 3 ? 600 : x.length)] = (byte) z.nextInt();
            read(x);
        }
        check("20000-mal zufällig beschädigt: kein Absturz, keine Endlosschleife", true);
        if (bad > 0) System.exit(1);
    }
}
