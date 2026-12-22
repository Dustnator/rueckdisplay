package de.rueckdisplay.app;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/** Der eigene Ordner: liest Videos, Bilder und HTML-Szenen daraus und hält eine Kopie in der App aktuell. */
final class Folder {
    interface Done { void done(boolean changed, String problem); }
    private static final String DIR = "ordner", PREV = "vorschau";
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static volatile boolean busy;
    private static long last = -100000;
    static volatile String progress = "";
    static Runnable onProgress;

    static boolean chosen(Context c) { return App.prefs(c).contains("folder"); }
    static String name(Context c) { return App.prefs(c).getString("folderName", "Ordner"); }

    static void choose(Context c, Uri tree) {
        c.getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        String id = DocumentsContract.getTreeDocumentId(tree), n = id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1);
        App.prefs(c).edit().putString("folder", tree.toString()).putString("folderName", n.isEmpty() ? "Ordner" : n).putString("dir", "{}").commit();
        App.log("Ordner gewählt: " + n);
        last = -100000;
    }

    static void forget(final Context c) {
        try { c.getContentResolver().releasePersistableUriPermission(Uri.parse(App.prefs(c).getString("folder", "")), Intent.FLAG_GRANT_READ_URI_PERMISSION); }
        catch (Exception ignored) {}
        App.prefs(c).edit().remove("folder").remove("folderName").remove("dir").commit();
        EXEC.execute(new Runnable() { public void run() { wipe(new File(c.getFilesDir(), DIR)); wipe(new File(c.getFilesDir(), PREV)); }});
        App.log("Ordner entfernt");
    }

    private static JSONObject index(Context c) {
        try { return new JSONObject(App.prefs(c).getString("dir", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static List<Scene> scenes(Context c) {
        List<Scene> l = new ArrayList<Scene>();
        JSONArray a = index(c).optJSONArray("scenes");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) l.add(Scene.fromFolder(o.optString("path"), o.optString("kind"), o.optString("title"), DIR + "/" + o.optString("file"), o.optBoolean("top"), o.optString("clock").equals("aus")));
        }
        return l;
    }

    static File picture(Context c, String path) { return new File(new File(c.getFilesDir(), PREV), Integer.toHexString(path.hashCode()) + "_" + path.length() + ".jpg"); }

    /** Liest den Ordner im Hintergrund neu ein. soon: nur, wenn das letzte Mal schon etwas her ist. */
    static void sync(Context context, boolean soon, final Done d) {
        final Context c = context.getApplicationContext();
        if (!chosen(c) || (soon && (busy || SystemClock.elapsedRealtime() - last < 8000))) return;
        busy = true;
        EXEC.execute(new Runnable() { public void run() {
            busy = true;
            boolean changed = false;
            String problem = null;
            try { changed = read(c); }
            catch (SecurityException e) { problem = "Kein Zugriff mehr auf den Ordner. Bitte wähle ihn noch einmal aus."; }
            catch (Throwable t) { problem = t.getMessage() != null ? t.getMessage() : t.toString(); }
            last = SystemClock.elapsedRealtime();
            busy = false;
            say("");
            if (problem != null) App.log("Ordner: " + problem);
            final boolean ch = changed;
            final String p = problem;
            App.MAIN.post(new Runnable() { public void run() { d.done(ch, p); }});
        }});
    }

    private static void say(String s) {
        progress = s;
        App.MAIN.post(new Runnable() { public void run() { if (onProgress != null) onProgress.run(); }});
    }

    private static void list(Context c, Uri tree, String doc, String prefix, int depth, List<Mirror.Entry> out) {
        Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, doc);
        Cursor q = c.getContentResolver().query(kids, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED}, null, null, null);
        if (q == null) throw new IllegalStateException("Der Ordner lässt sich nicht lesen. Bitte wähle ihn noch einmal aus.");
        try {
            while (q.moveToNext() && out.size() < 20000) {
                String id = q.getString(0), name = q.getString(1), mime = q.getString(2);
                if (id == null || name == null || name.startsWith(".")) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) { if (depth < 3) list(c, tree, id, prefix + name + "/", depth + 1, out); }
                else out.add(new Mirror.Entry(prefix + name, mime, id, q.isNull(3) ? -1 : q.getLong(3), q.isNull(4) ? 0 : q.getLong(4)));
            }
        } finally { q.close(); }
    }

    private static boolean read(Context c) throws Exception {
        Uri tree = Uri.parse(App.prefs(c).getString("folder", ""));
        say("Ordner wird gelesen ...");
        List<Mirror.Entry> all = new ArrayList<Mirror.Entry>();
        list(c, tree, DocumentsContract.getTreeDocumentId(tree), "", 0, all);
        Mirror m = new Mirror(all);
        File base = new File(c.getFilesDir(), DIR), prev = new File(c.getFilesDir(), PREV);
        base.mkdirs();
        prev.mkdirs();
        JSONObject old = index(c), stamps = old.optJSONObject("files"), now = new JSONObject();
        if (stamps == null) stamps = new JSONObject();
        Set<String> fresh = new HashSet<String>(), keep = new HashSet<String>(), failed = new HashSet<String>();
        int n = 0;
        for (Mirror.Entry e : m.files) {
            n++;
            File f = new File(base, e.path);
            if (!f.getCanonicalPath().startsWith(base.getCanonicalPath() + File.separator)) continue;
            keep.add(e.path);
            if (!f.isFile() || !e.stamp().equals(stamps.optString(e.path))) {
                say("Übernehme " + n + " von " + m.files.size() + ": " + e.path);
                if (e.size > 0 && base.getUsableSpace() < e.size + 500L * 1024 * 1024) { failed.add(e.path); App.log("Zu wenig Speicher für " + e.path); continue; }
                try { copy(c, DocumentsContract.buildDocumentUriUsingTree(tree, e.doc), f); fresh.add(e.path); }
                catch (IOException x) { failed.add(e.path); App.log("Nicht lesbar: " + e.path + " (" + x.getMessage() + ")"); continue; }
            }
            now.put(e.path, e.stamp());
        }
        JSONArray scenes = new JSONArray();
        for (Mirror.Item i : m.scenes) {
            if (failed.contains(i.path)) continue;
            File f = new File(base, i.path), pic = picture(c, i.path);
            String file = i.path, title = i.title, clock = "";
            if (i.kind.equals(Media.IMAGE) && " heic heif ".contains(" " + Media.ext(i.path) + " ")) { // zeigt der Browser nicht an
                file = i.path + ".jpg";
                if (fresh.contains(i.path) || !new File(base, file).isFile()) Pictures.toJpeg(f, new File(base, file));
                keep.add(file);
            }
            String html = i.kind.equals(Media.WEB) ? text(f, 600000) : "";
            if (!html.isEmpty()) {
                String t = Media.htmlTitle(html);
                if (!t.isEmpty()) title = t;
                clock = Media.meta(html, "uhr");
            }
            if (fresh.contains(i.path) || fresh.contains(i.picture) || !pic.isFile()) {
                String data = Media.meta(html, "vorschau");
                int at = data.indexOf("base64,");
                if (!i.picture.isEmpty() && new File(base, i.picture).isFile()) Pictures.make(Media.IMAGE, new File(base, i.picture), title, pic);
                else if (at > 0) write(pic, Base64.decode(data.substring(at + 7), Base64.DEFAULT));
                else Pictures.make(i.kind, new File(base, file), title, pic);
            }
            scenes.put(new JSONObject().put("path", i.path).put("kind", i.kind).put("title", title).put("file", file).put("top", clock.equals("oben")).put("clock", clock));
        }
        boolean gone = false;
        for (Iterator<String> it = stamps.keys(); it.hasNext();) { String k = it.next(); if (!keep.contains(k)) { gone = true; } }
        clean(base, "", keep);
        JSONObject next = new JSONObject().put("files", now).put("scenes", scenes).put("left", m.left);
        App.prefs(c).edit().putString("dir", next.toString()).commit();
        if (!fresh.isEmpty() || gone) App.log("Ordner eingelesen: " + scenes.length() + " Szenen, " + fresh.size() + " neu oder geändert" + (m.left > 0 ? ", " + m.left + " ältere weggelassen" : ""));
        return !fresh.isEmpty() || gone;
    }

    static int left(Context c) { return index(c).optInt("left"); }

    private static void copy(Context c, Uri from, File to) throws IOException {
        File dir = to.getParentFile(), part = new File(dir, to.getName() + ".teil");
        dir.mkdirs();
        InputStream in = c.getContentResolver().openInputStream(from);
        if (in == null) throw new IOException("leer");
        try {
            OutputStream out = new FileOutputStream(part);
            try {
                byte[] b = new byte[262144];
                int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
            } finally { out.close(); }
        } finally { in.close(); }
        to.delete();
        if (!part.renameTo(to)) throw new IOException("Umbenennen ging nicht");
    }

    private static String text(File f, int max) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        InputStream in = new FileInputStream(f);
        try {
            byte[] b = new byte[16384];
            int n;
            while (o.size() < max && (n = in.read(b)) > 0) o.write(b, 0, n);
        } finally { in.close(); }
        return o.toString("UTF-8");
    }
    private static void write(File f, byte[] b) throws IOException { OutputStream o = new FileOutputStream(f); try { o.write(b); } finally { o.close(); } }

    /** Löscht nur in der Kopie der App, was es im Ordner nicht mehr gibt. */
    private static void clean(File dir, String prefix, Set<String> keep) {
        File[] l = dir.listFiles();
        if (l == null) return;
        for (File f : l) {
            String p = prefix + f.getName();
            if (f.isDirectory()) { clean(f, p + "/", keep); f.delete(); } // löscht nur leere Ordner
            else if (!keep.contains(p)) f.delete();
        }
    }
    private static void wipe(File dir) { clean(dir, "", new HashSet<String>()); dir.delete(); }

    private Folder() {}
}
