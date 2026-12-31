# Design

A restrained interface inspired by Apple TV and Liquid Glass, with much empty space. The app draws at 1920 × 1080, which is 960 × 540 dp.

## Layout

- A stationary sidebar with clock and date, Search, Apps, Settings, Inputs and Network. Apps opens first.
- Apps opens with its rows in the lower half, so the upper half shows the wallpaper. Rows then scroll over the full height, with the focused row in the middle. Moving sideways never scrolls vertically.
- Favorites, Recents and All apps. Empty sections are hidden. The Store is first in All apps and never in Recents.
- Hidden apps use the same grid as All apps. OK opens a menu with only "Restore app" and "Cancel". With none hidden, the screen says how to hide one.
- Search lists visible apps before hidden ones, which have "Hidden" under their name. Opening one leaves it hidden and out of Recents.
- Inputs are square cards on the app columns. A connected port has a small green dot; an empty one is dimmed but still opens. The status is only what the TV reports.
- Lists are transparent rows with icon, label and value. Only the focused row gets glass.
- Every element has a visible label.
- Holding OK opens the app menu. "Cancel" is always last and returns to the same app, like Back.
- Back goes one level at a time: keyboard, menu or Hidden apps, then the section's entry in the sidebar, then Apps in the sidebar.
- Entering a section from the sidebar starts at its first item, scrolled to the top. The search text and results stay.
- Entering Search opens the keyboard. After Back closes it, it stays closed until OK or until Search is entered again from another section.
- Every text comes from string resources. The date and clock use the language of the texts.

## Measurements

| Element | Value |
|---|---|
| App card | 112 × 63 dp, 14 dp corners, 22 dp apart, five per row |
| Focused card | Grows by 8%, with one 3 dp white outline on its edge. No gap, glow or second line |
| Sidebar | 172 dp wide, 28 dp corners |
| Base color | `#030405` |
| Darkening | 65% black in Search, Settings, Inputs and Network; up to 35% in Apps once rows scroll |
| Wallpaper change | 1.5 second crossfade |

## Wallpapers

| Local time | Photo |
|---|---|
| 5 AM to 9 AM | `references/5amto9am.jpg` |
| 9 AM to 5 PM | `references/9amto5pm.jpg` |
| 5 PM to 7 PM | `references/5to7pm.jpg` |
| 7 PM to 5 AM | `references/7pmto5am.jpg` |

They are cropped to 16:9 without stretching. The originals stay unchanged.

## Rendering rules

- 60 frames per second at 1080p.
- Glass uses pre-blurred images. No live blur: the tested TV does not support system blur and its graphics chip has little to spare.
- No continuous animations.
