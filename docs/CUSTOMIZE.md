# Customize

## On the TV

Hold OK on an app to add it to Favorites, move it, hide it or uninstall it. To bring one back, press OK on it in Settings > Hidden apps, or hold OK on it in Search, and choose Restore app. The Store is fixed: first in All apps, never hidden or moved.

Everything else needs a change in the source and your own build, see [How it works](HOW_IT_WORKS.md). Paths below are inside `app/src/main/`, Kotlin files in `java/dev/prota/launcher/`.

## Wallpapers

1. Put your photos in `references/`, at least 1920 pixels wide and not wider than 16:9. The file name is the schedule: `5amto9am.jpg`, `9amto5pm.jpg`, `5to7pm.jpg`, `7pmto5am.jpg`.
2. Remove the photos they replace. The periods must follow each other and cover the whole day; there can be more or fewer than four, but at least two.
3. Run:

   ```bash
   python3 -m pip install pillow
   python3 tools/make_wallpapers.py
   ```

It crops each photo to 16:9, makes the 1080p and blurred copies, and writes `res/values/wallpapers.xml`. `CUT_TOP` in the script sets how much of the surplus height comes off the top, by starting hour. App names sit directly on the photo, so calm, darker pictures read best.

## Look

| What | Where |
|---|---|
| Card size, corners, focus growth and outline | `Components.kt`: `CardWidth`, `CardHeight`, `CardRadius`, `CARD_GROWTH`, `focusOutline` |
| Apps per row, spacing | `Screens.kt`: `COLUMNS`, `Gap`, `Start` |
| Where the first row starts | `Screens.kt`: `FirstRow` |
| Darkening of the photo in sections and while scrolling | `Screens.kt`: `DIM`, `SCROLLED_DIM` |
| Sidebar width and shape | `Screens.kt`: `Sidebar` |
| Glass tint | `Glass.kt`: `sheen` |
| Base color | `Glass.kt`: `Base`, `res/values/styles.xml`: `base`, `HomeCover.kt`: `BASE` |
| Wallpaper crossfade | `Backdrop.kt`: `FADE_MS` |

If you change `CardWidth`, check `COLUMNS` and `Gap` too: the row has to fit in 960 dp minus the sidebar.

## Contents

| What | Where |
|---|---|
| Favorites on the first start | `Favorites.kt`: `preferred` |
| Limits for Favorites and Recents | `Favorites.kt`: `MAX`, `RECENTS` |
| Apps that never appear | `Model.kt`: `neverListed` |
| Sidebar entries | `Screens.kt`: `Section` |
| Settings, inputs and network rows | `Screens.kt`: `settingsRows`, `inputRows`, `networkRows`; the HDMI cards are in `Inputs`. Keep `HIDDEN_ROW` equal to the position of Hidden apps, counted from 0 |
| Which TV screen each row opens | `Links.kt` |
| Texts | `res/values/strings.xml` (English), `res/values-es/strings.xml` (Spanish). For another language, copy the file to `res/values-<code>/` and set its `language` text to that code, which also sets the language of the date |
| App banner | `res/drawable/banner.xml` |

## Other TVs

- **Another home screen:** set `STOCK` and `STOCK_HOME` in `HomeGuard.kt` to the package and screen that step 1 of [Install](INSTALL.md) prints, and the package name in the `<queries>` part of `AndroidManifest.xml`.
- **HDMI:** `Links.input` opens ports through TCL's TV app (`com.tcl.tv`) and `Links.moreInputs` opens TCL's input list (`com.tcl.suspension`). Other brands need their own packages there and in `<queries>`.
- **Timing:** the delays in `HomeGuard.kt` were measured on one TV. Keep `OPEN_DELAY_MS` at 150: a shorter wait can cover an app that Assistant is opening.

## Your own app name and signing key

Anyone who builds this project signs it with their own key, and Android does not accept one person's build as an update of another's. To keep both apart, change `applicationId` in `app/build.gradle.kts`. The helper is then `<your id>/dev.prota.launcher.HomeService`; use that name in the commands of the guides, and run the script as `APP=<your id> tools/install.sh <TV>`.

Without further settings the build uses your computer's Android debug key. To sign with a key of your own, create one and keep it, with its password, somewhere safe outside this folder. Losing it means no more updates without uninstalling.

```bash
keytool -genkeypair -v -keystore ~/launcher-release.jks -alias launcher -keyalg RSA -keysize 4096 -validity 10000
```

Then create `keystore.properties` in the project folder. Git ignores it:

```
storeFile=/full/path/to/launcher-release.jks
storePassword=...
keyAlias=launcher
keyPassword=...
```
