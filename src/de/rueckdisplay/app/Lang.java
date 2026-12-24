package de.rueckdisplay.app;

import java.util.Locale;

/**
 * Sprache der App: wie das Handy (Deutsch, sonst Englisch) oder oben rechts in der App fest gewählt.
 * Beide Fassungen stehen im Code nebeneinander: Lang.of("Stoppen", "Stop"). Das Protokoll bleibt deutsch.
 */
final class Lang {
    private static volatile String fixed = ""; // "de", "en" oder "": wie das Handy

    static void use(String s) { fixed = s.equals("de") || s.equals("en") ? s : ""; }
    private static boolean phone() { return Locale.getDefault().getLanguage().equals("de"); }
    static boolean german() { return fixed.isEmpty() ? phone() : fixed.equals("de"); }
    /** Was nach einer Wahl gespeichert wird. Spricht das Handy schon so, geht die App weiter mit ihm mit. */
    static String choice(boolean german) { return german == phone() ? "" : german ? "de" : "en"; }

    static String of(String de, String en) { return german() ? de : en; }
    /** Mehrere kurze Namen auf einmal, mit | getrennt. */
    static String[] list(String de, String en) { return of(de, en).split("\\|"); }

    /** Für Wochentag und Monat auf der Uhr. Ohne eigene Wahl genau wie das Handy, also auch auf Französisch. */
    static Locale locale() {
        Locale l = Locale.getDefault();
        return fixed.isEmpty() || l.getLanguage().equals(fixed) ? l : new Locale(fixed, l.getCountry());
    }

    private Lang() {}
}
