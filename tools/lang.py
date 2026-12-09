"""Generates ru_ru.json and en_us.json from ONE table, so the two files never drift apart.

Usage: python3 tools/lang.py mc-1.20.1/resources/assets/dogear/lang [more dirs...]
Every row is  key: (Russian, English).  Placeholders {open} {quick} {check} {mark} {hide} are replaced
in the game by the key currently bound to that action.
"""
import json, sys

rows = {
 # notebooks and lines
 "new_note": ("Заметка", "Note"), "new": ("Новый", "New"),
 "tab_world": ("Этот мир", "This world"), "tab_global": ("Общие", "Global"),
 "empty": ("Нажми + Новый", "Press + New"), "undo": ("Вернуть", "Undo"),
 "collapse": ("Свернуть", "Collapse"), "close": ("Закрыть", "Close"), "resize": ("Тяни: размер", "Drag to resize"),
 "rename": ("Переименовать", "Rename"), "pin": ("Закрепить на экране", "Pin to screen"),
 "bookmark": ("Закладка (наверх)", "Bookmark"), "draft": ("Черновик", "Draft"), "color": ("Цвет", "Color"),
 "numbered": ("Нумерация пунктов", "Numbering"), "sort": ("Сортировать по приоритету", "Sort by priority"),
 "coords": ("Вставить координаты", "Insert position"), "delete": ("Удалить блокнот", "Delete note"),
 "priority": ("Приоритет", "Priority"), "delete_line": ("Удалить пункт", "Delete line"),
 "add_line": ("Новый пункт", "New line"), "smaller": ("Меньше", "Smaller"), "bigger": ("Больше", "Bigger"),
 "opacity": ("Прозрачность", "Opacity"), "unpin": ("Открепить", "Unpin"),
 "toggle_list": ("Список блокнотов", "Note list"), "menu": ("Меню", "Menu"),
 "pin_short": ("На экран", "Pin"), "unpin_short": ("Убрать", "Unpin"),
 "switch_tab": ("Мир / общие", "World / global"), "add_short": ("Пункт", "Line"),
 "placeholder": ("пиши тут...", "type here..."), "line_menu": ("Действия", "Actions"),
 "prio3": ("Срочно", "Urgent"), "prio2": ("Важно", "Important"), "prio1": ("Потом", "Later"), "prio0": ("Без метки", "No mark"),
 "indent_in": ("Сделать подпунктом", "Indent"), "indent_out": ("Убрать отступ", "Outdent"),
 "move_up": ("Выше", "Move up"), "move_down": ("Ниже", "Move down"), "copy": ("Копировать", "Copy"),
 "book_bigger": ("Книжка крупнее", "Bigger book"), "book_smaller": ("Книжка мельче", "Smaller book"),
 "open_in_book": ("Открыть в книжке", "Open in book"),
 "widget_hint": ("Тяни; ПКМ - меню; Ctrl+колесо - размер", "Drag; right-click menu; Ctrl+wheel size"),
 "marked": ("Координаты записаны", "Position saved"),
 # search
 "search": ("Поиск по всем блокнотам", "Search all notebooks"),
 "search_placeholder": ("Поиск по всем блокнотам...", "Search all notebooks..."),
 "search_help": ("Ищет по названиям и пунктам всех блокнотов: этого мира и общих. Enter открывает найденное, стрелки выбирают.",
                 "Searches titles and lines of every notebook: this world and the global ones. Enter opens the result, arrows pick."),
 "search_none": ("Ничего не найдено", "Nothing found"),
 "search_close": ("Закрыть поиск", "Close search"),
 "search_title_hit": ("(совпало название)", "(title match)"),
 # quick note and check key
 "quick_title": ("Быстрые заметки", "Quick notes"),
 "quick_label": ("Быстрая заметка", "Quick note"),
 "quick_placeholder": ("Напиши и нажми Enter...", "Type and press Enter..."),
 "quick_saved": ("Записано в", "Saved to"),
 "check_done": ("Отмечено", "Checked"), "check_undo": ("Снято", "Unchecked"),
 "check_none": ("Нечего отмечать (закрепи блокнот на экране)", "Nothing to check (pin a notebook to the screen)"),
 "undo_none": ("Нечего снимать", "Nothing to uncheck"),
 # settings
 "settings": ("Настройки", "Settings"), "settings_title": ("Dogear: настройки", "Dogear settings"),
 "set_cover": ("Цвет обложки", "Cover color"), "set_font": ("Размер шрифта", "Font size"),
 "set_opacity": ("Прозрачность виджетов", "Widget opacity"),
 "set_sounds": ("Звуки", "Sounds"), "set_volume": ("Громкость", "Volume"),
 "set_anim": ("Анимация страниц", "Page animation"), "set_tips": ("Показать подсказки", "Show tips again"),
 "on": ("Вкл", "On"), "off": ("Выкл", "Off"), "done": ("Готово", "Done"),
 # item goals
 "goal_held": ("Цель: предмет в руке", "Goal: item in hand"),
 "goal_more": ("Цель больше", "Goal up"), "goal_less": ("Цель меньше", "Goal down"),
 "goal_remove": ("Убрать цель", "Remove goal"),
 "goal_reached": ("Цель достигнута", "Goal reached"),
 "set_theme": ("Тема", "Theme"), "set_autolog": ("Журнал мира", "World log"), "tips": ("Подсказки для новичков", "Beginner tips"),
 "theme_leather": ("Кожаный", "Leather"), "theme_notes": ("Заметки", "Notes"), "theme_graphite": ("Графит", "Graphite"),
 "theme_blueprint": ("Чертёж", "Blueprint"), "theme_parchment": ("Пергамент", "Parchment"), "theme_terminal": ("Терминал", "Terminal"),
 "theme_pastel": ("Пастель", "Pastel"), "theme_obsidian": ("Обсидиан", "Obsidian"),
 # copy, world log
 "copy_note": ("Копировать блокнот", "Copy notebook"), "copied": ("Пункт скопирован", "Line copied"),
 "copied_note": ("Блокнот скопирован:", "Notebook copied:"),
 "auto_title": ("Журнал мира", "World log"), "auto_saved": ("Журнал", "Log"), "auto_death": ("Смерть", "Death"),
 "s.village": ("Деревня", "Village"), "s.pillager_outpost": ("Застава разбойников", "Pillager outpost"),
 "s.mansion": ("Особняк", "Woodland mansion"), "s.monument": ("Подводная крепость", "Ocean monument"),
 "s.stronghold": ("Крепость", "Stronghold"), "s.mineshaft": ("Шахта", "Mineshaft"),
 "s.desert_pyramid": ("Пустынный храм", "Desert temple"), "s.jungle_pyramid": ("Храм в джунглях", "Jungle temple"),
 "s.igloo": ("Иглу", "Igloo"), "s.swamp_hut": ("Хижина ведьмы", "Witch hut"), "s.shipwreck": ("Кораблекрушение", "Shipwreck"),
 "s.ocean_ruin": ("Подводные руины", "Ocean ruins"), "s.buried_treasure": ("Закопанный клад", "Buried treasure"),
 "s.ruined_portal": ("Разрушенный портал", "Ruined portal"), "s.ancient_city": ("Древний город", "Ancient city"),
 "s.trail_ruins": ("Тропические руины", "Trail ruins"), "s.fortress": ("Незер-крепость", "Nether fortress"),
 "s.bastion_remnant": ("Бастион", "Bastion remnant"), "s.nether_fossil": ("Незер-ископаемое", "Nether fossil"),
 "s.end_city": ("Город Энда", "End city"),
 "set_author": ("Автор: stx-mods", "Author: stx-mods"),
 # first-run tips
 "tour_title": ("Подсказка", "Tip"), "tour_next": ("Далее", "Next"), "tour_skip": ("Пропустить", "Skip"), "tour_done": ("Понятно", "Got it"),
 "tour_rmb": ("Правая кнопка мыши открывает меню: по пункту, по блокноту в списке и по виджету на экране.",
              "Right-click opens a menu: on a line, on a notebook in the list and on a widget on the screen."),
 "tour_wheel": ("Ctrl + колесо мыши над книжкой или виджетом меняет их размер. Можно и тянуть за уголок страницы.",
                "Ctrl + mouse wheel over the book or a widget changes its size. You can also drag the page corner."),
 "tour_pin": ("Кнопка «На экран» закрепляет блокнот виджетом. Его можно таскать за шапку.",
              "The Pin button puts a notebook on the screen as a widget. Drag it by its header."),
 "tour_search": ("Лупа в шапке книжки ищет сразу по всем блокнотам: и этого мира, и общим.",
                 "The magnifier in the book header searches all notebooks at once: this world and the global ones."),
 "tour_goals": ("Цели по предметам: возьми предмет в руку, ПКМ по пункту - «Цель: предмет в руке». Или впиши «@iron_ingot 64»: счётчик сам считает инвентарь и отметит пункт.",
                "Item goals: hold an item, right-click a line and pick \"Goal: item in hand\". Or type \"@iron_ingot 64\": the counter reads your inventory and ticks the line for you."),
 "tour_keys": ("Клавиши: {open} - книжка, {quick} - быстрая заметка, {check} - отметить следующий пункт на виджете (Shift - снять), {mark} - записать координаты.",
               "Keys: {open} opens the book, {quick} adds a quick note, {check} ticks the next item on a widget (Shift: untick), {mark} saves your coordinates."),
 "tour_enter": ("В заметке: Enter - новый пункт, Tab - подпункт, Shift+Tab - убрать отступ, Ctrl+V - вставить текст. Галочка слева отмечает пункт.",
                "Inside a note: Enter adds a line, Tab makes a sub-item, Shift+Tab removes the indent, Ctrl+V pastes text. The box on the left ticks a line."),
 "tour_quick": ("{quick} открывает маленькое поле: напиши мысль, нажми Enter, и она попадёт в блокнот «Быстрые заметки». Книжку открывать не нужно.",
                "{quick} opens a small field: type a thought, press Enter and it lands in the \"Quick notes\" notebook. No need to open the book."),
 "tour_coords": ("Кнопка XYZ внизу заметки вставляет твои координаты. Клавиша {mark} делает то же самое, не открывая книжку.",
                 "The XYZ button at the bottom of a note inserts your coordinates. The {mark} key does the same without opening the book."),
 "tour_prio": ("ПКМ по пункту задаёт приоритет: срочное красным, важное жёлтым. В меню блокнота «Сортировать» поднимает срочное наверх, а выполненное опускает вниз.",
               "Right-click a line to set its priority: urgent is red, important is yellow. \"Sort by priority\" in the notebook menu lifts urgent lines up and drops finished ones down."),
 "tour_world": ("Кнопка над списком блокнотов переключает «Этот мир» и «Общие». Блокноты мира видны только в нём, общие - везде.",
                "The button above the notebook list switches between \"This world\" and \"Global\". World notebooks stay in their world, global ones follow you everywhere."),
 "tour_copy": ("Наведи на пункт или блокнот: появится значок копирования. Он кладёт в буфер пункт или весь блокнот целиком, чтобы отправить другу.",
               "Hover a line or a notebook and a copy icon appears. It puts the line or the whole notebook on your clipboard so you can send it to a friend."),
 "tour_auto": ("В каждом мире мод сам ведёт блокнот «Журнал мира»: туда попадают найденные деревни и другие структуры, а также место твоей смерти. Отключается в настройках.",
               "In every world the mod keeps a \"World log\" notebook on its own: villages and other structures you find go there, and so does the place you died. You can turn it off in the settings."),
 "tour_themes": ("В настройках есть 8 тем оформления: от кожаной книжки до тёмного минимализма. А вопрос в шапке книжки снова покажет все подсказки.",
                 "The settings hold 8 visual themes, from the leather book to dark minimalism. The question mark in the book header replays all these tips."),
 "hud_hint": ("Dogear: {open} - блокнот, {quick} - быстрая заметка", "Dogear: {open} opens the notebook, {quick} adds a quick note"),
}
keys = {
 "key.categories.dogear": ("Dogear (блокнот)", "Dogear"),
 "key.dogear.open": ("Открыть книжку", "Open notebook"),
 "key.dogear.hide": ("Скрыть/показать виджеты", "Toggle widgets"),
 "key.dogear.mark": ("Записать координаты", "Save position"),
 "key.dogear.quick": ("Быстрая заметка", "Quick note"),
 "key.dogear.check": ("Отметить следующий пункт (Shift - снять)", "Check next item (Shift: uncheck)"),
}
for i, name in enumerate(("ru_ru", "en_us")):
    d = {"dogear." + k: v[i] for k, v in rows.items()}
    d.update({k: v[i] for k, v in keys.items()})
    for out in sys.argv[1:]:
        with open(f"{out}/{name}.json", "w", encoding="utf-8") as f:
            json.dump(d, f, ensure_ascii=False, indent=2)
            f.write("\n")
