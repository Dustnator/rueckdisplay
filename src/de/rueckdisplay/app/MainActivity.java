package de.rueckdisplay.app;

import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Die App auf dem großen Display: Hauptscreen auswählen, eigene Dateien hinzufügen, einrichten. */
public class MainActivity extends Page {
    private static final int PICK = 7, FOLDER = 8;
    static final String VERSION = "1.11";
    static Runnable onScene; // hinten wurde ein anderer Hauptscreen gewählt
    private boolean asked;   // gerade in den Einstellungen für den Zugriff auf Mitteilungen
    private LinearLayout gallery;
    private TextView status, log, busy, folderInfo, inboxInfo;
    private Button shizuku, setup, start, stop, rotate, old, folderPick, folderRead, folderOff, inbox;
    private boolean due; // Auffrischen steht schon an
    private final Runnable refresh = new Runnable() { public void run() { due = false; refresh(); }};
    /** Viele Meldungen kurz nacheinander ergeben ein einziges Auffrischen. Derselbe Thread zeichnet auch das Rückdisplay. */
    private final Runnable soon = new Runnable() { public void run() { if (due) return; due = true; App.MAIN.postDelayed(refresh, 120); }};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Scene.migrate(this);
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        sv.setBackgroundColor(BACK);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(32));
        sv.addView(root);
        title();
        status = text("", 15, 0xFFC9CEEB);
        shizuku = button("", BLUE, new Runnable() { public void run() { onShizuku(); }});
        setup = button(t("Dauerhaft einrichten", "Set up permanently"), BLUE, new Runnable() { public void run() { onSetup(); }});

        start = button("", PURPLE, new Runnable() { public void run() { show(); }});
        stop = button(t("Stoppen", "Stop"), CALM, new Runnable() { public void run() {
            startService(new Intent(MainActivity.this, KeeperService.class).setAction(KeeperService.STOP));
            App.MAIN.postDelayed(new Runnable() { public void run() { refresh(); }}, 500);
        }});

        boolean cards = Inbox.built(this);
        if (cards) {
            head(t("Musik und Hinweise", "Music and notices"));
            inboxInfo = text("", 14, 0xFFC9CEEB);
            inbox = button(t("Zugriff erlauben", "Allow access"), BLUE, new Runnable() { public void run() { onInbox(); }});
            check(t("Musik zeigen und steuern", "Show and control music"), "music", true);
            check(t("Anrufe, Timer und Navigation zeigen", "Show calls, timers and navigation"), "live", true);
            check(t("Neue Nachrichten kurz zeigen (App und Absender)", "Briefly show new messages (app and sender)"), "messages", true);
            check(t("Auch den Text der Nachrichten zeigen", "Also show the message text"), "messagetext", false);
        }

        head(t("Eigener Ordner", "Your own folder"));
        folderInfo = text("", 14, 0xFFC9CEEB);
        folderPick = button("", CALM, new Runnable() { public void run() { pickFolder(); }});
        folderRead = button(t("Neu einlesen", "Refresh"), CALM, new Runnable() { public void run() { readFolder(false); }});
        folderOff = button(t("Ordner entfernen", "Remove folder"), CALM, new Runnable() { public void run() { forgetFolder(); }});

        head(t("Hauptscreen wählen", "Choose a scene"));
        busy = text("", 14, 0xFFFFD27A);
        gallery = new LinearLayout(this);
        gallery.setOrientation(LinearLayout.VERTICAL);
        root.addView(gallery);
        text(t("Auf dem Rückdisplay:\n•  lange drücken: Hauptscreen wählen\n•  einmal tippen: jedes Mal eine andere Reaktion\n•  doppelt tippen: Display aus oder an\n•  seitlich wischen: Kamera\n"
                        + "•  nach oben wischen: Xiaomi-Anzeige mit allen Karten\n",
                "On the rear display:\n•  long press: choose a scene\n•  tap once: a different reaction every time\n•  double tap: display off or on\n•  swipe sideways: camera\n"
                        + "•  swipe up: Xiaomi's screen with all its cards\n")
                + (cards ? t("•  auf die Musikkarte tippen: große Steuerung\n", "•  tap the music card: large controls\n") : "")
                + t("Danach kommt dein Hauptscreen zurück, sobald das Rückdisplay dunkel wird. Ist es dunkel, erst doppelt darauf tippen.",
                "Your scene comes back as soon as the rear display goes dark. If it is dark, double tap it first."), 14, 0xFF9AA0CC);

        head(t("Uhr und Datum", "Clock and date"));
        button(t("Schrift, Farbe und Größe wählen", "Choose font, color and size"), PURPLE, new Runnable() { public void run() { startActivity(new Intent(MainActivity.this, ClockActivity.class)); }});

        head(t("Einstellungen", "Settings"));
        check(t("Rückdisplay anlassen (braucht mehr Akku)", "Keep the rear display on (uses more battery)"), "lit", false);
        check(t("Nach einem Neustart von selbst starten", "Start by itself after a reboot"), "auto", true);
        check(t("Bildschirm füllen (sonst mit Rand)", "Fill the screen (otherwise with borders)"), "fill", true);
        check(t("Kamerabereich aussparen", "Keep the camera area clear"), "cut", false);
        check(t("Videos mit anderem Player zeigen (falls sie schwarz bleiben)", "Use another video player (if videos stay black)"), "player", false);
        rotate = button("", CALM, new Runnable() { public void run() {
            App.prefs(MainActivity.this).edit().putInt("rot", (App.rotation(MainActivity.this) + 90) % 360).apply();
            changed();
        }});
        button(t("Vorschau auf diesem Display", "Preview on this display"), CALM, new Runnable() { public void run() { startActivity(new Intent(MainActivity.this, PreviewActivity.class)); }});
        old = button(t("KI-Hintergrund von Version 1.3 zurücksetzen", "Reset the AI wallpaper from version 1.3"), CALM, new Runnable() { public void run() { restore(); }});

        head(t("Protokoll", "Log"));
        button(t("Protokoll kopieren", "Copy log"), CALM, new Runnable() { public void run() { copyLog(); }});
        button(t("Protokoll leeren", "Clear log"), CALM, new Runnable() { public void run() {
            App.clearLog();
            refresh();
            Toast.makeText(MainActivity.this, t("Protokoll geleert", "Log cleared"), Toast.LENGTH_SHORT).show();
        }});
        log = text("", 12, 0xFF9AA0CC);
        log.setTypeface(Typeface.MONOSPACE);
        setContentView(sv);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        if (b == null) {
            Display r = App.rear(this);
            App.log("App-Version " + VERSION);
            App.log(r == null ? "Kein Rückdisplay gefunden" : "Rückdisplay: " + App.describe(r));
        }
    }

    /** Oben: der Name, rechts daneben die Sprache. */
    private void title() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setText("Rückdisplay"); name.setTextSize(28); name.setTextColor(Color.WHITE); name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setPadding(0, dp(4), 0, dp(6));
        l.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        for (final boolean german : new boolean[]{true, false}) {
            boolean now = Lang.german() == german;
            TextView v = new TextView(this);
            v.setText(german ? "DE" : "EN"); v.setTextSize(15); v.setTextColor(now ? Color.WHITE : 0xFFC9CEEB); v.setGravity(Gravity.CENTER);
            v.setBackground(plate(now ? BLUE : CALM, 12));
            v.setContentDescription((german ? "Deutsch" : "English") + (now ? t(", ausgewählt", ", selected") : ""));
            v.setOnClickListener(new View.OnClickListener() { public void onClick(View x) { if (Lang.german() != german) speak(german); }});
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(48), dp(48));
            p.leftMargin = dp(6);
            l.addView(v, p);
        }
        root.addView(l);
    }
    /** Sprache wechseln: Diese Seite entsteht neu, die Uhr hinten und die Mitteilung ziehen mit. */
    private void speak(boolean german) {
        String s = Lang.choice(german);
        App.prefs(this).edit().putString("lang", s).apply();
        Lang.use(s);
        App.log("Sprache: " + (german ? "Deutsch" : "Englisch"));
        RearActivity.restyle();
        KeeperService.relabel();
        recreate();
    }

    @Override void changed(String key) { if (!key.equals("auto")) changed(); }

    /** Zuerst das Feld für eigene Dateien, dann alle Hauptscreens als Karten in zwei Spalten. */
    private void fillGallery() {
        gallery.removeAllViews();
        int gap = dp(12), w = (getResources().getDisplayMetrics().widthPixels - dp(40) - gap) / 2;
        List<Scene> all = Scene.all(this);
        String now = Scene.current(this).id;
        LinearLayout row = null;
        for (int i = 0; i <= all.size(); i++) {
            final Scene s = i > 0 ? all.get(i - 1) : null;
            ImageView picture = s == null ? null : new ImageView(this);
            if (s != null) Thumbs.into(picture, s);
            LinearLayout card = Cards.card(this, picture, s == null ? t("Eigenes Video oder Bild", "Your own video or image") : s.title(),
                    s != null && s.id.equals(now), w, dp(14), dp(14), dp(3));
            card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (s == null) { pick(); return; }
                Scene.select(MainActivity.this, s);
                fillGallery();
                changed();
            }});
            if (s != null && s.own() && !s.folder) card.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { askRemove(s); return true; }});
            else if (s != null && s.folder) card.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) {
                say(s.title(), t("Diese Szene kommt aus deinem Ordner. Lösche oder verschiebe die Datei dort, dann verschwindet sie auch hier.",
                        "This scene comes from your folder. Delete or move the file there and it disappears here too."));
                return true;
            }});
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.topMargin = dp(10);
                gallery.addView(row, p);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            if (i % 2 == 1) p.leftMargin = gap;
            row.addView(card, p);
        }
    }

    private void askRemove(final Scene s) {
        new AlertDialog.Builder(this).setTitle(s.title()).setMessage(t("Aus der Auswahl entfernen? Deine Originaldatei bleibt erhalten.", "Remove it from the selection? Your original file is kept."))
                .setPositiveButton(t("Entfernen", "Remove"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    boolean active = Scene.current(MainActivity.this).id.equals(s.id);
                    Scene.remove(MainActivity.this, s);
                    fillGallery();
                    if (active) changed();
                }}).setNegativeButton(t("Abbrechen", "Cancel"), null).show();
    }

    @Override protected void onStop() { super.onStop(); Thumbs.trim(); }
    @Override protected void onResume() {
        super.onResume();
        Shell.stateListener = soon;
        App.logListener = soon;
        onScene = new Runnable() { public void run() { fillGallery(); }};
        Folder.onProgress = new Runnable() { public void run() { showBusy(Folder.progress); }};
        showBusy(Folder.progress);
        fillGallery();
        refresh();
        if (asked && Inbox.allowed(this)) { asked = false; changed(); }
        readFolder(true);
    }
    @Override protected void onPause() {
        super.onPause();
        Shell.stateListener = null; App.logListener = null; onScene = null; Folder.onProgress = null;
        App.MAIN.removeCallbacks(refresh);
        due = false;
    }

    private void showBusy(String s) { busy.setText(s); busy.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }
    /** Kommt eine Antwort aus dem Hintergrund, kann diese Seite schon zu sein (geschlossen, gedreht). Ein Dialog stürzt dann ab. */
    private boolean gone() { return isFinishing() || isDestroyed(); }
    private void say(String title, String message) {
        if (!gone()) new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show();
    }

    // Eigener Ordner

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                .putExtra("android.provider.extra.INITIAL_URI", Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments"));
        try { startActivityForResult(i, FOLDER); }
        catch (ActivityNotFoundException e) { say(t("Das ging nicht", "That didn't work"), t("Auf diesem Handy lässt sich keine Ordnerauswahl öffnen.", "This phone can't open a folder picker.")); }
    }

    private void readFolder(final boolean quiet) {
        Folder.sync(this, quiet, new Folder.Done() { public void done(boolean changed, String problem) {
            refresh();
            if (changed) { if (onScene != null) onScene.run(); if (Scene.current(MainActivity.this).folder) changed(); }
            if (problem != null && !quiet) say(t("Ordner lässt sich nicht lesen", "The folder can't be read"), problem);
            else if (!quiet) Toast.makeText(MainActivity.this, scenes() + t(" im Ordner", " in the folder"), Toast.LENGTH_SHORT).show();
        }});
    }

    private String scenes() { int n = Folder.scenes(this).size(); return n + (n == 1 ? t(" Szene", " scene") : t(" Szenen", " scenes")); }

    private void forgetFolder() {
        new AlertDialog.Builder(this).setTitle(t("Ordner entfernen?", "Remove the folder?")).setMessage(t("Die Szenen verschwinden aus der Auswahl. Deine Dateien im Ordner bleiben unverändert.",
                "Its scenes disappear from the selection. Your files in the folder stay as they are."))
                .setPositiveButton(t("Entfernen", "Remove"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    boolean active = Scene.current(MainActivity.this).folder;
                    Folder.forget(MainActivity.this);
                    fillGallery();
                    if (active) changed(); else refresh();
                }}).setNegativeButton(t("Abbrechen", "Cancel"), null).show();
    }

    private void refresh() {
        boolean ready = Shell.ready(), con = Shell.connected(), rear = App.rear(this) != null, set = isSetUp();
        boolean installed = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api") != null;
        status.setText((rear ? t("✓ Rückdisplay gefunden", "✓ Rear display found") : t("✗ Kein Rückdisplay gefunden", "✗ No rear display found")) + "\n"
                + (ready ? t("✓ Shizuku bereit", "✓ Shizuku ready") : con ? t("○ Shizuku läuft, Zugriff fehlt noch", "○ Shizuku is running but not allowed yet") : t("○ Shizuku läuft nicht, es geht auch ohne", "○ Shizuku is not running, it is not required"))
                + "\n" + (set ? t("✓ Dauerhaft eingerichtet", "✓ Set up permanently") : t("○ Noch nicht dauerhaft eingerichtet", "○ Not set up permanently yet")));
        shizuku.setVisibility(!ready && (con || installed) ? View.VISIBLE : View.GONE);
        shizuku.setText(con ? t("Shizuku-Zugriff erlauben", "Allow Shizuku access") : t("Shizuku öffnen", "Open Shizuku"));
        setup.setVisibility(set ? View.GONE : View.VISIBLE);
        if (inbox != null) {
            boolean listens = Inbox.allowed(this);
            inboxInfo.setText(listens ? t("✓ Zugriff erlaubt. Läuft Musik, erscheint hinten eine Karte mit Cover und Tasten. Antippen vergrößert sie.",
                            "✓ Access allowed. While music is playing, a card with cover and controls appears on the back. Tap it to enlarge it.")
                    : t("Zeigt über der Animation, was gerade läuft (Spotify und andere), dazu Anrufe, Timer, Navigation und neue Nachrichten. Dafür braucht die App den Zugriff auf Mitteilungen.",
                            "Shows what is playing (Spotify and others) on top of the animation, plus calls, timers, navigation and new messages. For that the app needs access to notifications."));
            inbox.setVisibility(listens ? View.GONE : View.VISIBLE);
        }
        rotate.setText(t("Drehen (jetzt ", "Rotate (now ") + App.rotation(this) + "°)");
        start.setText(KeeperService.running() ? t("Neu starten", "Restart") : t("Auf Rückdisplay zeigen", "Show on rear display"));
        start.setEnabled(rear);
        start.setAlpha(rear ? 1f : .4f);
        stop.setVisibility(KeeperService.running() ? View.VISIBLE : View.GONE);
        old.setVisibility(leftover().exists() ? View.VISIBLE : View.GONE);
        boolean dir = Folder.chosen(this);
        int left = Folder.left(this);
        folderInfo.setText(dir ? t("„" + Folder.name(this) + "“: ", "“" + Folder.name(this) + "”: ") + scenes()
                + (left > 0 ? ". " + left + t(" ältere Dateien sind zu viel und fehlen in der Auswahl", " older files exceed the limit and are missing from the selection") : "")
                + t(".\nNeue Dateien erscheinen, sobald du die App öffnest oder hinten lange drückst.", ".\nNew files appear when you open the app or long press on the back.")
                : t("Zeige auf einen Ordner mit Videos, Bildern, GIFs oder HTML-Szenen. Alles darin erscheint in der Auswahl. Den Ordner „Download“ selbst erlaubt Android nicht, einen Ordner darin schon.",
                "Point the app to a folder with videos, images, GIFs or HTML scenes. Everything in it appears in the selection. Android does not allow the “Download” folder itself, but a folder inside it works."));
        folderPick.setText(dir ? t("Anderen Ordner wählen", "Choose another folder") : t("Ordner wählen", "Choose a folder"));
        folderRead.setVisibility(dir ? View.VISIBLE : View.GONE);
        folderOff.setVisibility(dir ? View.VISIBLE : View.GONE);
        log.setText(App.logText());
    }

    private void changed() { refresh(); if (KeeperService.running() && !KeeperService.refreshed()) show(); }
    private void show() { startService(new Intent(this, KeeperService.class)); App.MAIN.postDelayed(new Runnable() { public void run() { refresh(); }}, 400); }

    private void onShizuku() {
        if (Shell.connected()) { Shell.requestPermission(); return; }
        Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (i != null) startActivity(i);
        else Toast.makeText(this, t("Shizuku ist nicht installiert", "Shizuku is not installed"), Toast.LENGTH_LONG).show();
    }

    // Dauerhaft einrichten

    /** HyperOS-eigene Erlaubnis abfragen. null: Dieses Gerät verrät es nicht. */
    private Boolean allowed(int op) {
        try {
            Object mode = AppOpsManager.class.getMethod("checkOpNoThrow", int.class, int.class, String.class)
                    .invoke(getSystemService(APP_OPS_SERVICE), op, Process.myUid(), getPackageName());
            return ((Integer) mode) == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) { return null; }
    }
    private boolean isSetUp() {
        Boolean a = allowed(10021), b = allowed(10008);
        boolean asked = App.prefs(this).getBoolean("setup", false) || (App.prefs(this).getBoolean("page1", false) && App.prefs(this).getBoolean("page2", false));
        return Settings.canDrawOverlays(this) && (a != null && b != null ? a && b : asked);
    }

    private void onSetup() {
        if (!Shell.ready()) { setupByHand(); return; }
        new AlertDialog.Builder(this).setTitle(t("Dauerhaft einrichten", "Set up permanently"))
                .setMessage(t("Damit dein Hauptscreen von selbst zurückkommt, bekommt nur diese App vier Erlaubnisse:\n\n•  über anderen Apps einblenden\n•  Fenster aus dem Hintergrund öffnen\n"
                        + "•  Autostart nach einem Neustart\n•  nicht vom Akkusparen beendet werden\n\nIn den App-Einstellungen kannst du sie jederzeit wieder entziehen.",
                        "So that your scene comes back by itself, only this app gets four permissions:\n\n•  display over other apps\n•  open windows from the background\n"
                        + "•  autostart after a reboot\n•  not be stopped by battery saving\n\nYou can take them back at any time in the app settings."))
                .setPositiveButton(t("Erlauben", "Allow"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    Shell.run(Commands.setup(getPackageName()), new Shell.Result() { public void done(boolean ok, String r) {
                        App.log("Einrichten: " + Shell.shorten(r.replace('\n', ' ')) + " | " + Settings.canDrawOverlays(MainActivity.this) + " " + allowed(10021) + " " + allowed(10008));
                        if (r.contains("10021 ok") && r.contains("10008 ok")) App.prefs(MainActivity.this).edit().putBoolean("setup", true).apply();
                        refresh();
                        if (isSetUp()) Toast.makeText(MainActivity.this, t("Eingerichtet", "All set"), Toast.LENGTH_SHORT).show(); else setupByHand();
                    }});
                }}).setNegativeButton(t("Abbrechen", "Cancel"), null).show();
    }

    // Musik und Hinweise

    private void onInbox() {
        new AlertDialog.Builder(this).setTitle(t("Zugriff auf Mitteilungen", "Access to notifications"))
                .setMessage(t("Android gibt Titel und Tasten anderer Musik-Apps nur mit dieser Erlaubnis heraus. Die App kann damit alle Mitteilungen auf dem Handy lesen.\n\n"
                        + "Sie zeigt davon nur, was du hier anhakst, speichert nichts und kann nichts verschicken, denn sie hat keinen Internetzugriff.\n\n"
                        + "Hinten kann jeder mitlesen. Von Nachrichten erscheinen deshalb nur App und Absender, außer du schaltest den Text ein.",
                        "Android only shares titles and controls of other music apps with this permission. It lets the app read all notifications on this phone.\n\n"
                        + "The app only shows what you tick here, stores nothing and can't send anything, because it has no internet access.\n\n"
                        + "Anyone can read along on the back. Messages therefore only show app and sender, unless you turn their text on."))
                .setPositiveButton(t("Erlauben", "Allow"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    final ComponentName me = new ComponentName(MainActivity.this, Inbox.class);
                    if (!Shell.ready()) { inboxByHand(me); return; }
                    Shell.run(Commands.listen(me.flattenToString()), new Shell.Result() { public void done(boolean ok, String r) {
                        boolean on = Inbox.allowed(MainActivity.this);
                        App.log("Zugriff auf Mitteilungen: " + (on ? "ok" : "nein, " + Shell.shorten(r)));
                        if (!on) { inboxByHand(me); return; }
                        Toast.makeText(MainActivity.this, t("Erlaubt", "Allowed"), Toast.LENGTH_SHORT).show();
                        changed();
                    }});
                }}).setNegativeButton(t("Abbrechen", "Cancel"), null).show();
    }

    private void inboxByHand(final ComponentName me) {
        if (gone()) return;
        new AlertDialog.Builder(this).setTitle(t("In den Einstellungen erlauben", "Allow it in the settings"))
                .setMessage(t("Schalte auf der nächsten Seite „Rückdisplay“ ein.\n\nMeldet Android „Eingeschränkte Einstellung“: Öffne Einstellungen, Apps, Rückdisplay, tippe oben rechts auf die drei Punkte und dann auf „Eingeschränkte Einstellungen zulassen“. Danach klappt es.",
                        "Turn on “Rückdisplay” on the next page.\n\nIf Android says “Restricted setting”: open Settings, Apps, Rückdisplay, tap the three dots at the top right and then “Allow restricted settings”. After that it works."))
                .setPositiveButton(t("Weiter", "Continue"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    asked = true;
                    try { startActivity(new Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS").putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", me.flattenToString())); }
                    catch (Exception e) {
                        try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
                        catch (Exception e2) { App.log("Einstellungsseite: " + e2); say(t("Das ging nicht", "That didn't work"), t("Bitte suche in den Einstellungen nach „Benachrichtigungszugriff“.", "Please search the settings for “notification access”.")); }
                    }
                }}).setNegativeButton(t("Abbrechen", "Cancel"), null).show();
    }

    private void setupByHand() {
        if (gone()) return;
        final String self = "package:" + getPackageName();
        final Intent[] pages = {
            new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse(self)),
            new Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", getPackageName()),
            new Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")};
        String[] names = {(Settings.canDrawOverlays(this) ? "✓ " : "○ ") + t("Über anderen Apps einblenden", "Display over other apps"),
            mark(10021) + t("Fenster im Hintergrund öffnen", "Open new windows while running in the background"), mark(10008) + "Autostart"};
        new AlertDialog.Builder(this).setTitle(t("Bitte alle drei erlauben", "Please allow all three")).setItems(names, new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
            App.prefs(MainActivity.this).edit().putBoolean("page" + w, true).apply();
            try { startActivity(pages[w]); }
            catch (Exception e) {
                App.log("Einstellungsseite: " + e);
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse(self)));
            }
        }}).setNegativeButton(t("Schließen", "Close"), null).show();
    }
    private String mark(int op) { return Boolean.TRUE.equals(allowed(op)) || App.prefs(this).getBoolean(op == 10021 ? "page1" : "page2", false) ? "✓ " : "○ "; }

    // Protokoll und Aufräumen

    private void copyLog() {
        final String s = Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", " + Build.VERSION.INCREMENTAL + ", App " + VERSION
                + "\nErlaubt: " + Settings.canDrawOverlays(this) + " " + allowed(10021) + " " + allowed(10008) + (Inbox.built(this) ? ", Mitteilungen " + Inbox.allowed(this) : ", ohne Musikkarte") + "\n" + App.logText();
        if (!Shell.ready()) { clip(s); return; }
        Toast.makeText(this, t("Einen Moment ...", "One moment ..."), Toast.LENGTH_SHORT).show();
        Shell.run(Commands.look(), 15000, new Shell.Result() { public void done(boolean ok, String r) { clip(s + "\n" + (r.length() > 14000 ? r.substring(0, 14000) : r)); }});
    }
    private void clip(String s) {
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(t("Protokoll", "Log"), s));
        Toast.makeText(this, t("Kopiert", "Copied"), Toast.LENGTH_SHORT).show();
    }

    private File leftover() { return new File(getExternalFilesDir(null), "thema.zip"); }
    private void restore() {
        if (!Shell.ready()) { Toast.makeText(this, t("Dafür muss Shizuku laufen", "Shizuku must be running for this"), Toast.LENGTH_LONG).show(); return; }
        Shell.run(Commands.restore(Commands.SLOTS), 30000, new Shell.Result() { public void done(boolean ok, String r) {
            App.log("Zurücksetzen: " + Shell.shorten(r));
            if (r.contains("ZURUECK")) leftover().delete();
            Toast.makeText(MainActivity.this, r.contains("ZURUECK") ? t("Erledigt", "Done") : t("Das ging nicht, bitte Protokoll kopieren", "That didn't work, please copy the log"), Toast.LENGTH_LONG).show();
            refresh();
        }});
    }

    // Eigene Dateien

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"video/*", "image/*", "text/html"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { startActivityForResult(i, PICK); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, t("Keine Dateiauswahl gefunden", "No file picker found"), Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int q, int r, Intent d) {
        if (r != RESULT_OK || d == null) return;
        if (q == FOLDER && d.getData() != null) {
            try { Folder.choose(this, d.getData()); }
            catch (Exception e) { App.log("Ordner: " + e); say(t("Das ging nicht", "That didn't work"), t("Dieser Ordner lässt sich nicht freigeben. Bitte nimm einen anderen.", "This folder can't be shared. Please pick another one.")); return; }
            fillGallery();
            readFolder(false);
            return;
        }
        if (q != PICK) return;
        final List<Uri> uris = new ArrayList<Uri>();
        ClipData c = d.getClipData();
        if (c != null) for (int i = 0; i < c.getItemCount(); i++) uris.add(c.getItemAt(i).getUri());
        else if (d.getData() != null) uris.add(d.getData());
        if (uris.isEmpty()) return;
        showBusy(t("Wird übernommen ...", "Adding ..."));
        new Thread() { public void run() {
            Scene last = null;
            final StringBuilder bad = new StringBuilder();
            for (Uri u : uris) {
                try { last = copy(u); }
                catch (Exception e) {
                    String why = e.getMessage() != null ? e.getMessage() : e.toString();
                    App.log("Datei übernehmen: " + why);
                    bad.append(bad.length() > 0 ? "\n" : "").append(why);
                }
            }
            final Scene s = last;
            runOnUiThread(new Runnable() { public void run() {
                showBusy("");
                if (bad.length() > 0) say(t("Das ging nicht", "That didn't work"), bad.toString());
                if (s == null) { refresh(); return; }
                Scene.select(MainActivity.this, s);
                if (onScene != null) onScene.run(); // die Seite, die jetzt offen ist: Nach dem Drehen ist es eine neue
                changed();
            }});
        }}.start();
    }

    private void step(final String s) { runOnUiThread(new Runnable() { public void run() { showBusy(s); }}); }

    /** Kopiert eine Datei in die App. Was sie ist, entscheiden die ersten Bytes, denn Namen und Typangaben stimmen nicht immer. */
    private Scene copy(Uri uri) throws Exception {
        String name = t("Datei", "File"), id = "own" + System.currentTimeMillis();
        long size = -1, done = 0, told = 0;
        File part = new File(getFilesDir(), id + ".teil");
        try {
            Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) { if (c.getString(0) != null) name = c.getString(0); if (!c.isNull(1)) size = c.getLong(1); }
                c.close();
            }
            if (size > 0 && getFilesDir().getUsableSpace() < size + 200L * 1024 * 1024) throw new Exception(name + t(": Dafür ist zu wenig Speicher frei.", ": Not enough free storage."));
            String mime = getContentResolver().getType(uri);
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception(name + t(": Die Datei lässt sich nicht öffnen.", ": The file can't be opened."));
            byte[] head = new byte[0], buf = new byte[262144];
            OutputStream os = new FileOutputStream(part);
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (head.length == 0) head = java.util.Arrays.copyOf(buf, Math.min(n, 64));
                    os.write(buf, 0, n);
                    done += n;
                    if (done - told > 8000000) { told = done; step(name + ": " + (size > 0 ? done * 100 / size + " %" : done / 1000000 + " MB")); }
                }
            } finally { in.close(); os.close(); }
            if (done == 0) throw new Exception(name + t(": Die Datei ist leer.", ": The file is empty."));
            String ext = Media.sniff(head, name, mime);
            if (ext == null) throw new Exception(name + t(": Dieses Format kenne ich nicht (", ": I don't know this format (") + mime + ").");
            String kind = Media.kind("x." + ext, null);
            File out = new File(getFilesDir(), id + "." + (ext.equals("heic") ? "jpg" : ext));
            if (ext.equals("heic")) Pictures.toJpeg(part, out);
            else if (!part.renameTo(out)) throw new Exception(name + t(": Speichern ging nicht.", ": Saving didn't work."));
            Scene s = Scene.add(this, id, kind, Media.title(name), out.getName());
            s.makePicture(this);
            App.log("Hinzugefügt: " + name + " (" + ext + ", " + mime + ", " + done / 1024 + " KB)");
            return s;
        } finally { part.delete(); }
    }
}
