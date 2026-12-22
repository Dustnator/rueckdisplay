package de.rueckdisplay.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/** Vorschau auf dem Hauptdisplay im Format des Rückdisplays. */
public class PreviewActivity extends Activity {
    private ContentView view;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
    }
    private ViewGroup build() {
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(0xFF202024);
        view = new ContentView(this, Scene.current(this));
        int w = getResources().getDisplayMetrics().widthPixels;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, w * 596 / 976);
        p.gravity = android.view.Gravity.CENTER;
        f.addView(view, p);
        return f;
    }
    @Override protected void onStart() { super.onStart(); view.play(true); }
    @Override protected void onStop() { super.onStop(); view.play(false); }
    @Override protected void onDestroy() { super.onDestroy(); view.close(); }
}
