package de.rueckdisplay.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Welcher Hinweis gerade zu sehen ist. Anrufe, Timer und Navigation bleiben, solange es sie gibt. Nachrichten
 * erscheinen kurz, und wenn das Display dunkel war, beim nächsten Einschalten. Ohne Android, damit testbar.
 */
final class Deck {
    static final long PEEK_MS = 8000;
    private static final long WAITING = -1;
    private static final int MAX = 20;
    private final Map<String, Notice> all = new LinkedHashMap<String, Notice>(); // Neues hinten
    private final Set<String> hidden = new LinkedHashSet<String>(); // weggetippt
    private final List<Runnable> watchers = new ArrayList<Runnable>(); // hinten und in der Vorschau
    private final Set<Runnable> seeing = new LinkedHashSet<Runnable>(); // davon gerade eingeschaltet und nicht verdeckt

    /** Schaut niemand zu, wird auch nichts gemerkt. */
    boolean watched() { return !watchers.isEmpty(); }
    void watch(Runnable r) { watchers.add(r); }
    void leave(Runnable r) {
        watchers.remove(r);
        seeing.remove(r);
        if (watchers.isEmpty()) { all.clear(); hidden.clear(); }
    }
    /** Bei den Mitteilungen hat sich etwas getan, das kein Hinweis ist. */
    void poke() { changed(); }
    private void changed() { for (Runnable r : new ArrayList<Runnable>(watchers)) r.run(); }

    /** true: Das ist neu und nicht nur eine Aktualisierung. */
    boolean post(Notice n, long now) {
        if (!watched()) return false;
        if (n.kind == Notice.NONE) { gone(n.key); return false; }
        Notice old = all.remove(n.key);
        boolean fresh = old == null || old.kind != n.kind;
        if (n.kind == Notice.MESSAGE) {
            if (n.same(old)) n.until = old.until;
            else { fresh = true; hidden.remove(n.key); n.until = seeing.isEmpty() ? WAITING : now + PEEK_MS; }
        }
        all.put(n.key, n);
        if (all.size() > MAX) for (Iterator<Notice> i = all.values().iterator(); i.hasNext();) if (i.next().kind == Notice.MESSAGE) { i.remove(); break; }
        changed();
        return fresh;
    }

    void gone(String key) {
        hidden.remove(key);
        if (all.remove(key) != null) changed();
    }

    void hide(String key) { if (hidden.add(key)) changed(); }

    /** Display geht an oder aus. Was im Dunkeln kam, wird beim Einschalten kurz gezeigt. */
    void lit(Runnable who, boolean on, long now) {
        if (on && seeing.isEmpty()) for (Notice n : all.values()) if (n.until == WAITING) n.until = now + PEEK_MS;
        if (on) seeing.add(who); else seeing.remove(who);
    }

    /** Der Hinweis, der jetzt zu sehen ist, oder null. */
    Notice top(long now) {
        Notice best = null;
        int rank = 0;
        for (Notice n : all.values()) {
            if (hidden.contains(n.key) || (n.kind == Notice.MESSAGE && n.until <= now)) continue;
            if (n.kind >= rank) { best = n; rank = n.kind; }
        }
        return best;
    }

    /** In so vielen Millisekunden verschwindet eine Nachricht von selbst, -1: nichts steht an. */
    long next(long now) {
        long t = -1;
        for (Notice n : all.values()) if (n.until > now && (t < 0 || n.until - now < t)) t = n.until - now;
        return t;
    }

    /** Fürs gedimmte Display, Neuestes zuerst. Nichts, was sich ständig ändert: Jedes neue Bild kostet dort Strom. */
    List<String> lines(int max, String endFormat) {
        List<String> l = new ArrayList<String>();
        List<Notice> back = new ArrayList<Notice>(all.values());
        Collections.reverse(back);
        for (int kind : new int[]{Notice.CALL, Notice.MESSAGE, Notice.TIMER}) for (Notice n : back) {
            if (n.kind != kind || hidden.contains(n.key) || l.size() >= max) continue;
            if (kind == Notice.CALL) l.add(Lang.of("Anruf: ", "Call: ") + n.title);
            else if (kind == Notice.MESSAGE) l.add(n.title.equals(n.app) ? n.app : n.app + ": " + n.title);
            else if (n.down && n.when > 0) l.add(Lang.of("Timer bis ", "Timer until ") + new java.text.SimpleDateFormat(endFormat, Lang.locale()).format(new java.util.Date(n.when)));
        }
        return l;
    }
}
