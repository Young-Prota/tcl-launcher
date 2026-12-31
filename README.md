# TCL Launcher

An ad-free home screen for a TCL Google TV. Version 1.0 is the first stable release. It opens when you press Home, while Google TV stays installed and enabled underneath.

- **Apps:** Favorites, Recents (the last five) and All apps, with a menu on each app when you hold OK. Any app except the Store can be hidden.
- **Search:** installed apps, settings and the Play Store, with the TV's own keyboard. Hidden apps are found too, after the visible ones and marked "Hidden".
- **Inputs:** a card for each HDMI port, showing whether something is plugged in.
- **Settings and network:** short lists that open the TV's native screens.
- **Remote:** Back goes one level at a time, and every section opens at its first item.
- **Look:** four mountain wallpapers that change with the time of day, and glass panels made from pre-blurred images.
- **Languages:** English and Spanish, following the TV. Any other language shows English.

**Made for and tested on one TV only,** a TCL Q7 with Android 14. Read [Compatibility and known limitations](docs/COMPATIBILITY.md) before you install it on anything else.

**Download:** the signed APK, its checksum and the release notes are on the [releases page](https://github.com/Young-Prota/tcl-launcher/releases/latest). What changed is in the [changelog](CHANGELOG.md). The project is provided as is, without warranty.

| Guide | Contents |
|---|---|
| [Install](docs/INSTALL.md) | Requirements, first installation, updates |
| [Compatibility](docs/COMPATIBILITY.md) | What was tested, what will not work, known limitations |
| [Customize](docs/CUSTOMIZE.md) | Wallpapers, colors, sizes, texts, other TVs, signing |
| [Recovery](docs/RECOVERY.md) | Getting Google TV back. Read this before installing |
| [Design](docs/DESIGN.md) | Layout rules and measurements |
| [How it works](docs/HOW_IT_WORKS.md) | The Home helper, the code and the build |

## Privacy

The app has no internet permission, no microphone permission, no ads and no tracking. Favorites, recents and hidden apps are stored only on the TV.

The Home helper is an Android accessibility service. It receives the names of windows that open, so it can tell when Google's home appears. It cannot read the screen and receives no remote buttons. Google Assistant and the microphone button are left to the TV.

## Folders

| Folder | Contents |
|---|---|
| `app/` | The launcher's source code |
| `references/` | Original wallpaper photos |
| `design/` | First wallpaper, its drafts and the first mockup, see [design/README.md](design/README.md) |
| `tools/` | Install script and the scripts that make the wallpapers |

## Credits and license

Adapted code, libraries and photo credits are in [THIRD_PARTY.md](THIRD_PARTY.md). The rest of this project is publicly available to view and download, but it has no license yet, so it is not open source. This project is not affiliated with TCL or Google.
