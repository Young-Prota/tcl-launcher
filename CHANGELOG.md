# Changelog

## 1.0, 30 December 2026

First stable release. It updates 0.16 and keeps favorites, recents and hidden apps.

**New**

- Search also finds hidden apps, after the visible ones and marked "Hidden". Opening one leaves it hidden and out of Recents.
- Inputs shows a card for each HDMI port with its real connection status, and the device name when the TV gives one.
- Hidden apps are shown in the same grid as All apps, with an empty state. OK opens a menu with "Restore app" and "Cancel".

**Changed**

- Back works the same everywhere: it closes the keyboard or menu, then goes to the section in the sidebar, then to Apps.
- Entering a section always starts at its first item, scrolled to the top.
- Entering Search opens the keyboard at once. After Back closes it, it stays closed.

**Fixed**

- The date and clock use the language of the texts. A TV in an unsupported language showed English texts with a date in its own language.

The [known limitations](docs/COMPATIBILITY.md#known-limitations) are listed in the compatibility guide.

## 0.16, 29 December 2026

First shared version: Favorites, Recents and All apps, search, settings, inputs and network, hidden apps, four timed wallpapers, and opening on Home, after standby and after a restart.
