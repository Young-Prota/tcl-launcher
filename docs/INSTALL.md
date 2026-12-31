# Install

Read [Compatibility](COMPATIBILITY.md) and [Recovery](RECOVERY.md) first. Allow about 15 minutes.

## You need

- A TCL TV with Google TV and **Android 14 or newer**. Android refuses the installation on older versions.
- A computer on the same network with `adb`, from Google's [Platform-Tools](https://developer.android.com/tools/releases/platform-tools).
- `tcl-launcher-v1.0.apk` from this repository's release, or your own build (see [How it works](HOW_IT_WORKS.md)).

Check the download against the SHA-256 value in the release notes: `shasum -a 256 <file>` on a Mac, `sha256sum <file>` on Linux, `certutil -hashfile <file> SHA256` on Windows.

In all commands, replace `<TV>` with your TV's address and port, for example the address shown under Settings > Network followed by `:5555`.

## 1. Connect to the TV

1. On the TV, open Settings > System > About and press OK seven times on the Android TV OS build. Developer options appears under System.
2. In Developer options, turn on network, wireless or USB debugging, whichever your TV offers.
3. Connect and accept the question on the TV:

   ```bash
   adb connect <TV>
   ```

   If the TV shows a pairing code instead, run `adb pair <address:port shown with the code>` first, then connect to the port shown on the main wireless debugging screen.

4. Check the Android version and the home screen:

   ```bash
   adb -s <TV> shell "getprop ro.build.version.release; cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
   ```

   The answer must be 14 or higher, and `com.google.android.apps.tv.launcherx/.home.HomeActivity`. With another home screen the launcher still opens as an app, but the Home button will not bring it up.

## 2. Install the launcher

On a Mac or Linux:

```bash
tools/install.sh <TV> path/to/tcl-launcher-v1.0.apk
```

On Windows, or by hand. The second command compiles the app; without it, scrolling stutters:

```bash
adb -s <TV> install -r tcl-launcher-v1.0.apk
adb -s <TV> shell cmd package compile -m speed -f dev.prota.launcher
```

You can already open "Launcher" from the TV's app list and try it.

## 3. Let Home open the launcher

See which accessibility services are on:

```bash
adb -s <TV> shell settings get secure enabled_accessibility_services
```

- **The answer is `null` or empty:**

  ```bash
  adb -s <TV> shell "settings put secure enabled_accessibility_services dev.prota.launcher/dev.prota.launcher.HomeService; settings put secure accessibility_enabled 1"
  ```

- **The answer names other services:** the next command replaces the whole list, so put yours first, separated by a colon:

  ```bash
  adb -s <TV> shell "settings put secure enabled_accessibility_services '<current answer>:dev.prota.launcher/dev.prota.launcher.HomeService'; settings put secure accessibility_enabled 1"
  ```

Or, on the TV: Settings > Accessibility > "Launcher: open on Home" ("Launcher: abrir en Inicio" in Spanish).

Press Home. The launcher should open.

## 4. Let it start with the TV

TCL blocks other makers' apps from starting by themselves. Without this step, Home may open Google TV again after a restart. The last command saves the change:

```bash
adb -s <TV> shell "appops set dev.prota.launcher AUTO_START allow; appops set dev.prota.launcher ASSOC_START allow; appops write-settings"
```

On a TV from another brand these two settings may not exist, and the command then reports an error. Skip the step there.

Restart the TV once, wait up to a minute, and check that the launcher comes up.

## 5. Finish

Turn debugging off again in Developer options if you do not need it.

## Updates

Run step 2 again with the new APK, also from version 0.16. Favorites, recents and hidden apps stay. If Home opens Google TV afterwards, restart the TV once.

An update must be signed with the same key as the installed app. If Android reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the two were signed by different people: uninstall the old one first, then repeat steps 2 to 4. That erases favorites, recents and hidden apps.

**Never use "Force stop" on the launcher.** Android then switches the Home helper off, and step 3 is needed again.
