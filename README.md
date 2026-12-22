# Rückdisplay

*[English below](#english)*

Eigene Animationen, Videos, Bilder und HTML-Szenen auf dem Rückdisplay des Xiaomi 18 Pro Max. **Ohne Root, ohne Internetzugriff.**

| | | |
|---|---|---|
| ![Fuchs](assets/p_fuchs.jpg) | ![Quallen](assets/p_quallen.jpg) | ![Sternenflug](assets/p_sterne.jpg) |
| ![Neon](assets/p_neon.jpg) | ![Nordlicht](assets/p_nordlicht.jpg) | ![Galaxie](assets/p_galaxie.jpg) |

> **Beta, Nutzung auf eigene Gefahr.** Inoffizielles Hobbyprojekt, nicht mit Xiaomi oder Shizuku verbunden. Code und Animationen wurden mit KI (Claude) erstellt. Getestet nur auf einem Xiaomi 18 Pro Max (EU-Version); andere Geräte sind ungetestet.

## Funktionen
- 12 animierte Hauptscreens, die auf Antippen reagieren, mit Uhrzeit und Datum
- Eigene Videos, Bilder, GIFs und HTML-Szenen, einzeln oder aus einem ganzen Ordner
- Auswahl direkt hinten durch langes Drücken
- Optional: Start nach einem Neustart

## Installation
1. [Shizuku](https://shizuku.rikka.app/) installieren und starten.
2. APK aus den **Releases** installieren.
3. App öffnen, **Shizuku-Zugriff erlauben**, einen Hauptscreen wählen und **Auf Rückdisplay zeigen** tippen.
4. Optional **Dauerhaft einrichten**, damit der Hauptscreen von selbst zurückkommt.

## Bedienung hinten
| Geste | Wirkung |
|---|---|
| lange drücken | Hauptscreen wählen |
| tippen | Reaktion der Animation |
| doppelt tippen | Display aus oder an |
| seitlich wischen | Kamera |
| nach oben wischen | Xiaomi-Anzeige |

## Was die App darf
- Keine Internet-Berechtigung.
- Über Shizuku laufen nur fest eingebaute Befehle: Anzeige auf dem Rückdisplay starten, Kamera dort öffnen und beim dauerhaften Einrichten Berechtigungen **nur für diese App** setzen (`Commands.java`, `KeeperService.java`). Für das Protokoll liest sie außerdem Systeminfos aus.
- Das Protokoll bleibt auf dem Handy, bis du es selbst kopierst. Schau vor dem Teilen hinein.

## Bekannte Grenzen
- Kein Eintrag in Xiaomis eigener Liste möglich, dafür wäre Root nötig.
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

Ohne `key.jks` wird ein eigener Schlüssel erzeugt. So eine APK lässt sich nicht über die Original-APK installieren. Die eingebauten Szenen entstehen mit `python3 scenes/build.py` aus `scenes/*.js`.

---

## English
Custom animations, videos, images and HTML scenes on the rear display of the Xiaomi 18 Pro Max. **No root, no internet access.** The app's interface is in German.

> **Beta, use at your own risk.** Unofficial hobby project, not affiliated with Xiaomi or Shizuku. Code and animations were made with AI (Claude). Only tested on one Xiaomi 18 Pro Max (EU version).

**Install**
1. Install and start [Shizuku](https://shizuku.rikka.app/).
2. Install the APK from **Releases**.
3. Open the app, tap **Shizuku-Zugriff erlauben** (allow Shizuku access), pick a scene, then tap **Auf Rückdisplay zeigen** (show on rear display).
4. Optional: **Dauerhaft einrichten** (permanent setup) brings your scene back automatically.

**Rear gestures:** long press = choose scene, tap = reaction, double tap = display off/on, swipe sideways = camera, swipe up = Xiaomi's own screen.

**Permissions:** no internet permission. Shizuku is only used for fixed commands: showing the app or the camera on the rear display, setting permissions for this app itself, and reading system info for the local log.

**Build:** see the commands above.

## Lizenz / License
[MIT](LICENSE). Shizuku-API: [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).
