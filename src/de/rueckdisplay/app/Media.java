package de.rueckdisplay.app;

import java.util.Locale;

/** Erkennt, was in einer Datei steckt, und liest Angaben aus HTML-Szenen. Ohne Android, damit testbar. */
final class Media {
    static final String VIDEO = "video", IMAGE = "image", WEB = "web", EXTRA = "";

    static String ext(String name) {
        int d = name.lastIndexOf('.');
        return d < 0 ? "" : name.substring(d + 1).toLowerCase(Locale.ROOT);
    }

    /** Aus dem Dateinamen: Szene (video, image, web), Beiwerk für HTML ("") oder unbrauchbar (null). */
    static String kind(String name, String mime) {
        String e = " " + ext(name) + " ", m = mime == null ? "" : mime;
        if (" html htm ".contains(e)) return WEB;
        if (" mp4 m4v mov webm mkv 3gp 3gpp avi ts ".contains(e)) return VIDEO;
        if (" jpg jpeg png gif webp avif heic heif bmp ".contains(e)) return IMAGE;
        if (" css js mjs json svg woff woff2 ttf otf mp3 ogg wav m4a glb txt ".contains(e)) return EXTRA;
        return m.startsWith("video/") ? VIDEO : m.startsWith("image/") ? IMAGE : m.contains("html") ? WEB : null;
    }

    /** Aus den ersten Bytes die passende Endung. Namen und Typangaben von Galerien stimmen nicht immer. */
    static String sniff(byte[] b, String name, String mime) {
        String s = "";
        for (int i = 0; i < b.length && i < 64; i++) s += (char) (b[i] & 255);
        if (s.startsWith("\u00ff\u00d8\u00ff")) return "jpg";
        if (s.startsWith("\u0089PNG")) return "png";
        if (s.startsWith("GIF8")) return "gif";
        if (s.startsWith("RIFF") && s.length() > 11) return s.startsWith("WEBP", 8) ? "webp" : "avi";
        if (s.startsWith("\u001a\u0045\u00df\u00a3")) return "webm";
        if (s.length() > 11 && s.startsWith("ftyp", 4)) {
            String brand = s.substring(8, 12);
            return " heic heix hevc heim heis mif1 msf1 ".contains(" " + brand + " ") ? "heic" : brand.startsWith("avi") ? "avif" : "mp4";
        }
        String t = s.trim().toLowerCase(Locale.ROOT), k = kind(name, mime);
        if (WEB.equals(k) || t.startsWith("<!doctype") || t.startsWith("<html")) return "html";
        if (VIDEO.equals(k)) return " webm mkv avi ts ".contains(" " + ext(name) + " ") ? ext(name) : "mp4";
        if (IMAGE.equals(k)) return ext(name).isEmpty() ? "jpg" : ext(name);
        return null;
    }

    static String title(String path) {
        String n = path.substring(path.lastIndexOf('/') + 1);
        int d = n.lastIndexOf('.');
        return (d > 0 ? n.substring(0, d) : n).replace('_', ' ').trim();
    }

    /** Titel einer HTML-Szene, sonst "". */
    static String htmlTitle(String html) {
        String low = html.toLowerCase(Locale.ROOT);
        int a = low.indexOf("<title>"), b = a < 0 ? -1 : low.indexOf("</title>", a);
        if (b < 0 || b - a > 90) return "";
        return html.substring(a + 7, b).replace("&amp;", "&").trim();
    }

    /** Inhalt von meta name="...", zum Beispiel uhr (oben, unten) oder vorschau (Bild als data-Adresse). */
    static String meta(String html, String name) {
        int a = html.indexOf("name=\"" + name + "\"");
        if (a < 0) return "";
        int b = html.indexOf("content=\"", a), c = b < 0 ? -1 : html.indexOf('"', b + 9);
        return c < 0 || b - a > 60 ? "" : html.substring(b + 9, c);
    }

    private Media() {}
}
