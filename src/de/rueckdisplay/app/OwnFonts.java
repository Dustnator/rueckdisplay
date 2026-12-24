package de.rueckdisplay.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** Selbst hinzugefügte Schriften für die Uhr: TTF, OTF oder eine ZIP-Datei damit, wie es sie bei Google Fonts gibt. */
final class OwnFonts {
    static final String ID = "own:";
    private static final long MAX = 200L << 20; // so viel darf eine Auswahl ausgepackt höchstens groß sein

    /** Eine gefundene Schrift, noch nicht übernommen. */
    static final class Found {
        final String name;
        final Typeface face;
        final boolean letters; // sonst nur Ziffern: Das Datum steht dann in einer anderen
        private final File file;
        private Found(File file, FontFile x, String title) {
            String n = x.name.isEmpty() ? Scene.plain(title) : x.name;
            this.file = file; name = n.length() > 40 ? n.substring(0, 40) : n; letters = x.letters; face = Typeface.createFromFile(file);
        }
    }

    static List<Look.Style> list(Context c) {
        List<Look.Style> l = new ArrayList<Look.Style>();
        JSONArray a = read(App.prefs(c));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            File f = new File(dir(c), o.optString("file"));
            if (f.isFile()) l.add(new Look.Style(ID + o.optString("file"), o.optString("name"), o.optString("name"), f.getPath(),
                    o.optBoolean("letters") ? f.getPath() : "text", (float) o.optDouble("big", 1), (float) o.optDouble("small", 1), Look.PLAIN));
        }
        return l;
    }
    private static JSONArray read(SharedPreferences p) {
        try { return new JSONArray(p.getString("fonts", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    private static File dir(Context c) { return new File(c.getFilesDir(), "schriften"); }

    /** Sucht Schriften in der gewählten Datei. Läuft im Hintergrund. */
    static List<Found> look(Context c, Uri uri) throws Exception {
        clear(c);
        File box = new File(c.getCacheDir(), "schriften");
        box.mkdirs();
        String title = title(c, uri);
        File all = new File(box, "wahl");
        copy(open(c, uri), all, title);
        List<Found> l = new ArrayList<Found>();
        if (!zip(all)) {
            Found f = font(all, title);
            if (f == null) throw new Exception(title + Lang.of(": Das ist keine Schrift mit Ziffern. Es gehen TTF, OTF oder ZIP.", ": This is not a font with digits. TTF, OTF and ZIP work."));
            l.add(f);
            return l;
        }
        ZipInputStream z = new ZipInputStream(new FileInputStream(all));
        try {
            List<String> names = new ArrayList<String>();
            long room = MAX;
            for (ZipEntry e; l.size() < 60 && (e = z.getNextEntry()) != null;) {
                String n = e.getName().substring(e.getName().lastIndexOf('/') + 1);
                if (e.isDirectory() || n.startsWith(".") || !n.toLowerCase().matches(".*\\.(ttf|otf)")) continue;
                File one = new File(box, "wahl" + l.size());
                room -= store(z, one, n, room);
                Found f = font(one, n);
                if (f != null && !names.contains(f.name)) { names.add(f.name); l.add(f); } else one.delete();
            }
        } catch (IOException e) { // was bis dahin lesbar war, geht trotzdem
            if (l.isEmpty()) throw new Exception(title + Lang.of(": Die ZIP-Datei ist beschädigt.", ": The ZIP file is damaged."));
        } finally { z.close(); }
        if (l.isEmpty()) throw new Exception(title + Lang.of(": Darin ist keine passende Schrift.", ": There is no suitable font in it."));
        return l;
    }

    /** Übernimmt eine gefundene Schrift. Läuft im Hintergrund. Ergebnis: ihre Kennung. */
    static synchronized String add(Context c, Found f) throws Exception {
        for (Look.Style s : list(c)) if (s.name().equals(f.name) && new File(s.time).length() == f.file.length()) return s.id; // die gibt es schon
        String name = "s" + System.currentTimeMillis() + ".ttf";
        File to = new File(dir(c), name);
        dir(c).mkdirs();
        copy(new FileInputStream(f.file), to, f.name);
        float[] size = Fonts.balance(f.face);
        JSONArray a = read(App.prefs(c));
        a.put(new JSONObject().put("file", name).put("name", f.name).put("letters", f.letters).put("big", size[0]).put("small", size[1]));
        App.prefs(c).edit().putString("fonts", a.toString()).commit();
        App.log("Schrift hinzugefügt: " + f.name);
        return ID + name;
    }

    static synchronized void remove(Context c, String id) {
        JSONArray a = read(App.prefs(c)), left = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (!id.equals(ID + a.optJSONObject(i).optString("file"))) left.put(a.optJSONObject(i));
        App.prefs(c).edit().putString("fonts", left.toString()).commit();
        new File(dir(c), id.substring(ID.length())).delete();
    }

    /** Zwischenablage leeren. */
    static void clear(Context c) {
        File[] l = new File(c.getCacheDir(), "schriften").listFiles();
        if (l != null) for (File f : l) f.delete();
    }

    private static String title(Context c, Uri uri) {
        String s = null;
        Cursor q = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
        if (q != null) try { if (q.moveToFirst()) s = q.getString(0); } finally { q.close(); }
        return s == null ? Lang.of("Datei", "File") : s;
    }

    /** null: keine Schrift, oder eine, mit der sich keine Uhrzeit schreiben lässt. */
    private static Found font(File f, String title) throws IOException {
        FileInputStream in = new FileInputStream(f);
        try {
            FontFile x = FontFile.read(in.getChannel().map(FileChannel.MapMode.READ_ONLY, 0, f.length()));
            return x == null || !x.digits ? null : new Found(f, x, title);
        } catch (RuntimeException e) { return null; } // Android kann nichts damit anfangen
        finally { in.close(); }
    }
    private static boolean zip(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try { return in.read() == 'P' && in.read() == 'K'; } finally { in.close(); }
    }

    private static InputStream open(Context c, Uri uri) throws Exception {
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception(Lang.of("Die Datei lässt sich nicht öffnen.", "The file can't be opened."));
        return in;
    }
    private static void copy(InputStream in, File to, String title) throws Exception { try { store(in, to, title, MAX); } finally { in.close(); } }
    private static long store(InputStream in, File to, String title, long room) throws Exception {
        long size = 0;
        OutputStream out = new FileOutputStream(to);
        try {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; out.write(b, 0, n))
                if ((size += n) > room) throw new Exception(title + Lang.of(": Die Datei ist zu groß.", ": The file is too large."));
        } finally { out.close(); }
        return size;
    }

    private OwnFonts() {}
}
