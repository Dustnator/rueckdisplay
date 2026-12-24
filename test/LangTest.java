package de.rueckdisplay.app;

import java.lang.reflect.Field;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Sprache: geht mit dem Handy mit oder ist fest gewählt, und in beiden Sprachen fehlt nichts. */
public class LangTest {
    static int bad;
    static void check(String s, boolean ok) { if (!ok) bad++; System.out.println((ok ? "ok " : "FEHLER ") + s); }
    static void phone(String language, String country) { Locale.setDefault(new Locale(language, country)); }
    static String day() { return new SimpleDateFormat("EEEE", Lang.locale()).format(new Date(new GregorianCalendar(2026, 11, 23, 12, 0).getTimeInMillis())); }

    static void complete(String language) throws Exception {
        check(language + "alle Farben, Größen, Datumsformen und Lagen haben einen Namen", Look.inkNames().length == Look.INKS.length && Look.sizeNames().length == Look.SIZES.length
                && Look.dateNames().length == 4 && Look.posNames().length == 3);
        Set<String> styles = new HashSet<String>(), scenes = new HashSet<String>();
        for (Look.Style s : Look.STYLES) styles.add(s.name());
        check(language + styles.size() + " verschiedene Schriftnamen", styles.size() == Look.STYLES.length && !styles.contains(""));
        Field f = Scene.class.getDeclaredField("BUILT_IN");
        f.setAccessible(true);
        for (Scene s : (Scene[]) f.get(null)) {
            scenes.add(s.title());
            for (String file : new String[]{s.file, "p_" + s.id + ".jpg"}) if (!new java.io.File("assets/" + file).isFile()) check("Datei fehlt: " + file, false);
        }
        check(language + scenes.size() + " verschiedene Szenen, jede mit Seite und Bild", scenes.size() == 12 && !scenes.contains(""));
    }

    public static void main(String[] a) throws Exception {
        phone("de", "AT");
        Lang.use("");
        check("Deutsches Handy: deutsch", Lang.german() && Lang.of("ja", "yes").equals("ja") && day().equals("Mittwoch"));
        check("Region bleibt erhalten", Lang.locale().getCountry().equals("AT"));
        complete("Deutsch: ");
        check("Wahl Englisch wird gemerkt, Wahl Deutsch geht mit dem Handy mit", Lang.choice(false).equals("en") && Lang.choice(true).isEmpty());
        Lang.use(Lang.choice(false));
        check("Umgeschaltet: englisch, auch Wochentage", !Lang.german() && Lang.of("ja", "yes").equals("yes") && day().equals("Wednesday"));
        check("weiter mit der Region des Handys", Lang.locale().getCountry().equals("AT"));
        complete("Englisch: ");
        Lang.use(Lang.choice(true));
        check("Zurück auf Deutsch", Lang.german() && day().equals("Mittwoch"));

        phone("en", "US");
        Lang.use("");
        check("Englisches Handy: englisch", !Lang.german() && day().equals("Wednesday"));
        Lang.use(Lang.choice(true));
        check("dort fest auf Deutsch gestellt", Lang.german() && day().equals("Mittwoch"));
        phone("de", "DE");
        check("und das bleibt auch nach einem Wechsel des Handys so", Lang.german());

        phone("fr", "FR");
        Lang.use("");
        check("Französisches Handy: App englisch, Wochentag französisch", !Lang.german() && day().equals("mercredi"));
        Lang.use("de");
        check("dort auf Deutsch: beides deutsch", Lang.german() && day().equals("Mittwoch"));
        Lang.use("quatsch");
        check("Unbekannter Wert: wie das Handy", !Lang.german() && day().equals("mercredi"));

        Runnable me = new Runnable() { public void run() {} };
        Deck d = new Deck();
        d.watch(me);
        d.post(new Notice("c", Notice.CALL, "Telefon", "Mama", "", 0, false, null, null), 1000);
        d.post(new Notice("t", Notice.TIMER, "Uhr", "Tee", "", new GregorianCalendar(2026, 11, 23, 20, 26).getTimeInMillis(), true, null, null), 1000);
        Lang.use("de");
        check("Zeilen auf dem gedimmten Display: " + d.lines(2, "HH:mm"), d.lines(2, "HH:mm").toString().equals("[Anruf: Mama, Timer bis 20:26]"));
        Lang.use("en");
        check("auf Englisch: " + d.lines(2, "h:mm a"), d.lines(2, "h:mm a").toString().matches("\\[Call: Mama, Timer until 8:26.(PM|pm|p\\.m\\.)\\]"));
        if (bad > 0) System.exit(1);
    }
}
