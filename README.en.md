# Rückdisplay

*[Deutsche Fassung](README.md)*

Your own animations, videos, images and HTML scenes on the rear display of the Xiaomi 18 Pro Max. **No root, no internet access, no USB debugging.** "Rückdisplay" is German for rear display.

![Three phones seen from behind, each running a different scene](bilder/kopf_en.jpg)

> **Beta, use at your own risk.** Unofficial hobby project, not affiliated with Xiaomi. Code, animations and pictures were made with AI (Claude). Only tested on one Xiaomi 18 Pro Max (EU version); other devices are untested.

## Features
- **12 animated scenes** that react when you tap them
- **Your own content:** videos, images, GIFs and HTML scenes, one by one or a whole folder
- **A clock to your taste:** 12 styles, your own fonts, any color, plus size, date and position
- **Different for every scene:** one look for all of them or a separate one for each
- Choose right on the back with a long press
- Starts by itself after the phone restarts
- English and German, switch at the top right of the app
- Only when you [build it yourself](#music-card-and-notices): a music card with cover and controls, plus calls, timers and messages

![The app: start page, choice of scenes, fonts and free choice of color](bilder/app_en.jpg)

## Installation
1. Download the APK from **Releases**, install it and open it.
2. Tap **Set up permanently** and allow all three items. Otherwise Xiaomi's clock may be back after the display turns off.
3. Pick a scene, then tap **Show on rear display**.

If the animation disappears after a while, choose **No restrictions** for the battery in the app info.

Already using an older version? Just install over it, your setup stays. Since 1.12 the app no longer needs Shizuku.

## Rear gestures
| Gesture | Effect |
|---|---|
| long press | choose a scene |
| tap | the animation reacts |
| double tap | display off or on |
| swipe sideways | camera |
| swipe up | Xiaomi's own screen |

## Clock and date
In the app under **Clock and date**, or long press a scene and choose **Customize its clock**. The preview and the rear display follow right away while the animation keeps running.

![Six scenes, each with its own font and color](bilder/uhr_en.jpg)

- **For all or for one:** choose at the top whether a change applies to every scene or only to the one shown.
- **Your own font:** tap **Your own font** and pick a TTF or OTF file. ZIP files work too, for example those from [Google Fonts](https://fonts.google.com). The app adjusts size and date by itself. Long press one of your fonts to remove it.
- **Your own color:** the rainbow ring opens a color field. Below it are colors found in the picture and a box for the exact value, such as `#FFD492`.
- **Match the background:** gently tints the text in the color behind the clock and makes it dark on bright pictures. For that the app looks at a tiny picture of its own window every few seconds and stores none of it.

## Your own scenes
Put a single HTML file into the folder you chose, for example [`szenen/Lavalampe.html`](szenen/Lavalampe.html). The display has 976 × 596 pixels, and the cameras cover about 300 of them on the left. Optional in the `<head>`:

```html
<title>My title</title>
<meta name="uhr" content="oben">  <!-- clock: oben = top, unten = bottom, aus = off -->
```

## What the app may do
- No internet permission, no access to notifications.
- During setup you allow three things: display over other apps, open windows from the background, and autostart. The app uses them to bring its own window back on the rear display (`KeeperService.java`). You can turn all three off again in the settings.
- It copies your files and fonts into its own storage. Your originals stay as they are.
- The log and crash reports stay on your phone until you copy them yourself. The log is written in German. Have a look before you share it.

## Known limits
- No entry in Xiaomi's own list, that would need root.
- While you are using the main display, Xiaomi's clock may flash briefly when you look at the back. After a phone restart the scene returns by the second unlock at the latest.
- A HyperOS update can break the app at any time.

## Build it yourself
Debian/Ubuntu:

```bash
sudo apt install default-jdk aapt dalvik-exchange zipalign apksigner libandroid-23-java zip
./build.sh && ./test.sh
```

Without a `key.jks` the script creates its own key. Such an APK can't be installed over the original one. The built-in scenes come from `scenes/*.js` via `python3 scenes/build.py`, the fonts from freely licensed originals via `fonts/build.py`. Code comments are in German.

### Music card and notices
`./build.sh musik` adds a card on top of the animation: cover, title and controls for Spotify and other music apps, plus calls, timers, navigation and new messages, each of which you can turn off.

The releases leave it out on purpose: Android only shares titles and controls of other apps with **access to notifications**, and Google Play Protect often blocks such APKs. With that permission the app could read all notifications. It only shows what is turned on in the settings, stores nothing, and only looks while something is running on the back or in the preview (`Inbox.java`). Messages show only app and sender unless you turn their text on.

## License
[MIT](LICENSE). Fonts of the app and the clock: [SIL OFL 1.1](assets/schriften/LIZENZ.txt).
