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
    static final String VERSION = "1.10";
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
        text("Rückdisplay", 28, Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
        status = text("", 15, 0xFFC9CEEB);
        shizuku = button("", BLUE, new Runnable() { public void run() { onShizuku(); }});
        setup = button("Dauerhaft einrichten", BLUE, new Runnable() { public void run() { onSetup(); }});

        start = button("", PURPLE, new Runnable() { public void run() { show(); }});
        stop = button("Stoppen", CALM, new Runnable() { public void run() {
            startService(new Intent(MainActivity.this, KeeperService.class).setAction(KeeperService.STOP));
            App.MAIN.postDelayed(new Runnable() { public void run() { refresh(); }}, 500);
        }});

        boolean cards = Inbox.built(this);
        if (cards) {
            head("Musik und Hinweise");
            inboxInfo = text("", 14, 0xFFC9CEEB);
            inbox = button("Zugriff erlauben", BLUE, new Runnable() { public void run() { onInbox(); }});
            check("Musik zeigen und steuern", "music", true);
            check("Anrufe, Timer und Navigation zeigen", "live", true);
            check("Neue Nachrichten kurz zeigen (App und Absender)", "messages", true);
            check("Auch den Text der Nachrichten zeigen", "messagetext", false);
        }

        head("Eigener Ordner");
        folderInfo = text("", 14, 0xFFC9CEEB);
        folderPick = button("", CALM, new Runnable() { public void run() { pickFolder(); }});
        folderRead = button("Neu einlesen", CALM, new Runnable() { public void run() { readFolder(false); }});
        folderOff = button("Ordner entfernen", CALM, new Runnable() { public void run() { forgetFolder(); }});

        head("Hauptscreen wählen");
        busy = text("", 14, 0xFFFFD27A);
        gallery = new LinearLayout(this);
        gallery.setOrientation(LinearLayout.VERTICAL);
        root.addView(gallery);
        text("Auf dem Rückdisplay:\n•  lange drücken: Hauptscreen wählen\n•  einmal tippen: jedes Mal eine andere Reaktion\n•  doppelt tippen: Display aus oder an\n•  seitlich wischen: Kamera\n"
                + "•  nach oben wischen: Xiaomi-Anzeige mit allen Karten\n" + (cards ? "•  auf die Musikkarte tippen: große Steuerung\n" : "") + "Danach kommt dein Hauptscreen zurück, sobald das Rückdisplay dunkel wird. "
                + "Ist es dunkel, erst doppelt darauf tippen.", 14, 0xFF9AA0CC);

        head("Uhr und Datum");
        button("Schrift, Farbe und Größe wählen", PURPLE, new Runnable() { public void run() { startActivity(new Intent(MainActivity.this, ClockActivity.class)); }});

        head("Einstellungen");
        check("Rückdisplay anlassen (braucht mehr Akku)", "lit", false);
        check("Nach einem Neustart von selbst starten", "auto", true);
        check("Bildschirm füllen (sonst mit Rand)", "fill", true);
        check("Kamerabereich aussparen", "cut", false);
        check("Videos mit anderem Player zeigen (falls sie schwarz bleiben)", "player", false);
        rotate = button("", CALM, new Runnable() { public void run() {
            App.prefs(MainActivity.this).edit().putInt("rot", (App.rotation(MainActivity.this) + 90) % 360).apply();
            changed();
        }});
        button("Vorschau auf diesem Display", CALM, new Runnable() { public void run() { startActivity(new Intent(MainActivity.this, PreviewActivity.class)); }});
        old = button("KI-Hintergrund von Version 1.3 zurücksetzen", CALM, new Runnable() { public void run() { restore(); }});

        head("Protokoll");
        button("Protokoll kopieren", CALM, new Runnable() { public void run() { copyLog(); }});
        button("Protokoll leeren", CALM, new Runnable() { public void run() {
            App.clearLog();
            refresh();
            Toast.makeText(MainActivity.this, "Protokoll geleert", Toast.LENGTH_SHORT).show();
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
            LinearLayout card = Cards.card(this, picture, s == null ? "Eigenes Video oder Bild" : s.title,
                    s != null && s.id.equals(now), w, dp(14), dp(14), dp(3));
            card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (s == null) { pick(); return; }
                Scene.select(MainActivity.this, s);
                fillGallery();
                changed();
            }});
            if (s != null && s.own() && !s.folder) card.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { askRemove(s); return true; }});
            else if (s != null && s.folder) card.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) {
                say(s.title, "Diese Szene kommt aus deinem Ordner. Lösche oder verschiebe die Datei dort, dann verschwindet sie auch hier.");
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
        new AlertDialog.Builder(this).setTitle(s.title).setMessage("Aus der Auswahl entfernen? Deine Originaldatei bleibt erhalten.")
                .setPositiveButton("Entfernen", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    boolean active = Scene.current(MainActivity.this).id.equals(s.id);
                    Scene.remove(MainActivity.this, s);
                    fillGallery();
                    if (active) changed();
                }}).setNegativeButton("Abbrechen", null).show();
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
        catch (ActivityNotFoundException e) { say("Das ging nicht", "Auf diesem Handy lässt sich keine Ordnerauswahl öffnen."); }
    }

    private void readFolder(final boolean quiet) {
        Folder.sync(this, quiet, new Folder.Done() { public void done(boolean changed, String problem) {
            refresh();
            if (changed) { if (onScene != null) onScene.run(); if (Scene.current(MainActivity.this).folder) changed(); }
            if (problem != null && !quiet) say("Ordner lässt sich nicht lesen", problem);
            else if (!quiet) Toast.makeText(MainActivity.this, Folder.scenes(MainActivity.this).size() + " Szenen im Ordner", Toast.LENGTH_SHORT).show();
        }});
    }

    private void forgetFolder() {
        new AlertDialog.Builder(this).setTitle("Ordner entfernen?").setMessage("Die Szenen verschwinden aus der Auswahl. Deine Dateien im Ordner bleiben unverändert.")
                .setPositiveButton("Entfernen", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    boolean active = Scene.current(MainActivity.this).folder;
                    Folder.forget(MainActivity.this);
                    fillGallery();
                    if (active) changed(); else refresh();
                }}).setNegativeButton("Abbrechen", null).show();
    }

    private void refresh() {
        boolean ready = Shell.ready(), con = Shell.connected(), rear = App.rear(this) != null, set = isSetUp();
        boolean installed = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api") != null;
        status.setText((rear ? "✓ Rückdisplay gefunden" : "✗ Kein Rückdisplay gefunden") + "\n"
                + (ready ? "✓ Shizuku bereit" : con ? "○ Shizuku läuft, Zugriff fehlt noch" : "○ Shizuku läuft nicht, es geht auch ohne")
                + (set ? "\n✓ Dauerhaft eingerichtet" : "\n○ Noch nicht dauerhaft eingerichtet"));
        shizuku.setVisibility(!ready && (con || installed) ? View.VISIBLE : View.GONE);
        shizuku.setText(con ? "Shizuku-Zugriff erlauben" : "Shizuku öffnen");
        setup.setVisibility(set ? View.GONE : View.VISIBLE);
        if (inbox != null) {
            boolean listens = Inbox.allowed(this);
            inboxInfo.setText(listens ? "✓ Zugriff erlaubt. Läuft Musik, erscheint hinten eine Karte mit Cover und Tasten. Antippen vergrößert sie."
                    : "Zeigt über der Animation, was gerade läuft (Spotify und andere), dazu Anrufe, Timer, Navigation und neue Nachrichten. Dafür braucht die App den Zugriff auf Mitteilungen.");
            inbox.setVisibility(listens ? View.GONE : View.VISIBLE);
        }
        rotate.setText("Drehen (jetzt " + App.rotation(this) + "°)");
        start.setText(KeeperService.running() ? "Neu starten" : "Auf Rückdisplay zeigen");
        start.setEnabled(rear);
        start.setAlpha(rear ? 1f : .4f);
        stop.setVisibility(KeeperService.running() ? View.VISIBLE : View.GONE);
        old.setVisibility(leftover().exists() ? View.VISIBLE : View.GONE);
        boolean dir = Folder.chosen(this);
        int left = Folder.left(this);
        folderInfo.setText(dir ? "„" + Folder.name(this) + "“: " + Folder.scenes(this).size() + " Szenen" + (left > 0 ? ". " + left + " ältere Dateien sind zu viel und fehlen in der Auswahl" : "")
                + ".\nNeue Dateien erscheinen, sobald du die App öffnest oder hinten lange drückst."
                : "Zeige auf einen Ordner mit Videos, Bildern, GIFs oder HTML-Szenen. Alles darin erscheint in der Auswahl. "
                + "Den Ordner „Download“ selbst erlaubt Android nicht, einen Ordner darin schon.");
        folderPick.setText(dir ? "Anderen Ordner wählen" : "Ordner wählen");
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
        else Toast.makeText(this, "Shizuku ist nicht installiert", Toast.LENGTH_LONG).show();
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
        new AlertDialog.Builder(this).setTitle("Dauerhaft einrichten")
                .setMessage("Damit dein Hauptscreen von selbst zurückkommt, bekommt nur diese App vier Erlaubnisse:\n\n•  über anderen Apps einblenden\n•  Fenster aus dem Hintergrund öffnen\n"
                        + "•  Autostart nach einem Neustart\n•  nicht vom Akkusparen beendet werden\n\nIn den App-Einstellungen kannst du sie jederzeit wieder entziehen.")
                .setPositiveButton("Erlauben", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    Shell.run(Commands.setup(getPackageName()), new Shell.Result() { public void done(boolean ok, String r) {
                        App.log("Einrichten: " + Shell.shorten(r.replace('\n', ' ')) + " | " + Settings.canDrawOverlays(MainActivity.this) + " " + allowed(10021) + " " + allowed(10008));
                        if (r.contains("10021 ok") && r.contains("10008 ok")) App.prefs(MainActivity.this).edit().putBoolean("setup", true).apply();
                        refresh();
                        if (isSetUp()) Toast.makeText(MainActivity.this, "Eingerichtet", Toast.LENGTH_SHORT).show(); else setupByHand();
                    }});
                }}).setNegativeButton("Abbrechen", null).show();
    }

    // Musik und Hinweise

    private void onInbox() {
        new AlertDialog.Builder(this).setTitle("Zugriff auf Mitteilungen")
                .setMessage("Android gibt Titel und Tasten anderer Musik-Apps nur mit dieser Erlaubnis heraus. Die App kann damit alle Mitteilungen auf dem Handy lesen.\n\n"
                        + "Sie zeigt davon nur, was du hier anhakst, speichert nichts und kann nichts verschicken, denn sie hat keinen Internetzugriff.\n\n"
                        + "Hinten kann jeder mitlesen. Von Nachrichten erscheinen deshalb nur App und Absender, außer du schaltest den Text ein.")
                .setPositiveButton("Erlauben", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    final ComponentName me = new ComponentName(MainActivity.this, Inbox.class);
                    if (!Shell.ready()) { inboxByHand(me); return; }
                    Shell.run(Commands.listen(me.flattenToString()), new Shell.Result() { public void done(boolean ok, String r) {
                        boolean on = Inbox.allowed(MainActivity.this);
                        App.log("Zugriff auf Mitteilungen: " + (on ? "ok" : "nein, " + Shell.shorten(r)));
                        if (!on) { inboxByHand(me); return; }
                        Toast.makeText(MainActivity.this, "Erlaubt", Toast.LENGTH_SHORT).show();
                        changed();
                    }});
                }}).setNegativeButton("Abbrechen", null).show();
    }

    private void inboxByHand(final ComponentName me) {
        if (gone()) return;
        new AlertDialog.Builder(this).setTitle("In den Einstellungen erlauben")
                .setMessage("Schalte auf der nächsten Seite „Rückdisplay“ ein.\n\nMeldet Android „Eingeschränkte Einstellung“: Öffne Einstellungen, Apps, Rückdisplay, tippe oben rechts auf die drei Punkte und dann auf „Eingeschränkte Einstellungen zulassen“. Danach klappt es.")
                .setPositiveButton("Weiter", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    asked = true;
                    try { startActivity(new Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS").putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", me.flattenToString())); }
                    catch (Exception e) {
                        try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
                        catch (Exception e2) { App.log("Einstellungsseite: " + e2); say("Das ging nicht", "Bitte suche in den Einstellungen nach „Benachrichtigungszugriff“."); }
                    }
                }}).setNegativeButton("Abbrechen", null).show();
    }

    private void setupByHand() {
        if (gone()) return;
        final String self = "package:" + getPackageName();
        final Intent[] pages = {
            new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse(self)),
            new Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", getPackageName()),
            new Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")};
        String[] names = {(Settings.canDrawOverlays(this) ? "✓ " : "○ ") + "Über anderen Apps einblenden", mark(10021) + "Fenster im Hintergrund öffnen", mark(10008) + "Autostart"};
        new AlertDialog.Builder(this).setTitle("Bitte alle drei erlauben").setItems(names, new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
            App.prefs(MainActivity.this).edit().putBoolean("page" + w, true).apply();
            try { startActivity(pages[w]); }
            catch (Exception e) {
                App.log("Einstellungsseite: " + e);
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse(self)));
            }
        }}).setNegativeButton("Schließen", null).show();
    }
    private String mark(int op) { return Boolean.TRUE.equals(allowed(op)) || App.prefs(this).getBoolean(op == 10021 ? "page1" : "page2", false) ? "✓ " : "○ "; }

    // Protokoll und Aufräumen

    private void copyLog() {
        final String s = Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", " + Build.VERSION.INCREMENTAL + ", App " + VERSION
                + "\nErlaubt: " + Settings.canDrawOverlays(this) + " " + allowed(10021) + " " + allowed(10008) + (Inbox.built(this) ? ", Mitteilungen " + Inbox.allowed(this) : ", ohne Musikkarte") + "\n" + App.logText();
        if (!Shell.ready()) { clip(s); return; }
        Toast.makeText(this, "Einen Moment ...", Toast.LENGTH_SHORT).show();
        Shell.run(Commands.look(), 15000, new Shell.Result() { public void done(boolean ok, String r) { clip(s + "\n" + (r.length() > 14000 ? r.substring(0, 14000) : r)); }});
    }
    private void clip(String s) {
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Protokoll", s));
        Toast.makeText(this, "Kopiert", Toast.LENGTH_SHORT).show();
    }

    private File leftover() { return new File(getExternalFilesDir(null), "thema.zip"); }
    private void restore() {
        if (!Shell.ready()) { Toast.makeText(this, "Dafür muss Shizuku laufen", Toast.LENGTH_LONG).show(); return; }
        Shell.run(Commands.restore(Commands.SLOTS), 30000, new Shell.Result() { public void done(boolean ok, String r) {
            App.log("Zurücksetzen: " + Shell.shorten(r));
            if (r.contains("ZURUECK")) leftover().delete();
            Toast.makeText(MainActivity.this, r.contains("ZURUECK") ? "Erledigt" : "Das ging nicht, bitte Protokoll kopieren", Toast.LENGTH_LONG).show();
            refresh();
        }});
    }

    // Eigene Dateien

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"video/*", "image/*", "text/html"}).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { startActivityForResult(i, PICK); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "Keine Dateiauswahl gefunden", Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int q, int r, Intent d) {
        if (r != RESULT_OK || d == null) return;
        if (q == FOLDER && d.getData() != null) {
            try { Folder.choose(this, d.getData()); }
            catch (Exception e) { App.log("Ordner: " + e); say("Das ging nicht", "Dieser Ordner lässt sich nicht freigeben. Bitte nimm einen anderen."); return; }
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
        showBusy("Wird übernommen ...");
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
                if (bad.length() > 0) say("Das ging nicht", bad.toString());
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
        String name = "Datei", id = "own" + System.currentTimeMillis();
        long size = -1, done = 0, told = 0;
        File part = new File(getFilesDir(), id + ".teil");
        try {
            Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) { if (c.getString(0) != null) name = c.getString(0); if (!c.isNull(1)) size = c.getLong(1); }
                c.close();
            }
            if (size > 0 && getFilesDir().getUsableSpace() < size + 200L * 1024 * 1024) throw new Exception(name + ": Dafür ist zu wenig Speicher frei.");
            String mime = getContentResolver().getType(uri);
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception(name + ": Die Datei lässt sich nicht öffnen.");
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
            if (done == 0) throw new Exception(name + ": Die Datei ist leer.");
            String ext = Media.sniff(head, name, mime);
            if (ext == null) throw new Exception(name + ": Dieses Format kenne ich nicht (" + mime + ").");
            String kind = Media.kind("x." + ext, null);
            File out = new File(getFilesDir(), id + "." + (ext.equals("heic") ? "jpg" : ext));
            if (ext.equals("heic")) Pictures.toJpeg(part, out);
            else if (!part.renameTo(out)) throw new Exception(name + ": Speichern ging nicht.");
            Scene s = Scene.add(this, id, kind, Media.title(name), out.getName());
            s.makePicture(this);
            App.log("Hinzugefügt: " + name + " (" + ext + ", " + mime + ", " + done / 1024 + " KB)");
            return s;
        } finally { part.delete(); }
    }
}
