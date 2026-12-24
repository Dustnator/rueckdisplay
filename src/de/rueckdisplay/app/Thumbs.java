package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.LruCache;
import android.widget.ImageView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Vorschaubilder für die Auswahl. Sie werden im Hintergrund gelesen: Auf dem Hauptthread stockt sonst hinten die
 * Animation, sobald sich die Auswahl öffnet, und das umso länger, je mehr eigene Szenen es gibt.
 */
final class Thumbs {
    interface Done { void ready(Bitmap b); }
    private static final int KEEP = 8 << 20; // so viel bleibt im Speicher, wenn keine Auswahl offen ist
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final LruCache<String, Bitmap> DONE = new LruCache<String, Bitmap>(48 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static volatile int version;

    /** Setzt das Bild sofort oder, sobald es gelesen ist. */
    static void into(final ImageView v, Scene s) {
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        get(v.getContext(), s, new Done() { public void ready(Bitmap b) { v.setImageBitmap(b); }});
    }

    static void get(Context context, final Scene s, final Done d) {
        final String key = version + " " + s.id;
        Bitmap known = DONE.get(key);
        if (known != null) { d.ready(known); return; }
        final Context c = context.getApplicationContext();
        EXEC.execute(new Runnable() { public void run() {
            Bitmap b = DONE.get(key);
            if (b == null) b = s.preview(c);
            if (b == null) return;
            DONE.put(key, b);
            final Bitmap ready = b;
            App.MAIN.post(new Runnable() { public void run() { d.ready(ready); }});
        }});
    }

    /** Andere Bilder, die im Hintergrund zu lesen sind. */
    static void run(Runnable r) { EXEC.execute(r); }

    /** Im eigenen Ordner hat sich etwas geändert: Bilder neu lesen. */
    static void stale() { version++; DONE.evictAll(); }

    /** Auswahl geschlossen: nur die zuletzt gesehenen behalten. Hinten angestellt, damit nichts mehr nachkommt. */
    static void trim() { EXEC.execute(new Runnable() { public void run() { DONE.trimToSize(KEEP); }}); }

    private Thumbs() {}
}
