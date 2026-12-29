# Earlier design work

The app uses the four timed wallpapers made from `references/`. This folder keeps what came before:

| File | Contents |
|---|---|
| `wallpaper/wallpaper-3840x2160.jpg` | The first wallpaper, replaced by the timed ones |
| `wallpaper/drafts/` | Its three compositions; C became the first wallpaper |
| `mockups/home.html` and its capture | The first layout idea. The built launcher looks different, see [docs/DESIGN.md](../docs/DESIGN.md) |

`python3 tools/compose_wallpaper.py` rebuilds the first wallpaper and its drafts from `references/pexels-eberhardgross-2098427.jpg`. Icons and the app banner are vector files in `app/src/main/res/drawable/`.
