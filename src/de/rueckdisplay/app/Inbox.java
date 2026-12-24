package de.rueckdisplay.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Android erlaubt fremde Musik nur Apps mit Zugriff auf Mitteilungen, daher dieser Dienst. Er liefert auch die
 * Hinweise auf Anrufe, Timer und Nachrichten. Gespeichert oder verschickt wird davon nichts.
 */
public class Inbox extends NotificationListenerService {
    static final Deck DECK = new Deck();
    private static Inbox instance;
    private final Map<String, Bitmap> icons = new HashMap<String, Bitmap>();
    private static final Map<String, String> PLAYERS = new HashMap<String, String>(); // Medien-Mitteilungen: Kennung und App
    private static final Set<String> SEEN = new HashSet<String>(); // Apps, die so eine Mitteilung schon einmal hatten

    private static Boolean built;
    /** Die Fassung für GitHub kommt ohne diesen Dienst aus, sonst blockiert Google Play Protect dort die Installation. */
    static boolean built(Context c) {
        if (built == null) try { built = c.getPackageManager().getServiceInfo(new ComponentName(c, Inbox.class), 0) != null; }
        catch (PackageManager.NameNotFoundException e) { built = false; }
        return built;
    }

    static boolean allowed(Context c) {
        if (!built(c)) return false;
        ComponentName me = new ComponentName(c, Inbox.class);
        try {
            return (Boolean) NotificationManager.class.getMethod("isNotificationListenerAccessGranted", ComponentName.class)
                    .invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), me);
        } catch (Throwable t) {
            String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
            return s != null && s.contains(me.flattenToString());
        }
    }

    /** Ab jetzt schaut jemand zu: Laufendes einlesen. Nachrichten von vorher erscheinen nicht noch einmal. */
    static void open(Context c, Runnable watcher) {
        DECK.watch(watcher);
        if (instance != null) { instance.readAll(); return; } // auch beim Wechsel: Die Einstellungen können sich geändert haben
        try { NotificationListenerService.class.getMethod("requestRebind", ComponentName.class).invoke(null, new ComponentName(c, Inbox.class)); }
        catch (Throwable t) { App.log("Hinweise: " + t); }
    }

    @Override public void onListenerConnected() { instance = this; if (DECK.watched()) readAll(); }
    public void onListenerDisconnected() { if (instance == this) instance = null; }
    @Override public void onDestroy() { if (instance == this) instance = null; super.onDestroy(); }
    @Override public void onNotificationPosted(StatusBarNotification s, RankingMap r) { take(s, r, false); }
    @Override public void onNotificationRemoved(StatusBarNotification s) {
        if (s == null) return;
        DECK.gone(s.getKey());
        if (PLAYERS.remove(s.getKey()) != null) DECK.poke(); // Musik-App geschlossen oder ihre Mitteilung weggewischt
    }

    /** Hat diese Musik-App noch ihre Mitteilung in der Leiste? null: Hier war noch nie eine zu sehen, also unbekannt. */
    static Boolean player(String pkg) { return PLAYERS.containsValue(pkg) ? Boolean.TRUE : instance != null && SEEN.contains(pkg) ? Boolean.FALSE : null; }

    private void readAll() {
        try {
            RankingMap r = getCurrentRanking();
            StatusBarNotification[] l = getActiveNotifications();
            PLAYERS.clear();
            if (l != null) for (StatusBarNotification s : l) take(s, r, true);
            DECK.poke();
        } catch (Throwable t) { App.log("Hinweise lesen: " + t); }
    }

    private void take(StatusBarNotification s, RankingMap map, boolean old) {
        if (!DECK.watched() || s == null || s.getPackageName().equals(getPackageName())) return;
        try {
            Notification n = s.getNotification();
            Bundle x = n.extras;
            Ranking r = new Ranking();
            boolean ranked = map != null && map.getRanking(s.getKey(), r);
            boolean media = x.get("android.mediaSession") != null;
            if (media) { SEEN.add(s.getPackageName()); if (PLAYERS.put(s.getKey(), s.getPackageName()) == null && !old) DECK.poke(); }
            boolean clock = x.getBoolean("android.showChronometer"), live = x.getBoolean("android.requestPromotedOngoing") || (n.flags & 0x40000) != 0;
            int kind = Notice.kind(s.getPackageName(), n.category, x.getString("android.template"), n.flags,
                    media, clock, live, ranked ? importance(r) : 3);
            boolean message = kind == Notice.MESSAGE;
            if (message ? !App.messages(this) : !App.live(this)) kind = Notice.NONE;
            if (n.visibility == Notification.VISIBILITY_SECRET || (ranked && !r.matchesInterruptionFilter())) kind = Notice.NONE; // geheim oder "Nicht stören"
            if (kind == Notice.NONE) { DECK.gone(s.getKey()); return; }
            if (message && old) return;

            ApplicationInfo info = x.getParcelable("android.appInfo");
            String app = info != null ? Notice.clean(info.loadLabel(getPackageManager())) : label(this, s.getPackageName());
            String title = Notice.clean(x.getCharSequence("android.title")), text = Notice.clean(x.getCharSequence("android.text"));
            if (title.isEmpty() && text.isEmpty()) return;
            int print = (title + '\n' + text).hashCode();
            Bitmap picture = message && hideContent() ? null : picture(this, n.getLargeIcon()), icon = icon(s.getPackageName(), info);
            if (message) {
                String news = Lang.of("Neue Nachricht", "New message");
                if (hideContent()) { title = app; text = news; }
                else if (!App.messageText(this)) text = app.equals(title) ? news : app;
            }
            if (title.isEmpty()) title = app;
            Notice b = new Notice(s.getKey(), kind, app, title, text, clock ? n.when : 0, x.getBoolean("android.chronometerCountDown"), picture, icon);
            b.print = print;
            if (DECK.post(b, System.currentTimeMillis())) {
                App.log("Hinweis " + new String[]{"", "Live", "Navigation", "Timer", "Nachricht", "Anruf"}[kind] + " von " + s.getPackageName());
                if (kind == Notice.CALL && !old) KeeperService.ringing();
            }
        } catch (Throwable t) { App.log("Hinweis von " + s.getPackageName() + ": " + t); }
    }

    private static int importance(Ranking r) throws Exception { return (Integer) Ranking.class.getMethod("getImportance").invoke(r); }

    /** In den Einstellungen des Handys ist "Vertrauliche Inhalte auf dem Sperrbildschirm" ausgeschaltet. */
    private boolean hideContent() {
        try { return Settings.Secure.getInt(getContentResolver(), "lock_screen_allow_private_notifications", 1) == 0; }
        catch (Throwable t) { return false; }
    }

    static String label(Context c, String pkg) {
        PackageManager p = c.getPackageManager();
        try { return Notice.clean(p.getApplicationInfo(pkg, 0).loadLabel(p)); }
        catch (Exception e) { return ""; } // für diese App unsichtbar
    }

    /** Cover aus der Mitteilung der Musik-App, falls die Mediensitzung keins liefert. */
    static Bitmap cover(Context c, String pkg) {
        try {
            StatusBarNotification[] l = instance == null ? null : instance.getActiveNotifications();
            if (l != null) for (StatusBarNotification s : l)
                if (s.getPackageName().equals(pkg) && s.getNotification().extras.get("android.mediaSession") != null) return picture(c, s.getNotification().getLargeIcon());
        } catch (Throwable t) { App.log("Cover: " + t); }
        return null;
    }

    /** Navigation meldet sich jede Sekunde, da soll das Symbol nicht jedes Mal neu entstehen. */
    private Bitmap icon(String pkg, ApplicationInfo info) {
        if (info != null && !icons.containsKey(pkg)) {
            if (icons.size() > 20) icons.clear();
            icons.put(pkg, bitmap(info.loadIcon(getPackageManager())));
        }
        return icons.get(pkg);
    }

    private static Bitmap picture(Context c, Icon i) { return i == null ? null : bitmap(i.loadDrawable(c)); }

    private static Bitmap bitmap(Drawable d) {
        if (d == null) return null;
        int w = d.getIntrinsicWidth(), h = d.getIntrinsicHeight(), m = 200;
        if (w <= 0 || h <= 0) w = h = m;
        float k = Math.max(m / (float) w, m / (float) h);
        int x = Math.round((m - w * k) / 2), y = Math.round((m - h * k) / 2);
        Bitmap b = Bitmap.createBitmap(m, m, Bitmap.Config.ARGB_8888);
        d.setBounds(x, y, x + Math.round(w * k), y + Math.round(h * k));
        d.draw(new Canvas(b));
        return b;
    }

    /** Mittig zugeschnitten und klein genug, um es dauernd im Speicher zu halten. */
    static Bitmap square(Bitmap b) {
        if (b == null || b.getWidth() < 2 || b.getHeight() < 2) return null;
        if (b.getConfig() != Bitmap.Config.ARGB_8888) b = b.copy(Bitmap.Config.ARGB_8888, false); // sonst lassen sich manche nicht auslesen
        int m = Math.min(b.getWidth(), b.getHeight()), to = Math.min(m, 320);
        return Bitmap.createScaledBitmap(Bitmap.createBitmap(b, (b.getWidth() - m) / 2, (b.getHeight() - m) / 2, m, m), to, to, true);
    }
}
