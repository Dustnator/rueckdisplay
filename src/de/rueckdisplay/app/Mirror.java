package de.rueckdisplay.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Entscheidet, welche Dateien aus dem gewählten Ordner übernommen werden und welche Szenen daraus entstehen. Ohne Android. */
final class Mirror {
    static final int MAX_SCENES = 60, MAX_EXTRAS = 400;

    static final class Entry {
        final String path, mime, doc; // path relativ zum Ordner, doc: Kennung beim Dateianbieter
        final long size, modified;
        Entry(String path, String mime, String doc, long size, long modified) { this.path = path; this.mime = mime; this.doc = doc; this.size = size; this.modified = modified; }
        String stamp() { return size + ":" + modified; }
        boolean top() { return path.indexOf('/') < 0; }
        String kind() { return Media.kind(path, mime); }
    }
    static final class Item {
        final String path, kind, title, picture; // picture: gleichnamiges Bild als Vorschau oder ""
        Item(String path, String kind, String title, String picture) { this.path = path; this.kind = kind; this.title = title; this.picture = picture; }
    }

    final List<Entry> files = new ArrayList<Entry>(); // zu übernehmen
    final List<Item> scenes = new ArrayList<Item>();
    int left; // so viele Szenen waren zu viel

    Mirror(List<Entry> all) {
        Set<String> rooms = new HashSet<String>(), names = new HashSet<String>();
        for (Entry e : all) {
            String low = e.path.toLowerCase(java.util.Locale.ROOT);
            if (!e.top() && low.indexOf('/') == low.lastIndexOf('/') && low.endsWith("/index.html")) rooms.add(e.path.substring(0, e.path.indexOf('/')));
            if (e.top() && !Media.IMAGE.equals(e.kind()) && (Media.WEB.equals(e.kind()) || Media.VIDEO.equals(e.kind()))) names.add(base(e.path));
        }
        List<Entry> main = new ArrayList<Entry>(), extra = new ArrayList<Entry>();
        for (Entry e : all) {
            String k = e.kind();
            if (k == null || !safe(e.path)) continue;
            if (!e.top()) { // Unterordner zählen nur, wenn sie eine index.html haben
                String room = e.path.substring(0, e.path.indexOf('/'));
                if (!rooms.contains(room)) { extra.add(e); continue; }
                if (e.path.equalsIgnoreCase(room + "/index.html")) main.add(e); else extra.add(e);
            } else if (k.equals(Media.EXTRA) || (k.equals(Media.IMAGE) && names.contains(base(e.path)))) extra.add(e);
            else main.add(e);
        }
        Collections.sort(main, new Comparator<Entry>() { public int compare(Entry a, Entry b) { return a.modified < b.modified ? 1 : a.modified > b.modified ? -1 : 0; }}); // neueste zuerst
        left = Math.max(0, main.size() - MAX_SCENES);
        boolean web = false;
        for (Entry e : main.subList(0, main.size() - left)) {
            files.add(e);
            web |= e.kind().equals(Media.WEB);
            String picture = "", room = e.top() ? "" : e.path.substring(0, e.path.indexOf('/'));
            if (e.top()) for (Entry p : extra) if (p.top() && Media.IMAGE.equals(p.kind()) && base(p.path).equals(base(e.path))) picture = p.path;
            scenes.add(new Item(e.path, e.kind(), e.top() ? Media.title(e.path) : room, picture));
        }
        int n = 0;
        for (Entry e : extra) if ((web || Media.IMAGE.equals(e.kind())) && (web || e.top()) && n++ < MAX_EXTRAS) files.add(e); // Beiwerk nur für HTML
        Collections.sort(scenes, new Comparator<Item>() { public int compare(Item a, Item b) { return a.title.compareToIgnoreCase(b.title); }});
    }

    private static String base(String path) { return Media.title(path).toLowerCase(java.util.Locale.ROOT); }

    /** Nichts, was aus dem eigenen Speicherbereich hinausführen könnte. */
    static boolean safe(String path) {
        if (path.isEmpty() || path.startsWith("/") || path.indexOf('\\') >= 0 || path.indexOf('\0') >= 0) return false;
        for (String s : path.split("/", -1)) if (s.isEmpty() || s.startsWith(".")) return false;
        return true;
    }
}
