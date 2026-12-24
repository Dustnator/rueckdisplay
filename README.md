# Rückdisplay

*[English below](#english)*

Eigene Animationen, Videos, Bilder und HTML-Szenen auf dem Rückdisplay des Xiaomi 18 Pro Max. **Ohne Root, ohne Internetzugriff, ohne USB-Debugging.**

| | | |
|---|---|---|
| ![Fuchs](assets/p_fuchs.jpg) | ![Quallen](assets/p_quallen.jpg) | ![Sternenflug](assets/p_sterne.jpg) |
| ![Neon](assets/p_neon.jpg) | ![Nordlicht](assets/p_nordlicht.jpg) | ![Galaxie](assets/p_galaxie.jpg) |

> **Beta, Nutzung auf eigene Gefahr.** Inoffizielles Hobbyprojekt, nicht mit Xiaomi oder Shizuku verbunden. Code und Animationen wurden mit KI (Claude) erstellt. Getestet nur auf einem Xiaomi 18 Pro Max (EU-Version); andere Geräte sind ungetestet.

## Funktionen
- 12 animierte Hauptscreens, die auf Antippen reagieren
- Uhrzeit und Datum in 12 Stilen, dazu Größe, Datumsformat und Position. Die Farbe ist fest oder [passt sich dem Hintergrund an](#uhr-und-datum)
- Eigene Videos, Bilder, GIFs und HTML-Szenen, einzeln oder aus einem ganzen Ordner
- Auswahl direkt hinten durch langes Drücken
- Deutsch und Englisch, oben rechts in der App umschaltbar
- Optional: Start nach einem Neustart
- Nur im [Selbstbau](#musikkarte-und-hinweise): Musikkarte mit Cover und Tasten, dazu Hinweise auf Anrufe, Timer und Nachrichten

## Installation
1. APK aus den **Releases** installieren und öffnen.
2. **Dauerhaft einrichten** tippen und alle drei Punkte erlauben. Sonst kann hinten nach dem Ausschalten wieder Xiaomis Uhr stehen.
3. Einen Hauptscreen wählen und **Auf Rückdisplay zeigen** tippen.

[Shizuku](https://shizuku.rikka.app/) ist nicht nötig. Läuft es, übernimmt die App Schritt 2 selbst und hält Xiaomis Uhr ganz fern.

## Bedienung hinten
| Geste | Wirkung |
|---|---|
| lange drücken | Hauptscreen wählen |
| tippen | Reaktion der Animation |
| doppelt tippen | Display aus oder an |
| seitlich wischen | Kamera |
| nach oben wischen | Xiaomi-Anzeige |

## Uhr und Datum
In der App unter **Uhr und Datum**. Die Vorschau dort und das Rückdisplay ziehen sofort mit, die Animation läuft weiter.

![Die zwölf Stile, alle in der Farbe „Passend zum Hintergrund“](bilder/uhr.jpg)

**Passend zum Hintergrund** tönt die Schrift leicht in der Farbe, die gerade hinter der Uhr zu sehen ist, und macht sie auf hellem Grund dunkel. Dafür schaut die App alle paar Sekunden auf ein winziges Bild ihres eigenen Fensters. Gespeichert wird davon nichts.

## Was die App darf
- Keine Internet-Berechtigung, kein Zugriff auf Mitteilungen.
- Über Shizuku, falls es läuft, nur fest eingebaute Befehle: Anzeige auf dem Rückdisplay starten, Kamera dort öffnen, das Display einschalten und auf deinen Wunsch Berechtigungen **nur für diese App** setzen (`Commands.java`, `KeeperService.java`). Für das Protokoll liest sie außerdem Systeminfos aus.
- Das Protokoll bleibt auf dem Handy, bis du es selbst kopierst. Schau vor dem Teilen hinein.

## Bekannte Grenzen
- Kein Eintrag in Xiaomis eigener Liste möglich, dafür wäre Root nötig.
- Ohne Shizuku kann beim Blick nach hinten kurz Xiaomis Uhr aufblitzen, wenn du gerade das Hauptdisplay benutzt. Nach einem Neustart des Handys kommt die Animation spätestens beim zweiten Entsperren.
- Ein HyperOS-Update kann die App jederzeit unbrauchbar machen.

## Eigene Szenen
Eine einzelne HTML-Datei in den gewählten Ordner legen, Beispiel: [`szenen/Lavalampe.html`](szenen/Lavalampe.html). Das Display hat 976 × 596 Pixel, die Kameras verdecken links rund 300. Optional im `<head>`:

```html
<title>Mein Titel</title>
<meta name="uhr" content="oben">  <!-- oben, unten oder aus -->
```

## Selbst bauen
Debian/Ubuntu:

```bash
sudo apt install default-jdk aapt aidl dalvik-exchange zipalign apksigner libandroid-23-java zip
./build.sh && ./test.sh
```

Ohne `key.jks` wird ein eigener Schlüssel erzeugt. So eine APK lässt sich nicht über die Original-APK installieren. Die eingebauten Szenen entstehen mit `python3 scenes/build.py` aus `scenes/*.js`, die Schriften der Uhr mit `fonts/build.py` aus frei lizenzierten Originalen.

### Musikkarte und Hinweise
`./build.sh musik` baut zusätzlich eine Karte über der Animation ein: Cover, Titel und Tasten für Spotify und andere Musik-Apps, dazu Hinweise auf Anrufe, Timer, Navigation und neue Nachrichten, einzeln abschaltbar.

In den Releases fehlt sie absichtlich: Android gibt Titel und Tasten anderer Apps nur mit **Zugriff auf Mitteilungen** heraus, und Google Play Protect blockiert solche APKs beim Installieren oft. Mit dieser Erlaubnis könnte die App alle Mitteilungen lesen. Sie zeigt nur, was in den Einstellungen angehakt ist, speichert nichts und schaut nur hin, solange hinten oder in der Vorschau etwas läuft (`Inbox.java`). Von Nachrichten erscheinen ohne Zutun nur App und Absender.

---

## English
Custom animations, videos, images and HTML scenes on the rear display of the Xiaomi 18 Pro Max. **No root, no internet access, no USB debugging.** The app speaks English and German: it follows your phone, and you can switch at the top right.

> **Beta, use at your own risk.** Unofficial hobby project, not affiliated with Xiaomi or Shizuku. Code and animations were made with AI (Claude). Only tested on one Xiaomi 18 Pro Max (EU version).

**Install**
1. Install the APK from **Releases** and open it.
2. Tap **Set up permanently** and allow all three items. Otherwise Xiaomi's clock may be back after the display turns off.
3. Pick a scene, then tap **Show on rear display**.

[Shizuku](https://shizuku.rikka.app/) is not required. If it is running, the app handles step 2 for you and keeps Xiaomi's clock away completely.

**Clock and date:** 12 styles, plus size, date format and position, all under **Clock and date**. The color is fixed or follows the background (**Match the background**). For that the app looks at a tiny picture of its own window every few seconds and stores none of it.

**Rear gestures:** long press = choose scene, tap = reaction, double tap = display off/on, swipe sideways = camera, swipe up = Xiaomi's own screen.

**Known limits without Shizuku:** while you are using the main display, Xiaomi's clock may flash briefly when you look at the back. After a phone restart the scene returns by the second unlock at the latest.

**Permissions:** no internet permission, no notification access. Shizuku, if present, is only used for fixed commands: showing the app or the camera on the rear display, turning that display on, setting permissions for this app itself, and reading system info for the local log. The log is written in German.

**Build:** see the commands above. `./build.sh musik` adds a music card with cover and controls for Spotify and other players, plus calls, timers, navigation and new messages. It needs notification access, and Google Play Protect often blocks such APKs, so the releases leave it out. With that access an app could read all notifications; this one stores nothing, and messages show only app and sender unless you turn their text on.

## Lizenz / License
[MIT](LICENSE). Shizuku-API: [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt). Schriften der Uhr / clock fonts: [SIL OFL 1.1](assets/schriften/LIZENZ.txt).
