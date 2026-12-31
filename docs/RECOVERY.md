# Recovery: getting Google TV back

The launcher never disables, removes or replaces Google TV, so every way below ends at a working home screen.

**Open Google TV once:** in the launcher, Settings > Open Google TV.

## Go back to Google TV

Any one of these is enough:

1. **On the TV:** Settings > Accessibility > "Launcher: open on Home" > off. The launcher stays installed as an ordinary app.
2. **On the TV:** Settings > Apps > Launcher > Uninstall.
3. **From a computer:**

   ```bash
   adb -s <TV> uninstall dev.prota.launcher
   ```

Then press Home. The remote's settings button also opens the TV's settings if you cannot get there from the launcher.

These follow from how Android works, but they were not each run with the launcher on the tested TV.

## Undo only the settings from the installation

See the list first:

```bash
adb -s <TV> shell settings get secure enabled_accessibility_services
```

If only the launcher is in it:

```bash
adb -s <TV> shell "settings delete secure enabled_accessibility_services; settings put secure accessibility_enabled 0"
```

If it names other services too, write the list back without the launcher:

```bash
adb -s <TV> shell "settings put secure enabled_accessibility_services '<the other services>'"
```

Undo auto-start:

```bash
adb -s <TV> shell "appops set dev.prota.launcher AUTO_START default; appops set dev.prota.launcher ASSOC_START default; appops write-settings"
```

## Problems

| Problem | What to do |
|---|---|
| Home opens Google TV | Turn the helper on again: [Install](INSTALL.md), step 3. "Force stop" switches it off |
| Home opens Google TV after a restart | Wait two minutes, press Home. If it stays, repeat step 4, then step 3 |
| Home opens Google TV since a TV update | Check the name of Google's home screen with the last command of step 1. If it changed, see "Other TVs" in [Customize](CUSTOMIZE.md) |
| Scrolling stutters | Run the compile command in step 2, then restart the TV |
| An app is missing | Settings > Hidden apps: press OK on it and choose Restore app |
| `adb` finds no TV | Wake the TV with the remote. Its network switches off in standby |
| Nothing responds | Unplug the TV for a minute. Then use way 1 or 2 above |

## Do not

- **Do not disable or uninstall Google's launcher or TCL's packages.** The remote's YouTube, Netflix, Prime Video and TV buttons depend on Google's launcher, and one TCL owner reported needing a factory reset after disabling it.
- Do not use "Force stop" on the launcher.
