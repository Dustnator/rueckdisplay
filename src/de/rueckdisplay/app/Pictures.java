package de.rueckdisplay.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.media.ExifInterface;
import android.media.MediaMetadataRetriever;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Kleine Vorschaubilder für eigene Videos, Bilder und HTML-Dateien. */
final class Pictures {
    static final int W = 488, H = 298;

    static void make(String kind, File in, String title, File out) {
        Bitmap b = null;
        try {
            if (kind.equals("video")) {
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                try { r.setDataSource(in.getPath()); b = r.getFrameAtTime(1000000); if (b == null) b = r.getFrameAtTime(0); }
                finally { r.release(); }
            } else if (kind.equals("image")) b = photo(in, W, H);
        } catch (Throwable t) { App.log("Vorschaubild: " + t); }
        try {
            FileOutputStream o = new FileOutputStream(out);
            try { draw(b, title).compress(Bitmap.CompressFormat.JPEG, 86, o); } finally { o.close(); }
        } catch (IOException e) { App.log("Vorschaubild speichern: " + e); }
    }

    /** HEIC zeigt der Browser nicht an, also als JPEG ablegen. */
    static void toJpeg(File in, File out) throws IOException {
        Bitmap b = photo(in, 976, 596);
        if (b == null) throw new IOException(Lang.of("Dieses Bildformat kann ich nicht lesen", "I can't read this image format"));
        FileOutputStream o = new FileOutputStream(out);
        try { b.compress(Bitmap.CompressFormat.JPEG, 92, o); } finally { o.close(); }
    }

    private static Bitmap photo(File f, int W, int H) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int s = 1;
        while (o.outWidth / (s * 2) >= W && o.outHeight / (s * 2) >= H) s *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = s;
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
        if (b == null) return null;
        int turn = 0;
        try {
            int e = new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            turn = e == 3 ? 180 : e == 6 ? 90 : e == 8 ? 270 : 0;
        } catch (IOException ignored) {}
        if (turn == 0) return b;
        Matrix m = new Matrix();
        m.postRotate(turn);
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
    }

    /** Mittig zugeschnitten. Ohne Bild: Farbverlauf mit Namen. */
    private static Bitmap draw(Bitmap b, String name) {
        Bitmap p = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(p);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (b != null) {
            float s = Math.max(W / (float) b.getWidth(), H / (float) b.getHeight());
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate((W - b.getWidth() * s) / 2, (H - b.getHeight() * s) / 2);
            c.drawBitmap(b, m, paint);
        } else {
            paint.setShader(new LinearGradient(0, 0, W, H, 0xFF1B2470, 0xFF6A2FB5, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, H, paint);
            paint.setShader(null);
            paint.setColor(0xFFFFFFFF);
            paint.setTextSize(36);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(name.length() > 20 ? name.substring(0, 19) + "…" : name, W / 2f, H * .54f, paint);
        }
        return p;
    }

    private Pictures() {}
}
