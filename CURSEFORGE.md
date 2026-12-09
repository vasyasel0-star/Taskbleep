# Dogear — описание для CurseForge

Иконка проекта: `curseforge/icon.png` (512×512). Копия поменьше: `curseforge/icon-256.png`.
Внутри мода иконка лежит как `mc-1.20.1/resources/logo.png`, автор `stx-mods` прописан в `mods.toml` и `fabric.mod.json`.

## Название
Dogear

## Краткое описание (Summary, до 250 символов)
Client-side in-game notebook: checklists, live item goals that count your inventory, one-key quick notes, world log, search, 8 themes, and pinnable HUD widgets.

## Категории и теги
Основная: **Utility & QoL** (или Miscellaneous). Теги: `notes`, `notebook`, `todo`, `checklist`, `hud`, `client-side`, `quality of life`.

## Версии
Minecraft `1.16.5`, `1.19.2`, `1.20.1`, `1.21.1`, `26.1`, `26.2`, `26.3` · **Forge**, **NeoForge** & **Fabric** (для Fabric нужен Fabric API). Только клиент: на сервер ставить не нужно. Языки: English, Русский.

## Описание (вставляй в редактор CurseForge, режим Source/HTML)

```html
<h1 align="center">Dogear</h1>
<p align="center"><b>A clean, client-side in-game notebook.</b><br>Checklists · live item goals · quick notes · world log · search · 8 themes · HUD widgets</p>
<p align="center"><i>Client-side only · Forge, NeoForge &amp; Fabric (1.16.5 – 26.3) · English &amp; Russian · by stx-mods</i></p>

<h2>What is Dogear?</h2>
<p>Dogear is an in-game notebook that lives right in your UI. Write down base coordinates, build plans, and resource checklists, track item goals straight from your inventory, and pin any notebook to the screen as a sleek HUD widget. No server install, no items, no crafting.</p>

<h2>Features</h2>
<ul>
<li><b>Live Item Goals.</b> Hold an item, right-click a line and pick "Goal: item in hand", or type <code>@iron_ingot 64</code>. Dogear counts your inventory and off-hand in real time, shows <code>37/64</code> with a progress bar, and auto-ticks the line when complete.</li>
<li><b>Quick Note (J).</b> Press one key, type a note, press Enter, and keep playing. Everything lands in your "Quick notes" notebook.</li>
<li><b>Tick Without Opening (V / Shift+V).</b> Press V to tick the next item on your pinned widget, or Shift+V to undo.</li>
<li><b>World Log.</b> Automatically logs discovered structures (villages, strongholds, temples, etc. in singleplayer) and death coordinates. Toggleable in settings.</li>
<li><b>Pinnable HUD Widgets.</b> Pin any notebook on screen, drag it anywhere, resize with Ctrl + mouse wheel, adjust opacity, or hide with H.</li>
<li><b>Search All Notebooks (Ctrl+F).</b> Click the magnifier on the cover to search titles and lines across world and global notebooks.</li>
<li><b>8 Built-in Themes.</b> Leather, Notes, Graphite, Blueprint, Parchment, Terminal, Pastel, and Obsidian, plus custom cover colors, font size, sounds, and page-turn animation.</li>
<li><b>Smart Checklists.</b> Sub-items (Tab / Shift+Tab), priorities (urgent / important / later), sorting, drafts, bookmarks, clipboard copy, and undo for deleted lines/notes.</li>
<li><b>Coordinates in One Key (B).</b> Saves your current XYZ and dimension straight into a notebook.</li>
<li><b>Per-World, Per-Server &amp; Global.</b> Each singleplayer world and server keeps its own notebooks, while global ones follow you everywhere.</li>
</ul>

<h2>Controls (all rebindable)</h2>
<table>
<tr><td><b>N</b></td><td>Open the notebook (or click the book icon in the Pause menu)</td></tr>
<tr><td><b>J</b></td><td>Quick note</td></tr>
<tr><td><b>V</b> / <b>Shift+V</b></td><td>Tick the next item on a widget / untick the last one</td></tr>
<tr><td><b>B</b></td><td>Save your coordinates</td></tr>
<tr><td><b>H</b></td><td>Show or hide HUD widgets</td></tr>
<tr><td><b>Ctrl+F</b></td><td>Search all notebooks</td></tr>
<tr><td>Right-click</td><td>Context menu on a line, notebook, or widget</td></tr>
<tr><td>Ctrl + wheel</td><td>Resize the book or a HUD widget</td></tr>
</table>

<h2>Dependencies</h2>
<ul>
<li><b>Forge / NeoForge:</b> None.</li>
<li><b>Fabric:</b> Requires <b>Fabric API</b> for your Minecraft version.</li>
</ul>

<h2>Where are my notes?</h2>
<p>Plain JSON files with automatic <code>.bak</code> backups: <code>saves/&lt;world&gt;/dogear/notes.json</code> for singleplayer, <code>config/dogear/servers/&lt;address&gt;.json</code> for servers, <code>config/dogear/global.json</code> for global notebooks, and <code>config/dogear/settings.json</code> for settings.</p>

<h2>FAQ</h2>
<p><b>Do I need it on the server?</b> No, Dogear is 100% client-side.<br>
<b>Does it count items in chests?</b> No, only your inventory and off-hand.<br>
<b>Can I use it in a modpack?</b> Yes! Dogear is licensed under the MIT License.</p>

<p>Made by <b>stx-mods</b>. Bug reports and ideas are welcome in the comments!</p>
```

## Описание по-русски (для второго блока / комментария)

**Dogear — красивый блокнот прямо в игре.** Списки дел, цели по предметам с автоподсчётом инвентаря, быстрая заметка одной клавишей, поиск по всем блокнотам и виджеты на экране. Только клиент, ставить на сервер не нужно.

- **Цели по предметам:** возьми предмет в руку, ПКМ по пункту → «Цель: предмет в руке», или впиши `@iron_ingot 64`. Мод считает инвентарь, показывает `37/64` и полоску, а когда цель собрана, сам ставит галочку.
- **Быстрая заметка:** J → поле → Enter.
- **Галочка без книжки:** V отмечает следующий пункт на виджете, Shift+V снимает.
- **Поиск:** маленькая лупа на обложке ищет по всем блокнотам мира и общим.
- **Виджеты:** закрепи блокнот на экране, таскай, меняй размер Ctrl + колесо, настраивай прозрачность.
- **Списки:** подпункты, нумерация, приоритеты, сортировка, черновики, закладки, цвета, отмена удаления.
- **Настройки:** цвет обложки, шрифт, прозрачность, звуки, анимация. Открываются из книжки и из списка модов.
- Автор: **stx-mods**.

## Список изменений (Changelog для файла 1.4.0)
- New: item goals (`@item amount`, "Goal: item in hand"), counted from the inventory, auto-ticked, with progress bar and sound.
- New: search across all notebooks (magnifier in the book header).
- New: quick note key (J) and "tick next item" key (V, Shift+V to undo).
- New: settings window (cover colour, font size, widget opacity, sounds, page animation), also reachable from the Mods screen.
- New: first-launch tips, page-turn sound and animation.
- New: full English and Russian translation.
- New: mod icon, author credit.

## Что сделать перед публикацией
1. Сделать 4–6 настоящих скриншотов из игры: книжка с целями и полоской, виджеты на экране, быстрая заметка, поиск, окно настроек. Мои тестовые картинки рисует не шрифт Minecraft, их для страницы лучше не брать.
2. Залить иконку `curseforge/icon.png` как логотип проекта.
3. Загрузить jar из Actions (`dogear-forge-1.20.1`, `dogear-fabric-1.20.1`), поставить отметки Forge / Fabric и Java 17.
4. Лицензию в `mods.toml` сейчас стоит «All Rights Reserved», при желании поменять на MIT и т.п.
