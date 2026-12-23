package android.view;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;

/** Nur zum Übersetzen: Diese Klasse gibt es erst ab Android 8, gebaut wird gegen Android 6. Sie landet nicht in der APK. */
public final class PixelCopy {
    public static final int SUCCESS = 0;
    public interface OnPixelCopyFinishedListener { void onPixelCopyFinished(int result); }
    public static void request(Window source, Rect area, Bitmap dest, OnPixelCopyFinishedListener done, Handler thread) {}
}
