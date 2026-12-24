package de.rueckdisplay.app;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/** Übernimmt eine ausgewählte Datei als Hauptscreen. Was sie ist, entscheiden die ersten Bytes, denn Namen und Typangaben stimmen nicht immer. */
final class FileImport {
    interface Progress { void at(String s); }

    /** Läuft im Hintergrund. Der Text eines Fehlers ist für den Bildschirm gedacht. */
    static Scene run(Context c, Uri uri, Progress p) throws Exception {
        String name = Lang.of("Datei", "File"), id = "own" + System.currentTimeMillis();
        long size = -1, done = 0, told = 0;
        File dir = c.getFilesDir(), part = new File(dir, id + ".teil");
        try {
            Cursor q = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null);
            if (q != null) {
                if (q.moveToFirst()) { if (q.getString(0) != null) name = q.getString(0); if (!q.isNull(1)) size = q.getLong(1); }
                q.close();
            }
            if (size > 0 && dir.getUsableSpace() < size + 200L * 1024 * 1024) throw new Exception(name + Lang.of(": Dafür ist zu wenig Speicher frei.", ": Not enough free storage."));
            String mime = c.getContentResolver().getType(uri);
            InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception(name + Lang.of(": Die Datei lässt sich nicht öffnen.", ": The file can't be opened."));
            byte[] head = new byte[0], buf = new byte[262144];
            OutputStream os = new FileOutputStream(part);
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (head.length == 0) head = Arrays.copyOf(buf, Math.min(n, 64));
                    os.write(buf, 0, n);
                    done += n;
                    if (done - told > 8000000) { told = done; p.at(name + ": " + (size > 0 ? done * 100 / size + " %" : done / 1000000 + " MB")); }
                }
            } finally { in.close(); os.close(); }
            if (done == 0) throw new Exception(name + Lang.of(": Die Datei ist leer.", ": The file is empty."));
            String ext = Media.sniff(head, name, mime);
            if (ext == null) throw new Exception(name + Lang.of(": Dieses Format kenne ich nicht (", ": I don't know this format (") + mime + ").");
            String kind = Media.kind("x." + ext, null);
            File out = new File(dir, id + "." + (ext.equals("heic") ? "jpg" : ext));
            if (ext.equals("heic")) Pictures.toJpeg(part, out);
            else if (!part.renameTo(out)) throw new Exception(name + Lang.of(": Speichern ging nicht.", ": Saving didn't work."));
            Scene s = Scene.add(c, id, kind, Media.title(name), out.getName());
            s.makePicture(c);
            App.log("Hinzugefügt: " + name + " (" + ext + ", " + mime + ", " + done / 1024 + " KB)");
            return s;
        } finally { part.delete(); }
    }

    private FileImport() {}
}
