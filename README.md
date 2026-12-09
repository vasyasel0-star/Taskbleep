# Taskbleep

Available for **Forge, Fabric and NeoForge**:

| Loader   | Minecraft versions                          |
|----------|---------------------------------------------|
| Forge    | 1.12.2, 1.16.5, 1.18.2, 1.19.2, 1.20.1      |
| Fabric   | 1.18.2, 1.19.2, 1.20.1, 1.21.1, 26.1, 26.2, 26.3 |
| NeoForge | 1.21.1, 26.1, 26.2, 26.3                    |

Fabric needs **Fabric API**; **Mod Menu** is optional (adds the *Configure* button).

Client-side mod. When Minecraft is minimized / alt-tabbed it **flashes the taskbar icon**
(dock bounce on macOS) and plays a **sound** when something important happens.
Works on any server, needs nothing on the server side, gives no gameplay advantage.

## Alerts
- A new player comes within N blocks (radius 5-256, default 50) + **whitelist**
- **Hostile mobs** (any `Enemy`: zombies, skeletons, creepers...) come within N blocks (radius 5-256, own setting, default 32)
- You are **AFK** (idle for N seconds): alerts also work while the game is focused (can be turned off)
- Your name / custom keywords appear in chat
- Low health, damage taken, death
- Inventory full, low food, low item durability
- Disconnect / kick
- When you return, a chat summary lists everything you missed

## Custom sound
Drop `.ogg`, `.mp3` or `.wav` files into `.minecraft/taskbleep/` (the folder is created on first launch).
Press *Rescan folder*, then `Config -> Sound -> Sound = Custom file` and pick the file (no resource-pack reload needed; files are decoded and played by the mod itself, long files are cut to 60 s). MP3 decoding uses JLayer (LGPL), bundled in the jar.

## Settings
`Mods -> Taskbleep -> Config` (tabs: General / Sound / Players / Mobs / Events / Whitelist, tooltips on every option),
or `/taskbleep config`, or bind a key in Controls (`Taskbleep` category).
On Fabric the *Config* button in the mod list comes from [Mod Menu](https://modrinth.com/mod/modmenu) (optional);
without it use the command or the key.

## Commands (client-side)
```
/taskbleep test                     alert in 5 s (minimize the game to see it)
/taskbleep toggle
/taskbleep config
/taskbleep whitelist add <name>
/taskbleep whitelist remove <name>
/taskbleep whitelist list
/taskbleep whitelist nearby         whitelist everyone in range right now
/taskbleep whitelist clear
```

## Performance
- Focused window: one float copy per tick, nothing else.
- Unfocused: health/death O(1) per tick; player/inventory/durability scans once per
  `scanIntervalTicks` (default 20 = once a second, configurable up to 5 s).
- No packets, no rendering. (Fabric 1.18.2 / 1.19.2 use one tiny mixin; every other version has none.)

## Build
Every loader/version is its own Gradle project (`forge-1.20.1`, `fabric-1.21.1`, `neoforge-26.2`, ...).
Needed JDK / Gradle per target are listed in `.github/workflows/build.yml`
(JDK 17 for 1.18-1.20, 21 for 1.21, 25 for 26.x; Forge 1.12.2 / 1.16.5 also need JDK 8).

```
cd fabric-1.21.1
gradle build          # jar in build/libs/
```

GitHub: push the repo, open **Actions -> Build Taskbleep**, download `taskbleep-all-jars`
(all versions) or a single `taskbleep-<loader>-<version>` artifact.

Release: `git tag v1.1.0 && git push --tags` -> after all builds pass, every jar is attached to a GitHub Release.

## Notes
The client only knows players the server sends it (about your view distance, ~64 blocks
by default), so a radius above that only works where the server tracks players farther away.
