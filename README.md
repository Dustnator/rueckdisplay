# Rückdisplay

*[English version](README.en.md)*

Eigene Animationen, Videos, Bilder und HTML-Szenen auf dem Rückdisplay des Xiaomi 18 Pro Max. **Ohne Root, ohne Internetzugriff, ohne USB-Debugging.**

![Drei Handys von hinten, auf jedem läuft ein anderer Hauptscreen](bilder/kopf.jpg)

> **Beta, Nutzung auf eigene Gefahr.** Inoffizielles Hobbyprojekt, nicht mit Xiaomi verbunden. Code, Animationen und Bilder wurden mit KI (Claude) erstellt. Getestet nur auf einem Xiaomi 18 Pro Max (EU-Version); andere Geräte sind ungetestet.

## Funktionen
- **12 animierte Hauptscreens**, die auf Antippen reagieren
- **Eigenes:** Videos, Bilder, GIFs und HTML-Szenen, einzeln oder aus einem ganzen Ordner
- **Uhr nach deinem Geschmack:** 12 Stile, eigene Schriften, jede Farbe, dazu Größe, Datum und Position
- **Für jeden Hauptscreen eigen:** ein Aussehen für alle oder ein anderes für jeden einzelnen
- Auswahl direkt hinten durch langes Drücken
- Startet nach einem Neustart des Handys von selbst
- Deutsch und Englisch, oben rechts in der App umschaltbar
- Nur im [Selbstbau](#musikkarte-und-hinweise): Musikkarte mit Cover und Tasten, dazu Hinweise auf Anrufe, Timer und Nachrichten

![Die App: Startseite, Auswahl der Hauptscreens, Schriften und freie Farbwahl](bilder/app.jpg)

## Installation
1. APK aus den **Releases** laden, installieren und öffnen.
2. **Dauerhaft einrichten** tippen und alle drei Punkte erlauben. Sonst kann hinten nach dem Ausschalten wieder Xiaomis Uhr stehen.
3. Einen Hauptscreen wählen und **Auf Rückdisplay zeigen** tippen.

Verschwindet die Animation nach einer Weile, wähle in den App-Infos beim Akku **Keine Beschränkungen**.

Du nutzt schon eine ältere Version? Einfach darüber installieren, alles Eingestellte bleibt. Shizuku braucht die App seit 1.12 nicht mehr.

## Bedienung hinten
| Geste | Wirkung |
|---|---|
| lange drücken | Hauptscreen wählen |
| tippen | Animation reagiert |
| doppelt tippen | Display aus oder an |
| seitlich wischen | Kamera |
| nach oben wischen | Xiaomi-Anzeige |

## Uhr und Datum
In der App unter **Uhr und Datum**, oder lange auf einen Hauptscreen drücken und **Uhr dafür anpassen** wählen. Vorschau und Rückdisplay ziehen sofort mit, die Animation läuft weiter.

![Sechs Hauptscreens, jeder mit eigener Schrift und Farbe](bilder/uhr.jpg)

- **Für alle oder nur für einen:** Oben umschalten, ob eine Änderung für alle Hauptscreens gilt oder nur für den gezeigten.
- **Eigene Schrift:** **Eigene Schrift** antippen und eine TTF- oder OTF-Datei wählen. ZIP-Dateien gehen auch, zum Beispiel die von [Google Fonts](https://fonts.google.com). Größe und Datum passt die App von selbst an. Lange auf eine eigene Schrift drücken entfernt sie wieder.
- **Eigene Farbe:** Der bunte Ring öffnet ein Farbfeld. Darunter stehen Farben, die im Bild vorkommen, und ein Feld für den genauen Wert, etwa `#FFD492`.
- **Passend zum Hintergrund:** Tönt die Schrift leicht in der Farbe, die gerade hinter der Uhr zu sehen ist, und macht sie auf hellem Grund dunkel. Dafür schaut die App alle paar Sekunden auf ein winziges Bild ihres eigenen Fensters. Gespeichert wird davon nichts.

## Eigene Szenen
Eine einzelne HTML-Datei in den gewählten Ordner legen, Beispiel: [`szenen/Lavalampe.html`](szenen/Lavalampe.html). Das Display hat 976 × 596 Pixel, die Kameras verdecken links rund 300. Optional im `<head>`:

```html
<title>Mein Titel</title>
<meta name="uhr" content="oben">  <!-- oben, unten oder aus -->
```

## Was die App darf
- Keine Internet-Berechtigung, kein Zugriff auf Mitteilungen.
- Beim Einrichten erlaubst du ihr drei Dinge: über anderen Apps einblenden, Fenster im Hintergrund öffnen und Autostart. Damit holt sie ihr eigenes Fenster hinten zurück (`KeeperService.java`). Alle drei kannst du in den Einstellungen wieder abschalten.
- Eigene Dateien und Schriften kopiert sie in ihren eigenen Speicher. Deine Originale bleiben, wie sie sind.
- Protokoll und Absturzbericht bleiben auf dem Handy, bis du sie selbst kopierst. Schau vor dem Teilen hinein.

## Bekannte Grenzen
- Kein Eintrag in Xiaomis eigener Liste möglich, dafür wäre Root nötig.
- Beim Blick nach hinten kann kurz Xiaomis Uhr aufblitzen, wenn du gerade das Hauptdisplay benutzt. Nach einem Neustart des Handys kommt die Animation spätestens beim zweiten Entsperren.
- Ein HyperOS-Update kann die App jederzeit unbrauchbar machen.

## Selbst bauen
Debian/Ubuntu:

```bash
sudo apt install default-jdk aapt dalvik-exchange zipalign apksigner libandroid-23-java zip
./build.sh && ./test.sh
```

Ohne `key.jks` wird ein eigener Schlüssel erzeugt. So eine APK lässt sich nicht über die Original-APK installieren. Die eingebauten Szenen entstehen mit `python3 scenes/build.py` aus `scenes/*.js`, die Schriften mit `fonts/build.py` aus frei lizenzierten Originalen.

### Musikkarte und Hinweise
`./build.sh musik` baut zusätzlich eine Karte über der Animation ein: Cover, Titel und Tasten für Spotify und andere Musik-Apps, dazu Hinweise auf Anrufe, Timer, Navigation und neue Nachrichten, einzeln abschaltbar.

In den Releases fehlt sie absichtlich: Android gibt Titel und Tasten anderer Apps nur mit **Zugriff auf Mitteilungen** heraus, und Google Play Protect blockiert solche APKs beim Installieren oft. Mit dieser Erlaubnis könnte die App alle Mitteilungen lesen. Sie zeigt nur, was in den Einstellungen eingeschaltet ist, speichert nichts und schaut nur hin, solange hinten oder in der Vorschau etwas läuft (`Inbox.java`). Von Nachrichten erscheinen ohne Zutun nur App und Absender.

## Lizenz
[MIT](LICENSE). Schriften der App und der Uhr: [SIL OFL 1.1](assets/schriften/LIZENZ.txt).
