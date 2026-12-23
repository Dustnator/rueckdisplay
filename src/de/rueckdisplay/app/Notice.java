package de.rueckdisplay.app;

import android.graphics.Bitmap;

/** Ein Hinweis auf dem Rückdisplay und die Regel, welche Mitteilungen dazu werden. Ohne Android, damit testbar. */
final class Notice {
    static final int NONE = 0, LIVE = 1, ROUTE = 2, TIMER = 3, MESSAGE = 4, CALL = 5;
    private static final int ONGOING = 2, SERVICE = 64, SUMMARY = 512; // wie in android.app.Notification

    final String key, app, title, text;
    final int kind;
    final long when;            // Beginn oder Ende in Uhrzeit, 0: keine laufende Zeit
    final boolean down;         // zählt herunter
    final Bitmap picture, icon; // Kontaktbild oder Pfeil, dazu das App-Symbol. Beides darf fehlen
    int print;                  // Fingerabdruck des ganzen Textes, auch wenn er nicht gezeigt wird
    long until;                 // nur Nachrichten: so lange zu sehen

    Notice(String key, int kind, String app, String title, String text, long when, boolean down, Bitmap picture, Bitmap icon) {
        this.key = key; this.kind = kind; this.app = app; this.title = title; this.text = text;
        this.when = when; this.down = down; this.picture = picture; this.icon = icon;
    }

    boolean same(Notice o) { return o != null && kind == o.kind && print == o.print && title.equals(o.title) && text.equals(o.text); }

    /**
     * Anrufe, Timer, Navigation und Live-Mitteilungen bleiben stehen, normale Nachrichten erscheinen kurz.
     * Alles andere (Musik, stumme und dauerhafte Mitteilungen, Sammelzeilen) ist kein Hinweis.
     */
    static int kind(String pkg, String category, String style, int flags, boolean media, boolean clock, boolean live, int importance) {
        String c = category == null ? "" : category, s = style == null ? "" : style;
        if (media || s.contains("Media") || (flags & SUMMARY) != 0) return NONE;
        boolean stays = (flags & (ONGOING | SERVICE)) != 0;
        if (s.endsWith("CallStyle") || (c.equals("call") && stays)) return CALL; // ein verpasster Anruf ist eine Nachricht
        if (c.equals("alarm") || c.equals("stopwatch") || (stays && (clock || pkg.contains("clock")))) return TIMER;
        if (c.equals("navigation") || (stays && pkg.equals("com.google.android.apps.maps"))) return ROUTE;
        if (live || s.endsWith("ProgressStyle")) return LIVE;
        if (stays || importance < 3 || " transport service progress sys status err promo recommendation ".contains(" " + c + " ")) return NONE;
        return MESSAGE;
    }

    /** Laufende Zeit wie 4:05 oder 1:02:09. */
    static String time(long ms) {
        long s = Math.max(0, ms) / 1000, h = s / 3600, m = s / 60 % 60;
        String sec = (s % 60 < 10 ? ":0" : ":") + s % 60;
        return h > 0 ? h + (m < 10 ? ":0" : ":") + m + sec : m + sec;
    }
    /** Stand der laufenden Zeit, "" ohne. Ein abgelaufener Timer bleibt auf 0:00 stehen. */
    String clock(long now) { return when <= 0 ? "" : time(down ? when - now + 999 : now - when); }

    /** Text aus einer fremden App: eine Zeile, begrenzt lang. */
    static String clean(CharSequence s) {
        if (s == null) return "";
        String t = s.toString().replaceAll("[\\s\\u00a0\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069]+", " ").trim();
        return t.length() > 140 ? t.substring(0, 140) : t;
    }
}
