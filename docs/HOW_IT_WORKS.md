# How it works

## The Home button

On this kind of TV an ordinary app cannot take over Home. Google's launcher declares its home screen with a higher priority than Android allows other apps, so choosing another default has no effect (tested).

Instead, `HomeService` waits for Google's home screen to appear and opens the launcher on top:

1. Google's home opens. `HomeCover` hides it behind the current wallpaper. The cover takes no focus and no keys.
2. After 150 ms, `HomeService` opens the launcher, unless another app appeared meanwhile.
3. The cover fades once the launcher is drawn, or after 2.2 seconds if it does not come.

`HomeGuard` makes the decisions and has the unit tests. It leaves Google's home alone when Assistant or a link inside Google TV opened it, and when you chose "Open Google TV". It ignores the screen Google shows while the TV powers on. If Home is pressed with the launcher already on screen, `LastScreen` holds a picture of the launcher's own window in memory for a moment, so nothing flickers.

After a restart, `BootNudgeActivity` opens and closes an invisible screen once, because Google's home may be up before the helper is running.

This approach is adapted from [cleanyourtv](https://github.com/Gathin23/cleanyourtv).

## The code

| File | Contents |
|---|---|
| `MainActivity.kt` | The only screen: keys, Back, Home, menus |
| `Screens.kt` | Sidebar, Apps, Search, Settings, Inputs, Network, app menu |
| `Components.kt` | App cards, list rows, focus memory |
| `Backdrop.kt`, `Glass.kt` | Timed wallpapers, glass panels |
| `Model.kt`, `Favorites.kt` | Installed apps, favorites, recents, hidden apps, search |
| `Links.kt` | Every screen of the TV that the launcher opens |
| `HomeService.kt`, `HomeGuard.kt`, `HomeCover.kt`, `LastScreen.kt`, `BootNudgeActivity.kt` | The Home helper |

Kotlin, Jetpack Compose and `androidx.tv:tv-material`. No other libraries at run time.

## Build

You need JDK 17 and the Android SDK with platform 36 and build-tools 36.0.0. Set `ANDROID_HOME` to the SDK folder, or write `sdk.dir=<SDK folder>` in a file named `local.properties`. The first build downloads Gradle and the libraries.

```bash
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

The result is `app/build/outputs/apk/release/app-release.apk`. Install it with `tools/install.sh <TV>`. Raise `versionCode` in `app/build.gradle.kts` for every update; Android refuses a lower one.

## Permissions

| Permission | Why |
|---|---|
| `ACCESS_NETWORK_STATE` | Shows whether the TV is online |
| `REQUEST_DELETE_PACKAGES` | Opens Android's own uninstall question |
| Accessibility service | Enabled by you. Only learns which window opened |
