package de.rueckdisplay.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Ein Hauptscreen zur Auswahl: mitgeliefert oder eine eigene Datei. */
final class Scene {
    final String id, kind, file; // kind: builtin, video, image, web
    private final String title, en; // en: englischer Name, nur bei den mitgelieferten
    final boolean clockTop, noClock, folder; // folder: kommt aus dem eigenen Ordner

    private Scene(String id, String kind, String title, String file) { this(id, kind, title, null, file, false, false, false); }
    private Scene(String id, String kind, String title, String en, String file, boolean clockTop, boolean noClock, boolean folder) {
        this.id = id; this.kind = kind; this.title = title; this.en = en; this.file = file; this.clockTop = clockTop; this.noClock = noClock; this.folder = folder;
    }
    private static Scene made(String id, String de, String en, boolean clockTop) { return new Scene(id, "builtin", de, en, "s_" + id + ".html", clockTop, false, false); }
    static final String FOLDER = "dir:"; // so beginnen die Kennungen aus dem eigenen Ordner
    static Scene fromFolder(String path, String kind, String title, String file, boolean top, boolean noClock) {
        return new Scene(FOLDER + path, kind, title, null, file, top, noClock, true);
    }

    private static final Scene[] BUILT_IN = {
        made("fuchs", "Fuchs", "Fox", true),
        made("quallen", "Quallen", "Jellyfish", false),
        made("sterne", "Sternenflug", "Star flight", false),
        made("meteore", "Sternschnuppen", "Shooting stars", false),
        made("galaxie", "Galaxie", "Galaxy", false),
        made("seide", "Seidenband", "Silk ribbon", false),
        made("nordlicht", "Nordlicht", "Northern lights", false),
        made("schnee", "Winternacht", "Winter night", true),
        made("feuerwerk", "Feuerwerk", "Fireworks", false),
        made("wal", "Himmelswal", "Sky whale", false),
        made("neon", "Neonfahrt", "Neon drive", false),
        made("gluehwurm", "Zauberwald", "Enchanted forest", false),
    };

    String title() { return en == null ? title : Lang.of(title, en); }
    boolean own() { return !kind.equals("builtin"); }
    File media(Context c) { return new File(c.getFilesDir(), file); }
    private File picture(Context c) { return folder ? Folder.picture(c, id.substring(FOLDER.length())) : new File(c.getFilesDir(), id + ".jpg"); }

    static List<Scene> all(Context c) {
        List<Scene> l = owned(c); // Eigenes zuerst
        l.addAll(Folder.scenes(c));
        for (Scene s : BUILT_IN) l.add(s);
        return l;
    }

    static Scene current(Context c) {
        String id = App.prefs(c).getString("scene", "fuchs");
        for (Scene s : all(c)) if (s.id.equals(id) && (!s.own() || s.media(c).isFile())) return s;
        return BUILT_IN[0];
    }

    /** Der Hauptscreen mit dieser Kennung, sonst der gewählte. */
    static Scene find(Context c, String id) {
        for (Scene s : all(c)) if (s.id.equals(id)) return s;
        return current(c);
    }

    static void select(Context c, Scene s) {
        App.prefs(c).edit().putString("scene", s.id).apply();
        App.log("Hauptscreen: " + s.title);
    }

    static synchronized Scene add(Context c, String id, String kind, String title, String file) { // läuft im Hintergrund, während vorn vielleicht gerade etwas entfernt wird
        Scene s = new Scene(id, kind, title, file);
        List<Scene> l = owned(c);
        l.add(s);
        save(c, l);
        return s;
    }

    static synchronized void remove(Context c, Scene gone) {
        List<Scene> l = new ArrayList<Scene>();
        for (Scene s : owned(c)) if (!s.id.equals(gone.id)) l.add(s);
        save(c, l);
        gone.media(c).delete();
        gone.picture(c).delete();
        Look.forget(c, gone.id);
    }

    private static List<Scene> owned(Context c) {
        List<Scene> l = new ArrayList<Scene>();
        try {
            JSONArray a = new JSONArray(App.prefs(c).getString("own", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                l.add(new Scene(o.getString("id"), o.getString("kind"), o.getString("title"), o.getString("file")));
            }
        } catch (Exception e) { App.log("Eigene Dateien: " + e); }
        return l;
    }

    private static void save(Context c, List<Scene> l) {
        JSONArray a = new JSONArray();
        try {
            for (Scene s : l) a.put(new JSONObject().put("id", s.id).put("kind", s.kind).put("title", s.title).put("file", s.file));
            App.prefs(c).edit().putString("own", a.toString()).commit();
        } catch (Exception e) { App.log("Eigene Dateien speichern: " + e); }
    }

    /** Übernimmt die Auswahl aus Version 1.0 bis 1.3. */
    static synchronized void migrate(Context c) {
        SharedPreferences p = App.prefs(c);
        // Videos aus Version 1.0 bis 1.7 liegen ohne richtige Endung da. Damit tut sich der Browser schwer.
        List<Scene> l = owned(c), fixed = new ArrayList<Scene>();
        boolean any = false;
        for (Scene s : l) {
            File to = new File(c.getFilesDir(), s.id + ".mp4");
            if (s.kind.equals("video") && Media.kind(s.file, null) == null && s.media(c).renameTo(to)) { fixed.add(new Scene(s.id, s.kind, s.title, to.getName())); any = true; }
            else fixed.add(s);
        }
        if (any) save(c, fixed);
        if (p.contains("launcher") || p.contains("setup")) { // Reste aus Versionen bis 1.11, einmal aufräumen
            new File(c.getExternalFilesDir(null), "thema.zip").delete();
            p.edit().remove("launcher").remove("setup").apply();
        }
        if (p.contains("scene") || !p.contains("kind")) return;
        String kind = p.getString("kind", "demo"), file = p.getString("file", "");
        String id = "quallen";
        if (!kind.equals("demo") && !file.isEmpty() && new File(c.getFilesDir(), file).isFile()) {
            id = "own" + System.currentTimeMillis();
            Scene s = add(c, id, kind, plain(p.getString("name", Lang.of("Eigene Datei", "Own file"))), file);
            s.makePicture(c);
        }
        p.edit().putString("scene", id).remove("kind").remove("file").remove("name").apply();
    }

    static String plain(String name) { int d = name.lastIndexOf('.'); return d > 0 ? name.substring(0, d) : name; }

    void makePicture(Context c) { Pictures.make(kind, media(c), picture(c)); }

    Bitmap preview(Context c) {
        try {
            if (own()) return BitmapFactory.decodeFile(picture(c).getPath());
            InputStream in = c.getAssets().open("p_" + id + ".jpg");
            try { return BitmapFactory.decodeStream(in); } finally { in.close(); }
        } catch (Exception e) { return null; }
    }
}
