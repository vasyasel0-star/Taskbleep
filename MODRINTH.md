# Dogear

**A clean, client-side in-game notebook for Minecraft.**  
Checklists · live item goals · quick notes · world log · search · HUD widgets

> **Client-side only** — no server install required, no items, no crafting.  
> **Supported versions:** `1.16.5`, `1.19.2`, `1.20.1`, `1.21.1`, `26.1`, `26.2`, `26.3` (**Forge**, **NeoForge**, **Fabric**).  
> **Languages:** English & Russian (`en_us`, `ru_ru`).

---

## Summary (for Modrinth / CurseForge)
`Client-side in-game notebook: checklists, live item goals that count your inventory, one-key quick notes, world log, search, 8 themes, and pinnable HUD widgets.`

---

## Features
- **Live Item Goals** — Hold an item, right-click a line → *"Goal: item in hand"*, or type `@iron_ingot 64`. Dogear tracks your inventory & off-hand in real time, renders a `37/64` progress bar, and auto-checks the item with a chime once complete.
- **Quick Note (`J`)** — Press `J`, type a note, press `Enter`, and keep playing. Saved straight to your *Quick notes* notebook.
- **Tick Without Opening (`V` / `Shift+V`)** — Press `V` to check off the next item on your pinned HUD widget, or `Shift+V` to undo.
- **World Log** — Automatically records discovered structures (villages, strongholds, temples, etc. in singleplayer) and your death coordinates. Can be toggled off in settings.
- **Pinnable HUD Widgets** — Pin any notebook on screen, drag it anywhere, resize with `Ctrl + Mouse Wheel`, adjust opacity, or collapse/hide with `H`.
- **Global Search (`Ctrl+F`)** — Click the magnifier on the cover to search titles and lines across both world-specific and global notebooks.
- **8 Built-in Themes** — Leather, Notes, Graphite, Blueprint, Parchment, Terminal, Pastel, and Obsidian (flat or book-style), plus customizable cover colors, font size, sounds, and page-turn animations.
- **Smart Checklists** — Sub-items (`Tab` / `Shift+Tab`), priorities (urgent / important / later), sorting, drafts, bookmarks, one-click copy to clipboard, and undo for deleted lines/notes.
- **One-Key Coordinates (`B`)** — Instantly save your current `XYZ` and dimension into a notebook.
- **Per-World, Per-Server & Global Storage** — Saved as clean, human-readable JSON with automatic `.bak` backups (`saves/<world>/dogear/notes.json`, `config/dogear/servers/<address>.json`, `config/dogear/global.json`).

---

## Controls (all rebindable)
| Key | Action |
|---|---|
| `N` | Open notebook (or click the book icon in the Pause menu) |
| `J` | Quick note |
| `V` / `Shift+V` | Check next item on widget / uncheck last |
| `B` | Save current coordinates |
| `H` | Show / hide HUD widgets |
| `Ctrl+F` | Search all notebooks |
| `Right-Click` | Context menu on a line, notebook, or widget |
| `Ctrl + Wheel` | Resize notebook or HUD widget |

---

## Dependencies
- **Forge / NeoForge:** No extra dependencies.
- **Fabric:** Requires **Fabric API** for your Minecraft version.

---

## License
MIT License — free to use in modpacks!
