package de.rueckdisplay.app;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Display;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Gemeinsame Helfer: Einstellungen, Protokoll, Rückdisplay finden. Als Application steht damit auch die Sprache fest, bevor etwas zu sehen ist. */
public final class App extends Application {
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final StringBuilder LOG = new StringBuilder();
    static Runnable logListener;

    @Override public void onCreate() { super.onCreate(); Lang.use(prefs(this).getString("lang", "")); }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("s", Context.MODE_PRIVATE); }
    static int rotation(Context c) { return prefs(c).getInt("rot", 0); }
    static boolean fill(Context c) { return prefs(c).getBoolean("fill", true); }
    static boolean lit(Context c) { return prefs(c).getBoolean("lit", false); }
    static boolean avoidCamera(Context c) { return prefs(c).getBoolean("cut", false); }
    static boolean clock(Context c) { return prefs(c).getBoolean("clock", true); }
    static boolean aod(Context c) { return prefs(c).getBoolean("aod", true); }
    static boolean auto(Context c) { return prefs(c).getBoolean("auto", true); }
    static boolean music(Context c) { return prefs(c).getBoolean("music", true); }
    static boolean live(Context c) { return prefs(c).getBoolean("live", true); }
    static boolean messages(Context c) { return prefs(c).getBoolean("messages", true); }
    static boolean messageText(Context c) { return prefs(c).getBoolean("messagetext", false); }

    static void log(final String s) {
        MAIN.post(new Runnable() { public void run() {
            LOG.append(new SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(new Date())).append("  ").append(s).append('\n');
            if (LOG.length() > 12000) LOG.delete(0, LOG.length() - 9000);
            if (logListener != null) logListener.run();
        }});
    }
    static String logText() { return LOG.toString(); }
    static void clearLog() { LOG.setLength(0); if (logListener != null) logListener.run(); }

    static String describe(Display d) {
        DisplayMetrics m = new DisplayMetrics();
        d.getRealMetrics(m);
        return "Display " + d.getDisplayId() + " (" + m.widthPixels + "x" + m.heightPixels + ", Status " + d.getState() + ")";
    }

    /** Das Rückdisplay: ein kleines, nicht privates Zweitdisplay. */
    static Display rear(Context c) {
        DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
        Display fallback = null;
        for (Display d : dm.getDisplays()) {
            if (d.getDisplayId() == Display.DEFAULT_DISPLAY || (d.getFlags() & Display.FLAG_PRIVATE) != 0) continue;
            DisplayMetrics m = new DisplayMetrics();
            d.getRealMetrics(m);
            int a = Math.max(m.widthPixels, m.heightPixels), b = Math.min(m.widthPixels, m.heightPixels);
            if (a >= 880 && a <= 1000 && b >= 550 && b <= 620) return d;
            if (d.getDisplayId() == 1) fallback = d;
        }
        return fallback;
    }

}
