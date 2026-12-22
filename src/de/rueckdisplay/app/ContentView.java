package de.rueckdisplay.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;

/** Zeigt einen Hauptscreen: Video, Bild/GIF oder HTML-Animation in Schleife, gedreht, mit Uhr darüber. */
final class ContentView extends ViewGroup implements TextureView.SurfaceTextureListener {
    private final int rot = App.rotation(getContext());
    private final boolean fill = App.fill(getContext());
    private final Scene scene;
    private final FrameLayout stage;
    private WebView web;
    private TextureView tex;
    private MediaPlayer player;
    private boolean prepared, playing = true;
    private ClockView clock, night;
    private TextView note;
    private int frames;

    ContentView(Context c, Scene s) {
        super(c);
        scene = s;
        setBackgroundColor(Color.BLACK);
        stage = new FrameLayout(c);
        addView(stage);
        String kind = s.kind;
        File f = s.media(c);
        if (kind.equals("video") && App.prefs(c).getBoolean("player", false)) startPlayer();
        else openPage(c, kind, f);
        if (App.clock(c) && !s.noClock) {
            clock = new ClockView(c, s.clockTop, rot, App.avoidCamera(c), false, true);
            stage.addView(clock, new FrameLayout.LayoutParams(-1, -1));
        }
    }

    /** Animationen, Bilder und Videos laufen als Webseite. */
    private void openPage(Context c, String kind, File f) {
        web = new WebView(c);
        web.setBackgroundColor(Color.BLACK);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.getSettings().setUseWideViewPort(true);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        // Wichtig: ohne MATCH_PARENT rechnet WebView mit Seitenhöhe 0 und bleibt schwarz.
        stage.addView(web, new FrameLayout.LayoutParams(-1, -1));
        web.setHapticFeedbackEnabled(false); // langes Drücken öffnet die Auswahl, kein Menü der Webseite
        web.setOnLongClickListener(new OnLongClickListener() { public boolean onLongClick(View v) { return true; }});
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                final String t = m.message();
                if (t.startsWith(Pages.GOOD)) App.log("Video läuft: " + t.substring(Pages.GOOD.length()));
                else if (t.startsWith(Pages.BAD)) post(new Runnable() { public void run() { second(t.substring(Pages.BAD.length())); }});
                else App.log("Animation: " + t + " (Zeile " + m.lineNumber() + ")");
                return true;
            }
            /** Sonst zeigt Android bis zum ersten Bild ein graues Symbol. */
            @Override public Bitmap getDefaultVideoPoster() { return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888); }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(final WebView v, String url) {
                v.postDelayed(new Runnable() { public void run() {
                    if (web == null) return;
                    v.evaluateJavascript("innerWidth+'x'+innerHeight", new ValueCallback<String>() {
                        @Override public void onReceiveValue(String r) {
                            App.log("Animation geladen, Fläche " + r + ", Ansicht " + v.getWidth() + "x" + v.getHeight());
                        }
                    });
                }}, 600);
            }
            @Override public void onReceivedError(WebView v, int code, String d, String url) { App.log("Ladefehler: " + d); }
        });
        if (kind.equals("image") || kind.equals("video"))
            web.loadDataWithBaseURL("file://" + Pages.encode(f.getParent()) + "/", kind.equals("image") ? Pages.image(f.getName(), fill) : Pages.video(f.getName(), fill), "text/html", "utf-8", null);
        else web.loadUrl(kind.equals("builtin") ? "file:///android_asset/" + scene.file : "file://" + Pages.encode(f.getPath()));
    }

    /** Der Browser spielt das Video nicht: mit Androids eigenem Player versuchen. */
    private void second(String why) {
        if (web == null || tex != null) return;
        App.log("Video im Browser: " + why + ". Versuche den zweiten Weg");
        stage.removeView(web);
        web.destroy();
        web = null;
        startPlayer();
    }
    private void startPlayer() {
        tex = new TextureView(getContext());
        tex.setSurfaceTextureListener(this);
        stage.addView(tex, 0, new FrameLayout.LayoutParams(-1, -1));
        postDelayed(noPicture, 8000);
    }
    private final Runnable noPicture = new Runnable() { public void run() {
        if (tex == null) return;
        if (!playing) { postDelayed(this, 4000); return; }
        failed("keine Bilder");
    }};
    /** Beide Wege gingen nicht: sagen statt schwarz bleiben. */
    private void failed(String why) {
        removeCallbacks(noPicture);
        App.log("Video lässt sich nicht abspielen (" + why + "): " + scene.file);
        if (note != null) return;
        note = new TextView(getContext());
        note.setText("Dieses Video kann das Handy hier nicht abspielen.\nGrund: " + why);
        note.setTextColor(Color.WHITE);
        note.setTextSize(15);
        note.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
        p.leftMargin = getWidth() * 3 / 10;
        stage.addView(note, p);
    }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        boolean swap = rot % 180 != 0;
        stage.measure(MeasureSpec.makeMeasureSpec(swap ? h : w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(swap ? w : h, MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        View v = stage;
        int cw = v.getMeasuredWidth(), ch = v.getMeasuredHeight();
        int x = (r - l - cw) / 2, y = (b - t - ch) / 2;
        v.layout(x, y, x + cw, y + ch);
        v.setPivotX(cw / 2f);
        v.setPivotY(ch / 2f);
        v.setRotation(rot);
        fit();
    }

    private void fit() {
        if (tex == null || player == null || !prepared) return;
        float vw = player.getVideoWidth(), vh = player.getVideoHeight(), w = tex.getWidth(), h = tex.getHeight();
        if (vw == 0 || vh == 0 || w == 0 || h == 0) return;
        float s = fill ? Math.max(w / vw, h / vh) : Math.min(w / vw, h / vh);
        Matrix m = new Matrix();
        m.setScale(vw * s / w, vh * s / h, w / 2, h / 2);
        tex.setTransform(m);
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        try {
            player = new MediaPlayer();
            player.setDataSource(scene.media(getContext()).getPath());
            player.setSurface(new Surface(st));
            player.setLooping(true);
            player.setVolume(0, 0);
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { public void onPrepared(MediaPlayer p) {
                prepared = true;
                fit();
                App.log("Video bereit, " + p.getVideoWidth() + "x" + p.getVideoHeight());
                if (playing) p.start();
            }});
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() { public boolean onError(MediaPlayer p, int a, int b) {
                failed("Player " + a + "/" + b);
                return true;
            }});
            player.prepareAsync();
        } catch (Exception e) { failed(e.toString()); }
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { fit(); }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) {
        if (++frames == 3) { removeCallbacks(noPicture); App.log("Video läuft mit Androids Player"); }
    }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { releasePlayer(); return true; }

    private void releasePlayer() {
        if (player != null) player.release();
        player = null;
        prepared = false;
    }

    void play(boolean on) {
        playing = on;
        if (web != null) {
            boolean film = scene.kind.equals("video");
            if (on) { web.onResume(); if (film) web.evaluateJavascript("window.run&&run(1)", null); }
            else { if (film) web.evaluateJavascript("window.run&&run(0)", null); web.onPause(); }
        }
        if (player != null && prepared) { if (on) player.start(); else player.pause(); }
    }

    /** Das Display ist gedimmt: Schwarz mit grauer Uhr über alles legen. Beim Einschalten wieder weg. */
    void dim(boolean on) {
        if (on && night == null) {
            night = new ClockView(getContext(), scene.clockTop, rot, App.avoidCamera(getContext()), true, App.aod(getContext()));
            stage.addView(night, new FrameLayout.LayoutParams(-1, -1));
        } else if (!on && night != null) {
            stage.removeView(night);
            night = null;
        }
        refreshClock();
    }
    void refreshClock() {
        if (clock != null) clock.refresh();
        if (night != null) night.refresh();
    }

    void close() {
        removeCallbacks(noPicture);
        releasePlayer();
        if (web != null) { stage.removeView(web); web.destroy(); web = null; }
        else { stage.removeAllViews(); tex = null; }
    }
}
