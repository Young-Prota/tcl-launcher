# Compatibility

## Tested on

One TV: TCL Q7 (Q77K, device G08) with Google TV, Android 14, a 32-bit MediaTek MT9653, 2.34 GiB of usable memory and a 4K panel on which apps draw at 1080p. Everything below about other TVs is an expectation, not a test result.

| TV | Expectation |
|---|---|
| The same TCL Q7 on Android 14 | Works, tested |
| Other TCL Google TVs with Android 14 or newer | Likely, untested. Auto-start and HDMI depend on TCL's software |
| Google TVs from other brands, Android 14 or newer | Untested. Apps and search should work. The HDMI entries will not: they open TCL's apps |
| Android TV with the older home screen (`com.google.android.tvlauncher`) | Home will not open the launcher |
| Android 13 or older | Cannot be installed |
| Fire TV, Roku, webOS, Tizen, Apple TV | Not supported |
| Phones and tablets | Not supported |

## Works on the tested TV

- Home opens the launcher, also from other apps and from Google TV.
- It returns after standby and after a full restart.
- The remote's app buttons keep working, because Google TV stays enabled.

## Known limitations

- **Google TV is still there.** The launcher opens on top of it. On Home, Google's screen is covered by the wallpaper; a faint frame can still show.
- **Google or TCL updates can break it.** If Google renames its home screen, Home opens Google TV until `HomeGuard.kt` is changed. A TCL system update could reset auto-start.
- **Force stop switches the Home helper off** until it is enabled again.
- **Press Home and an app button within about a quarter of a second** and the launcher can win over the app.
- **Recents** only lists apps opened from the launcher.
- **Hidden apps** are hidden only in the launcher, and its search still finds them. Google TV and the remote's buttons can still open them.
- **HDMI status** only says whether something is plugged in, as the TV reports it. It does not say whether a picture arrives. A device name appears only if the device announces itself and the TV passes the name on. The name of a sound bar is never available to the launcher.
- **Uninstall** only appears for apps Android can remove. Apps that came with the TV can be hidden instead.
- **Smoothness:** single moves run at 60 frames per second on the tested TV. In very fast automated scrolling, roughly 2% to 16% of frames were late, depending on what else the TV was doing. An installation that was not compiled stutters clearly.
- **Languages:** English and Spanish. Other languages show English. App names come from the apps, and words inside their banners are pictures.
- **No automatic updates.** The app has no internet access.

## Not tested

- The picture from a real device on HDMI 1 to 3, plugging a device in or out while Inputs is open, and a device name on an HDMI card.
- Changing the TV's language while the launcher is running.
- Updating from the released 0.16 to 1.0 on a TV. Both have the same app name and key, and the saved data has the same format. On the tested TV, which uses a development key, updates kept everything.
- The microphone button and Google Assistant. The launcher does not touch them.
- Several Google TV profiles, and kids' profiles.
- `tools/install.sh` in this shared form was only checked on a computer. The commands inside it are the ones used on the tested TV.

## Android's developer verification

Google is introducing checks for apps from unverified developers on certified Android devices. They began on 30 September 2026 in Brazil, Indonesia, Singapore and Thailand and are planned worldwide for 2027. Google says installing with `adb`, as this guide does, remains possible. Opening the APK from a file manager on the TV may be blocked or delayed. How this applies to Google TV was not checked. See [Google's explanation](https://support.google.com/android-developer-console/answer/16561738).
