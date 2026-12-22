package de.rueckdisplay.app;
import java.io.*;
import java.util.*;
public class MediaTest {
    static int bad;
    static void eq(String n, Object a, Object b) { boolean ok = Objects.equals(a, b); System.out.println((ok ? "ok      " : "FEHLER  ") + n + (ok ? "" : ": " + a + " statt " + b)); if (!ok) bad++; }
    static byte[] b(String s) throws Exception { return s.getBytes("ISO-8859-1"); }
    static Mirror.Entry e(String p, long m) { return new Mirror.Entry(p, null, "id:" + p, 1000, m); }
    static String list(Mirror m) { StringBuilder s = new StringBuilder(); for (Mirror.Item i : m.scenes) s.append(i.title).append('=').append(i.kind).append(i.picture.isEmpty() ? "" : "+" + i.picture).append(' '); return s.toString().trim(); }
    public static void main(String[] a) throws Exception {
        eq("MP4 ohne Endung und Typ", Media.sniff(b("\0\0\0\u0020ftypisom"), "Datei", null), "mp4");
        eq("MOV von der Galerie", Media.sniff(b("\0\0\0\u0014ftypqt  "), "VID_1", "application/octet-stream"), "mp4");
        eq("HEIC", Media.sniff(b("\0\0\0\u0018ftypheic"), "IMG.jpg", "image/jpeg"), "heic");
        eq("WebM", Media.sniff(b("\u001a\u0045\u00df\u00a3...."), "x", null), "webm");
        eq("GIF", Media.sniff(b("GIF89a"), "x", null), "gif"); eq("WebP", Media.sniff(b("RIFF....WEBPVP8 "), "x", null), "webp"); eq("JPEG", Media.sniff(b("\u00ff\u00d8\u00ff\u00e0"), "x", null), "jpg");
        eq("HTML", Media.sniff(b("  <!DOCTYPE html>"), "Szene.txt", "text/plain"), "html"); eq("MKV nach Namen", Media.sniff(b("????????????"), "film.mkv", "video/x-matroska"), "mkv"); eq("PDF abgelehnt", Media.sniff(b("%PDF-1.7 ...."), "a.pdf", "application/pdf"), null);
        eq("Titel", Media.title("ordner/Meine_Szene v2.html"), "Meine Szene v2"); eq("HTML-Titel", Media.htmlTitle("<head><TITLE>Lava & Co</TITLE>"), "Lava & Co");
        eq("Uhr-Angabe", Media.meta("<meta name=\"uhr\" content=\"oben\">", "uhr"), "oben"); eq("fehlt", Media.meta("<p>uhr</p>", "uhr"), "");
        eq("Adresse", Pages.encode("Mein Ordner #1/Übung 50%.mp4"), "Mein%20Ordner%20%231/%c3%9cbung%2050%25.mp4");
        Mirror m = new Mirror(Arrays.asList(e("Lava.html", 5), e("Lava.jpg", 5), e("Hund.mp4", 9), e("Hund.png", 9), e("Bild.png", 3), e("notiz.pdf", 1), e("stil.css", 1), e("Aquarium/index.html", 4), e("Aquarium/fisch.png", 4), e("Aquarium/js/a.js", 4), e("Urlaub/strand.jpg", 2), e("tief/drin/index.html", 2), e(".versteckt.mp4", 1)));
        eq("Szenen aus dem Ordner", list(m), "Aquarium=web Bild=image Hund=video+Hund.png Lava=web+Lava.jpg");
        Set<String> f = new TreeSet<String>(); for (Mirror.Entry x : m.files) f.add(x.path);
        eq("Übernommene Dateien", f.toString(), "[Aquarium/fisch.png, Aquarium/index.html, Aquarium/js/a.js, Bild.png, Hund.mp4, Hund.png, Lava.html, Lava.jpg, Urlaub/strand.jpg, stil.css, tief/drin/index.html]");
        List<Mirror.Entry> many = new ArrayList<Mirror.Entry>(); for (int i = 0; i < 5000; i++) many.add(e("IMG" + i + ".jpg", i)); m = new Mirror(many);
        eq("Riesiger Fotoordner: nur 60", m.scenes.size() + "/" + m.files.size() + "/" + m.left, "60/60/4940"); boolean neu = true; for (Mirror.Item i : m.scenes) neu &= Integer.parseInt(i.path.replaceAll("\\D", "")) >= 4940; eq("und zwar die neuesten", neu, true);
        eq("Kein Ausbruch", Mirror.safe("../x.html") || Mirror.safe("a/../../x") || Mirror.safe("/x") || Mirror.safe("a//b"), false); eq("Normaler Pfad", Mirror.safe("a b/ü.html"), true);
        File d = new File(a[0], "Mein Ordner #1");
        for (String n : new String[]{"h264.mp4", "hoch kant.mp4", "h265.mp4", "vp9.webm", "kaputt.mp4", "alt.media", "nurton.mp4"}) try (Writer w = new OutputStreamWriter(new FileOutputStream(new File(d, n + ".html")), "UTF-8")) { w.write(Pages.video(n, true)); }
        try (Writer w = new OutputStreamWriter(new FileOutputStream(new File(d, "bild.html")), "UTF-8")) { w.write(Pages.image("Übung 50%.jpg", false)); }
        System.out.println(bad == 0 ? "ALLES OK" : bad + " FEHLER");
    }
}
