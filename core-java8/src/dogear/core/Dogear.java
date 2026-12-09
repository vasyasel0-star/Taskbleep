package dogear.core;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Вся логика мода: окно книжки, виджеты, ввод. Ничего не знает о Minecraft. */
public class Dogear {
    private static final int ROW = 11;

    private final Host host;
    private final Shelf global;
    private Shelf world;
    private boolean globalTab;
    private Note selected;
    private final Ui ui = new Ui();

    private final Window win;
    private final Settings set;
    private static final int TX = 68;   // где в шапке начинается название
    private static final String[] TOUR = {"tour_rmb", "tour_wheel", "tour_pin", "tour_search", "tour_goals", "tour_keys", "tour_enter", "tour_quick",
            "tour_coords", "tour_prio", "tour_drag", "tour_world", "tour_copy", "tour_auto", "tour_themes"};

    // поиск, быстрая заметка (общее поле ввода), настройки, подсказки, перелистывание
    private boolean searching, quickMode, settingsOpen, settingsOnly;
    private String query = "", quickText = "";
    private int fcur, searchSel, searchScroll, searchVisible = 5, tour = -1;
    private final List<Object[]> hits = new ArrayList<>();   // {Note, Line или null для названия}
    private Line revealLine, hitLine;
    private long hitUntil, flipAt;
    private final java.util.ArrayDeque<Object[]> checked = new java.util.ArrayDeque<>();
    public boolean widgetsHidden;

    // редактирование: строка, заголовок (editLine == null) или ничего (editing == false)
    private boolean editing;
    private Line editLine;
    private Note editNote;
    private int cursor;

    private int scroll, listScroll, maxScroll, maxListScroll;
    private boolean followCursor;
    private final List<int[]> widgetBoxes = new ArrayList<>();
    private final List<Note> widgetNotes = new ArrayList<>();
    private final java.util.Map<Note, Integer> widgetScroll = new java.util.IdentityHashMap<>();

    // перетаскивание пунктов: зажал пункт и тянешь вверх/вниз (dragMode == 3)
    private Line dragLine;
    private Note dragLineNote;
    private int dragStartY, dropRow = -1, rowsTop, rowsScroll, rowsVisible;
    private boolean reordering;
    private long dragScrollAt;
    private final List<Integer> rowLines = new ArrayList<>();

    // быстрая заметка: куда писать (null = блокнот «Быстрые заметки»)
    private Note quickTarget;

    private Note drag;          // null при dragMode != 0 означает окно книжки
    private int dragMode, grabX, grabY;

    private Note trashNote;  private Shelf trashShelf;
    private Line trashLine;  private Note trashLineOwner;  private int trashIndex;

    private long openedAt, lastChange;
    private int screenW = 427, screenH = 240;
    private boolean closeRequested;

    public Dogear(Host host, Path configDir) {
        this.host = host;
        this.global = new Shelf(configDir.resolve("global.json"));
        this.win = Window.load(configDir.resolve("book.json"));
        this.set = Settings.load(configDir.resolve("settings.json"));
        Theme.apply(set.theme, set.cover);
    }

    // ---------- мир ----------

    public void enterWorld(Path file) {
        leaveWorld();
        world = new Shelf(file);
        globalTab = false;
        selected = null;
        if (set.autoLog) autoNote();
    }

    public void leaveWorld() {
        save();
        world = null;
        menu = null;
        stopEdit();
        selected = null;
        trashNote = null;
        trashLine = null;
        drag = null;
        dragMode = 0;
        widgetScroll.clear();
    }

    private Shelf shelf() { return globalTab || world == null ? global : world; }

    private List<Shelf> shelves() {
        List<Shelf> s = new ArrayList<>();
        s.add(global);
        if (world != null) s.add(world);
        return s;
    }

    private Shelf owner(Note n) { return world != null && world.notes.contains(n) ? world : global; }

    private void changed(Note n) {
        owner(n).touch();
        lastChange = System.currentTimeMillis();
    }

    public void save() {
        global.save();
        if (world != null) world.save();
        win.save();
        set.save();
    }

    /** Вызывать каждый тик: автосохранение через секунду после последней правки. */
    public void tick() {
        scanGoals();
        scanPlaces();
        if (lastChange != 0 && System.currentTimeMillis() - lastChange > 1000) {
            lastChange = 0;
            save();
        }
    }

    // ---------- журнал мира: места и смерти ----------

    private long lastPlaces;

    /** Журнал мира всегда первый в списке мира: создаётся при входе, а не в случайный момент. */
    private Note autoNote() {
        if (world == null) return null;
        Note n = null;
        for (Note c : world.notes) if (c.auto) { n = c; break; }
        if (n == null) {
            n = new Note();
            n.auto = true;
            n.title = host.tr("auto_title");
            world.notes.add(0, n);
            changed(n);
        } else if (world.notes.get(0) != n) {
            world.notes.remove(n);
            world.notes.add(0, n);
            changed(n);
        }
        return n;
    }

    /** Журнал виден, только пока он включён в настройках; записи при выключении не удаляются. */
    private boolean shown(Note n) { return !n.auto || set.autoLog; }

    /** Журнал без своего цвета: нейтральная метка, как обычный пункт дневника. */
    private int tab(Note n) { return n.auto ? Theme.FADED : Theme.TABS[n.color]; }

    private String title(Note n) { return n.auto ? host.tr("auto_title") : n.title; }

    private void toggleAutoLog() {
        set.autoLog = !set.autoLog;
        if (set.autoLog) autoNote();
        else if (selected != null && selected.auto) select(null);
    }

    private void autoAdd(String key, String label, String pos) {
        Note n = autoNote();
        if (n == null) return;
        if (key != null) {
            if (n.seen.contains(key)) return;
            n.seen.add(key);
            if (n.seen.size() > 2000) n.seen.remove(0);
        }
        n.lines.add(new Line(label + ": " + pos));
        changed(n);
        host.message(host.tr("auto_saved") + ": " + label);
    }

    private void scanPlaces() {
        if (!set.autoLog || world == null) return;
        long now = System.currentTimeMillis();
        if (now - lastPlaces < 2500) return;
        lastPlaces = now;
        for (String[] d : host.discoveries()) if (d != null && d.length >= 3) autoAdd(d[0], d[1], d[2]);
    }

    /** Игрок умер: координаты в журнал мира. */
    public void onDeath() {
        String p = host.position();
        if (set.autoLog && world != null && p != null) autoAdd(null, host.tr("auto_death"), p);
    }

    // ---------- действия ----------

    public void open() {
        openedAt = System.currentTimeMillis();
        closeRequested = false;
        quickMode = false;
        searching = false;
        settingsOpen = false;
        settingsOnly = false;
        if (!set.tourDone && tour < 0) tour = 0;
        snd("open");
    }

    /** Окно настроек само по себе (кнопка «Настройки» в списке модов): Готово и Esc закрывают экран. */
    public void openSettings() {
        openedAt = System.currentTimeMillis();
        closeRequested = false;
        quickMode = false;
        searching = false;
        stopEdit();
        menu = null;
        settingsOpen = true;
        settingsOnly = true;
    }

    /** Маленькое поле быстрой заметки без книжки. */
    public void openQuick() {
        closeRequested = false;
        quickMode = true;
        if (quickTarget != null && !quickChoices().contains(quickTarget)) quickTarget = null;
        settingsOnly = false;
        quickText = "";
        fcur = 0;
        searching = false;
        settingsOpen = false;
        stopEdit();
        menu = null;
    }

    public boolean isQuick() { return quickMode; }

    private void snd(String name) { if (set.sounds && set.volume > 0) host.sound(name, set.volume / 100f); }

    public void close() {
        menu = null;
        quickMode = false;
        searching = false;
        settingsOpen = false;
        stopEdit();
        drag = null;
        dragMode = 0;
        save();
    }

    public boolean wantsClose() { return closeRequested; }

    public boolean typing() { return editing || searching || quickMode; }

    private Note newNote() {
        Note n = new Note();
        Shelf s = shelf();
        n.title = host.tr("new_note") + " " + (s.notes.size() + 1);
        n.color = s.notes.size() % Theme.TABS.length;
        n.lines.add(new Line());
        s.notes.add(n);
        select(n);
        edit(n, n.lines.get(0), 0);
        changed(n);
        return n;
    }

    private void select(Note n) {
        boolean change = n != selected;
        stopEdit();
        selected = n;
        scroll = 0;
        if (change && n != null) { flipAt = System.currentTimeMillis(); snd("flip"); }
    }

    private void edit(Note n, Line l, int at) {
        if (n == null || n.auto) return;
        if (editLine != null && editLine != l) commitGoal(editLine);
        editing = true;
        editNote = n;
        editLine = l;
        cursor = Math.max(0, Math.min(at, value().length()));
        followCursor = true;
    }

    private void stopEdit() {
        if (editLine != null) commitGoal(editLine);
        editing = false;
        editNote = null;
        editLine = null;
    }

    private static final java.util.regex.Pattern GOAL = java.util.regex.Pattern.compile("@([A-Za-z0-9_:./-]+)\\s+(\\d{1,5})");

    /** Строка вида «@iron_ingot 64» превращается в цель по предметам. */
    private void commitGoal(Line l) {
        java.util.regex.Matcher m = GOAL.matcher(l.text.trim());
        if (!m.matches()) return;
        String id = host.resolveItem(m.group(1));
        int goal = Integer.parseInt(m.group(2));
        if (id == null || goal <= 0) return;
        l.item = id;
        l.goal = goal;
        String name = host.itemName(id);
        l.text = name == null ? id : name;
        l.have = -1;
        lastScan = 0;
        if (editNote != null) changed(editNote);
    }

    private void setGoal(Note n, Line l, String id, int goal) {
        l.item = id;
        l.goal = Math.max(1, Math.min(99999, goal));
        if (l.text.isEmpty() || l.text.startsWith("@")) { String name = host.itemName(id); l.text = name == null ? id : name; }
        l.have = -1;
        lastScan = 0;
        changed(n);
    }

    private static String counter(Line l) { return (l.have < 0 ? "?" : String.valueOf(l.have)) + "/" + l.goal; }

    private int extra(Gfx g, Line l) { return l.item == null ? 0 : g.width(counter(l)) + 4; }

    private long lastScan;

    /** Раз в полсекунды пересчитывает цели по предметам; достигнутая цель сама отмечается. */
    private void scanGoals() {
        long now = System.currentTimeMillis();
        if (now - lastScan < 500) return;
        lastScan = now;
        for (Shelf sh : shelves()) for (Note n : sh.notes) for (Line l : n.lines) {
            if (l.item == null) continue;
            int cur = host.count(l.item);
            if (cur < 0) continue;
            int prev = l.have;
            l.have = cur;
            boolean reached = cur >= l.goal;
            if (l.done != reached) { l.done = reached; changed(n); }
            if (reached && prev >= 0 && prev < l.goal) {
                snd("done");
                host.message(host.tr("goal_reached") + ": " + clip(l.text));
            }
        }
    }

    private String value() { return editLine != null ? editLine.text : editNote.title; }

    private void value(String s) {
        if (editLine != null) editLine.text = s; else editNote.title = s;
        changed(editNote);
    }

    private void addLine(Note n, int index, String text, int indent) {
        if (n.auto) return;
        Line l = new Line(text);
        l.indent = indent;
        n.lines.add(index, l);
        changed(n);
        edit(n, l, text.length());
    }

    private void removeLine(Note n, Line l) {
        int i = n.lines.indexOf(l);
        if (i < 0) return;
        if (!l.text.isEmpty()) {
            trashLine = l; trashLineOwner = n; trashIndex = i; trashNote = null;
        }
        n.lines.remove(i);
        if (editLine == l) stopEdit();
        changed(n);
    }

    private void removeNote(Note n) {
        Shelf s = owner(n);
        trashNote = n; trashShelf = s; trashLine = null;
        changed(n);
        s.notes.remove(n);
        if (selected == n) select(null);
    }

    private void undo() {
        if (trashNote != null) {
            trashShelf.notes.add(trashNote);
            globalTab = trashShelf == global;
            select(trashNote);
            changed(trashNote);
        } else if (trashLine != null) {
            trashLineOwner.lines.add(Math.min(trashIndex, trashLineOwner.lines.size()), trashLine);
            changed(trashLineOwner);
        }
        trashNote = null;
        trashLine = null;
    }

    /** Клавиша «записать координаты»: в выбранный блокнот или в новый. */
    public boolean markPosition() {
        String p = host.position();
        if (p == null) return false;
        Note n = selected != null && shelf().notes.contains(selected) ? selected : null;
        if (n == null) {
            for (Note c : shelf().notes) if (c.pinned) { n = c; break; }
        }
        if (n == null && !shelf().notes.isEmpty()) n = shelf().notes.get(0);
        if (n == null) { n = newNote(); n.lines.clear(); stopEdit(); }
        n.lines.add(new Line(p));
        changed(n);
        return true;
    }

    private void togglePin(Note n) {
        n.pinned = !n.pinned;
        if (n.pinned) {
            int count = 0;
            for (Shelf s : shelves()) for (Note o : s.notes) if (o.pinned && o != n) count++;
            n.x = 8 + count * 12;
            n.y = 40 + count * 18;
        }
        changed(n);
    }

    private void copyLine(Line l) { host.clipboard(l.text); host.message(host.tr("copied")); snd("tick"); }

    private void copyNote(Note n) { host.clipboard(n.toText()); host.message(host.tr("copied_note") + " " + n.title); snd("tick"); }

    // ---------- поиск ----------

    public void openSearch() {
        if (quickMode) return;
        stopEdit();
        menu = null;
        settingsOpen = false;
        searching = true;
        query = "";
        fcur = 0;
        runSearch();
    }

    private void runSearch() {
        hits.clear();
        searchSel = 0;
        searchScroll = 0;
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.isEmpty()) return;
        List<Shelf> order = new ArrayList<>();
        if (world != null) order.add(world);
        order.add(global);
        for (Shelf sh : order) for (Note n : sh.notes) {
            if (!shown(n)) continue;
            if (n.title.toLowerCase(java.util.Locale.ROOT).contains(q)) hits.add(new Object[]{n, null});
            for (Line l : n.lines) {
                if (hits.size() >= 200) return;
                if (l.text.toLowerCase(java.util.Locale.ROOT).contains(q)) hits.add(new Object[]{n, l});
            }
        }
    }

    private void openHit(int i) {
        if (i < 0 || i >= hits.size()) return;
        Note n = (Note) hits.get(i)[0];
        Line l = (Line) hits.get(i)[1];
        searching = false;
        globalTab = owner(n) == global;
        select(n);
        if (l != null) { revealLine = l; hitLine = l; hitUntil = System.currentTimeMillis() + 2000; }
    }

    private void keepHitVisible() {
        if (searchSel < searchScroll) searchScroll = searchSel;
        if (searchSel >= searchScroll + searchVisible) searchScroll = searchSel - searchVisible + 1;
    }

    // ---------- общее поле ввода (поиск и быстрая заметка) ----------

    private String ftext() { return quickMode ? quickText : query; }

    private void fset(String v) {
        if (quickMode) quickText = v; else { query = v; runSearch(); }
    }

    private void finsert(String add) {
        String v = ftext();
        int room = (quickMode ? 300 : 60) - v.length();
        if (room <= 0 || add.isEmpty()) return;
        if (add.length() > room) add = add.substring(0, room);
        fset(v.substring(0, fcur) + add + v.substring(fcur));
        fcur += add.length();
    }

    private boolean fieldKey(Key k) {
        if (quickMode && (k == Key.TAB || k == Key.UP || k == Key.DOWN)) { cycleQuick(k == Key.UP ? -1 : 1); return true; }
        String v = ftext();
        fcur = Math.max(0, Math.min(fcur, v.length()));
        switch (k) {
            case LEFT: fcur = Math.max(0, fcur - 1); break;
            case RIGHT: fcur = Math.min(v.length(), fcur + 1); break;
            case HOME: fcur = 0; break;
            case END: fcur = v.length(); break;
            case BACKSPACE: if (fcur > 0) { fset(v.substring(0, fcur - 1) + v.substring(fcur)); fcur--; } break;
            case DELETE: if (fcur < v.length()) fset(v.substring(0, fcur) + v.substring(fcur + 1)); break;
            case PASTE: finsert(host.clipboard().replace("\r", "").replace("\n", " ").replace("\t", " ").replace("§", "")); break;
            case COPY: host.clipboard(v); break;
            case ESCAPE: if (quickMode) closeRequested = true; else searching = false; break;
            case ENTER: if (quickMode) submitQuick(); else openHit(searchSel); break;
            case UP: if (searching && searchSel > 0) { searchSel--; keepHitVisible(); } break;
            case DOWN: if (searching && searchSel + 1 < hits.size()) { searchSel++; keepHitVisible(); } break;
            default: break;
        }
        return true;
    }

    /** Быстрая заметка уходит в блокнот «Быстрые заметки» текущего мира (или в общий, если мира нет). */
    private void submitQuick() {
        String t = quickText.trim();
        if (t.isEmpty()) { closeRequested = true; return; }
        Shelf sh = world != null ? world : global;
        Note n = quickTarget != null && quickChoices().contains(quickTarget) ? quickTarget : null;
        if (n == null) for (Note c : sh.notes) if (c.quick) { n = c; break; }
        if (n == null) {
            n = new Note();
            n.quick = true;
            n.title = host.tr("quick_title");
            n.color = 3;
            sh.notes.add(n);
        }
        n.lines.add(new Line(t));
        changed(n);
        host.message(host.tr("quick_saved") + " " + n.title);
        snd("tick");
        quickText = "";
        closeRequested = true;
    }

    /** Куда можно записать быструю заметку: первым «Быстрые заметки» (null, если его ещё нет), дальше блокноты мира и общие. */
    private List<Note> quickChoices() {
        List<Note> l = new ArrayList<>();
        Shelf sh = world != null ? world : global;
        Note q = null;
        for (Note c : sh.notes) if (c.quick) { q = c; break; }
        l.add(q);
        List<Shelf> order = new ArrayList<>();
        if (world != null) order.add(world);
        order.add(global);
        for (Shelf s : order) for (Note n : s.notes) if (n != q && !n.auto && !n.quick) l.add(n);
        if (world != null) for (Note n : global.notes) if (n.quick && n != q) l.add(n);
        return l;
    }

    private void cycleQuick(int d) {
        List<Note> l = quickChoices();
        int i = Math.max(0, l.indexOf(quickTarget));
        quickTarget = l.get(Math.floorMod(i + d, l.size()));
        snd("tick");
    }

    // ---------- галочка без открытия книжки ----------

    private static String clip(String s) { return s.length() > 32 ? s.substring(0, 31) + ".." : s; }

    /** Отмечает следующий невыполненный пункт на закреплённом блокноте; undo снимает последнюю отметку. */
    public void checkNext(boolean undo) {
        if (undo) {
            while (!checked.isEmpty()) {
                Object[] c = checked.pop();
                Note n = (Note) c[0];
                Line l = (Line) c[1];
                if (l.done && n.lines.contains(l)) {
                    l.done = false;
                    changed(n);
                    snd("tick");
                    host.message(host.tr("check_undo") + ": " + clip(l.text));
                    return;
                }
            }
            host.message(host.tr("undo_none"));
            return;
        }
        List<Shelf> order = new ArrayList<>();
        if (world != null) order.add(world);
        order.add(global);
        for (Shelf sh : order) for (Note n : sh.notes) {
            if (!n.pinned || n.auto) continue;
            for (Line l : n.lines) {
                if (l.done || l.text.isEmpty() || l.item != null) continue;
                l.done = true;
                changed(n);
                checked.push(new Object[]{n, l});
                if (checked.size() > 50) checked.removeLast();
                snd("done");
                host.message(host.tr("check_done") + ": " + clip(l.text));
                return;
            }
        }
        host.message(host.tr("check_none"));
    }

    // ---------- подсказки ----------

    private String tip(String key) {
        String t = host.tr(key);
        for (String a : new String[]{"open", "quick", "check", "mark", "hide"}) t = t.replace("{" + a + "}", host.key(a));
        return t;
    }

    private void endTour() {
        tour = -1;
        set.tourDone = true;
        set.touch();
    }

    // ---------- отрисовка ----------

    public void renderIcon(Gfx g, int x, int y) { Ui.icon(g, x, y); }

    /** HUD во время игры. */
    public void renderHud(Gfx raw, int w, int h) {
        Gfx g = new FontGfx(raw, set.font / 100f);
        screenW = w; screenH = h;
        if (!widgetsHidden) drawWidgets(g, null);
        if (!set.tourDone) {
            String t = tip("hud_hint");
            int tw = g.width(t) + 10, x = (w - tw) / 2;
            Ui.round(g, x, 4, tw, 14, 4, 0xC0000000 | (Theme.dark() & 0xFFFFFF));
            g.text(t, x + 5, 7, Theme.CREAM);
        }
    }

    /** Открытый режим: книжка, редактируемые виджеты и всплывающее меню. */
    public void renderScreen(Gfx raw, int w, int h, int mx, int my) {
        Gfx g = new FontGfx(raw, set.font / 100f);
        screenW = w; screenH = h;
        ui.clear();
        ui.mx = mx; ui.my = my;
        widgetBoxes.clear();
        widgetNotes.clear();
        if (quickMode) {
            drawQuick(g);
        } else {
            if (!widgetsHidden) drawWidgets(g, ui);
            drawBook(g);
            ui.reset();
            if (tour >= 0) drawTour(g);
            if (menu != null) drawMenu(g);
        }
        String hint = menu == null && !quickMode ? ui.hint() : null;
        if (hint != null) {
            int tw = g.width(hint) + 8;
            int x = Math.max(0, Math.min(mx + 8, w - tw)), y = Math.min(my + 10, h - 14);
            Ui.round(g, x, y, tw, 14, 4, Theme.dark());
            g.text(hint, x + 4, y + 3, Theme.CREAM);
        }
    }

    private void button(Gfx g, int x, int y, int w, String label, int color, String hint, Ui.Click c) {
        boolean dark = color == Theme.ACCENT || color == Theme.light() || color == Theme.GOLD;
        boolean hover = ui.over(x, y, w, 13);
        Ui.round(g, x, y + 1, w, 13, 4, 0x40200C00);
        Ui.round(g, x, y, w, 13, 4, color);
        if (hover) Ui.round(g, x, y, w, 13, 4, 0x30FFFFFF);
        int ink = color == Theme.GOLD ? Theme.ON_GOLD : color == Theme.ACCENT ? Theme.ON_ACCENT : dark ? Theme.HEAD : Theme.TEXT;
        g.text(label, x + (w - g.width(label)) / 2, y + 3, ink);
        ui.area(x, y, w, 13, hint == null ? null : host.tr(hint), c);
    }

    /** Золотой значок прямо на обложке: при наведении светлеет и получает подложку. */
    private void headIcon(Gfx g, int x, String hint, boolean active, Ui.Click c, int kind) {
        boolean hover = ui.over(x, 3, 14, 14);
        if (hover || active) Ui.round(g, x, 3, 14, 14, 4, active ? 0x50000000 : 0x30FFFFFF);
        int ink = hover || active ? Theme.HEAD : Theme.GOLD;
        if (kind == 1) Ui.magnifier(g, x + 2, 5, ink, Theme.light());
        else if (kind == 2) g.text("?", x + 4, 6, ink);
        else Ui.sliders(g, x + 2, 5, ink, Theme.light());
        ui.area(x, 3, 14, 14, host.tr(hint), c);
    }

    private void drawBook(Gfx g) {
        win.fit(screenW, screenH);
        float t = Math.min(1f, (System.currentTimeMillis() - openedAt) / 260f);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        int px = win.x + Math.round((screenW - win.x) * (1 - ease));
        int w = win.w, h = win.h;
        if (selected != null && (!shelf().notes.contains(selected) || !shown(selected))) select(null);
        if (selected == null) {
            for (Note c : ordered()) if (!c.auto) { selected = c; break; }
            if (selected == null && !ordered().isEmpty()) selected = ordered().get(0);
        }

        g.push(px, win.y, win.scale);
        ui.transform(px, win.y, win.scale);
        int left = win.hideList ? 0 : Math.min(76, w / 3);
        if (Theme.flat) drawFlatFrame(g, w, h, left);
        else {
        // тень, кожаная обложка, строчка и стопка страниц
        Ui.round(g, -5, -1, w + 15, h + 12, 12, 0x28000000);
        Ui.round(g, -6, -3, w + 14, h + 12, 11, 0x38000000);
        Ui.round(g, -7, -5, w + 14, h + 12, 10, Theme.dark());
        Ui.round(g, -6, -5, w + 12, h + 10, 9, Theme.leather());
        Ui.round(g, -5, -4, w + 10, 22, 8, Theme.light());
        Ui.stitches(g, -4, -3, w + 3, h + 4, Theme.STITCH);
        if (selected != null) Ui.ribbon(g, w - 38, h - 4, 15, tab(selected));
        Ui.round(g, -1, 19, w + 2, h - 17, 6, Theme.PAPER_EDGE);
        if (left > 0) {
            Ui.round(g, 0, 19, left, h - 19, 5, Theme.PAPER);
            Ui.round(g, left + 1, 19, w - left - 1, h - 19, 5, Theme.PAPER);
            for (int i = 0; i < 5; i++) {
                int shade = (0x34 - i * 10) << 24 | Theme.SHADE;
                g.fill(left - 1 - i, 20, left - i, h - 1, shade);
                g.fill(left + 1 + i, 20, left + 2 + i, h - 1, shade);
            }
        } else {
            Ui.round(g, 0, 19, w, h - 19, 5, Theme.PAPER);
        }
        }
        ui.area(-7, -5, w + 14, h + 12, null, (a, b, c) -> stopEdit());

        // шапка: за неё таскаем
        ui.area(-7, -5, w + 14, 24, null, (mx, my, b) -> { dragMode = 1; drag = null; grabX = mx - win.x; grabY = my - win.y; });
        button(g, 3, 3, 14, "≡", Theme.BUTTON, "toggle_list", (a, b, c) -> { win.hideList = !win.hideList; win.touch(); });
        headIcon(g, 19, "search", searching, (a, b, c) -> openSearch(), 1);
        headIcon(g, 35, "settings", settingsOpen, (a, b, c) -> { settingsOpen = !settingsOpen; settingsOnly = false; searching = false; stopEdit(); }, 0);
        headIcon(g, 51, "tips", tour >= 0, (a, b, c) -> { tour = 0; settingsOpen = false; searching = false; stopEdit(); }, 2);
        button(g, w - 17, 3, 14, "x", Theme.BUTTON, "close", (a, b, c) -> closeRequested = true);
        int right = w - 20;
        if (selected != null) {
            Note n = selected;
            button(g, right - 14, 3, 14, "...", Theme.BUTTON, "menu", (mx, my, c) -> noteMenu(n, mx, my));
            right -= 16;
            String pin = host.tr(n.pinned ? "unpin_short" : "pin_short");
            int pw = g.width(pin) + 8;
            button(g, right - pw, 3, pw, pin, n.pinned ? Theme.GOLD : Theme.BUTTON, "pin", (a, b, c) -> togglePin(n));
            right -= pw + 3;
            boolean titleEdit = editing && editNote == n && editLine == null;
            int max = right - TX, from = 0;
            if (titleEdit) while (from < cursor && g.width(n.title.substring(from, cursor)) > max - 2) from++;
            g.text(Ui.fit(g, n.auto ? title(n) : n.title.substring(from), max), TX, 6, Theme.HEAD);
            if (titleEdit && blink()) {
                int cx = TX + g.width(n.title.substring(from, cursor));
                g.fill(cx, 4, cx + 1, 15, Theme.HEAD);
            }
            if (!n.auto) ui.area(TX - 1, 3, max, 13, host.tr("rename"), (a, b, c) -> edit(n, null, n.title.length()));
        } else {
            g.text("Dogear", TX, 6, Theme.GOLD);
        }

        if (left > 0) drawList(g, left, 19, h);
        if (selected != null) drawNote(g, selected, left + 8, 23, w - 6, h);
        else {
            int bw = Math.min(w - left - 12, g.width("+ " + host.tr("new_note")) + 14);
            button(g, left + (w - left - bw) / 2, h / 2, bw, "+ " + host.tr("new_note"), Theme.ACCENT, null, (a, b, c) -> newNote());
        }

        if (set.anim) drawFlip(g, left, w, h);
        if (settingsOpen) drawSettings(g, w, h);
        else if (searching) drawSearch(g, w, h);

        if (trashNote != null || trashLine != null) {
            int bw = g.width(host.tr("undo")) + 10;
            button(g, w - bw - 14, h - 17, bw, host.tr("undo"), Theme.ACCENT, null, (a, b, c) -> undo());
        }
        Ui.grip(g, w, h, Theme.flat ? Theme.FADED : Theme.leather());
        ui.area(w - 11, h - 11, 12, 12, host.tr("resize"), (mx, my, b) -> {
            dragMode = 2; drag = null;
            grabX = Math.round(win.w * win.scale) - mx; grabY = Math.round(win.h * win.scale) - my;
        });
        ui.reset();
        g.pop();
    }

    // ---------- поиск, настройки, быстрая заметка, подсказки, листание ----------

    /** Плоское оформление: без кожи, строчки и закладки, только мягкая рамка и крупные скругления. */
    private void drawFlatFrame(Gfx g, int w, int h, int left) {
        Ui.round(g, -3, 0, w + 8, h + 7, 13, 0x30000000);
        Ui.round(g, -2, -2, w + 4, h + 4, 12, Theme.PAPER_EDGE);
        Ui.round(g, -1, -1, w + 2, h + 2, 11, Theme.leather());
        g.fill(0, 19, w, h - 9, Theme.PAPER);
        Ui.round(g, 0, h - 22, w, 22, 9, Theme.PAPER);
        g.fill(0, 19, w, 20, Theme.PAPER_EDGE);
        if (left > 0) g.fill(left, 22, left + 1, h - 6, Theme.RULE);
    }

    private void drawFlip(Gfx g, int left, int w, int h) {
        float t = (System.currentTimeMillis() - flipAt) / 280f;
        if (flipAt == 0 || t >= 1f) return;
        float e = t * t * (3 - 2 * t);
        int x0 = left + 2, width = w - 1 - x0, cover = Math.round(width * (1 - e));
        if (cover <= 2) return;
        g.fill(x0, 20, x0 + cover, h - 1, Theme.PAPER);
        for (int y = 31; y < h - 1; y += ROW) g.fill(x0 + 4, y, x0 + cover - 4, y + 1, Theme.RULE);
        for (int i = 0; i < 6; i++) g.fill(x0 + cover + i, 20, x0 + cover + i + 1, h - 1, (0x38 - i * 9) << 24 | Theme.SHADE);
        g.fill(x0 + cover - 1, 20, x0 + cover, h - 1, Theme.PAPER_EDGE);
    }

    private void field(Gfx g, int x, int y, int w, String text, String placeholder) {
        Ui.round(g, x, y - 3, w, 13, 3, 0xFFFFF8E6);
        int max = w - 8, from = 0;
        fcur = Math.max(0, Math.min(fcur, text.length()));
        while (from < fcur && g.width(text.substring(from, fcur)) > max - 2) from++;
        if (text.isEmpty()) g.text(Ui.fit(g, placeholder, max), x + 4, y, Theme.FADED);
        else g.text(Ui.fit(g, text.substring(from), max), x + 4, y, Theme.TEXT);
        if (blink()) {
            int cx = x + 4 + g.width(text.substring(from, fcur));
            g.fill(cx, y - 1, cx + 1, y + 9, Theme.ACCENT);
        }
    }

    private void drawSearch(Gfx g, int w, int h) {
        Ui.round(g, 0, 19, w, h - 19, 5, Theme.PAPER);
        ui.area(0, 19, w, h - 19, null, (a, b, c) -> { });
        field(g, 5, 25, w - 28, query, host.tr("search_placeholder"));
        button(g, w - 19, 22, 13, "x", Theme.BUTTON, "search_close", (a, b, c) -> searching = false);
        int y = 40;
        if (query.trim().isEmpty()) {
            String help = host.tr("search_help");
            int ly = y;
            for (int[] part : Ui.wrap(g, help, w - 16)) {
                if (ly + 9 > h - 2) break;
                g.text(help.substring(part[0], part[1]), 8, ly, Theme.FADED);
                ly += ROW;
            }
            return;
        }
        if (hits.isEmpty()) { g.text(host.tr("search_none"), 8, y + 2, Theme.FADED); return; }
        int rowH = 22;
        searchVisible = Math.max(1, (h - 3 - y) / rowH);
        searchScroll = Math.max(0, Math.min(searchScroll, Math.max(0, hits.size() - searchVisible)));
        for (int i = searchScroll; i < hits.size() && i < searchScroll + searchVisible; i++, y += rowH) {
            Note n = (Note) hits.get(i)[0];
            Line l = (Line) hits.get(i)[1];
            final int idx = i;
            if (i == searchSel) Ui.box(g, 3, y, w - 10, rowH - 2, Theme.HOVER);
            else if (ui.over(3, y, w - 10, rowH - 2)) Ui.box(g, 3, y, w - 10, rowH - 2, Theme.SELECT);
            g.fill(5, y + 2, 7, y + rowH - 4, Theme.TABS[n.color]);
            String where = n.title + (world != null && owner(n) == global ? " [" + host.tr("tab_global") + "]" : "");
            g.text(Ui.fit(g, where, w - 22), 10, y + 2, Theme.FADED);
            String what = l == null ? host.tr("search_title_hit") : l.text;
            g.text(Ui.fit(g, what, w - 22), 10, y + 11, Theme.TEXT);
            ui.area(3, y, w - 10, rowH - 2, null, (mx, my, b) -> openHit(idx));
        }
        if (hits.size() > searchVisible) {
            int top = 40, len = h - 3 - top, bar = Math.max(6, len * searchVisible / hits.size());
            int by = top + (len - bar) * searchScroll / Math.max(1, hits.size() - searchVisible);
            g.fill(w - 5, by, w - 3, by + bar, Theme.HOVER);
        }
    }

    private void stepper(Gfx g, int w, int y, String label, String value, Runnable dec, Runnable inc) {
        int plus = w - 21, valW = 34, minus = plus - valW - 4 - 13;
        g.text(Ui.fit(g, host.tr(label), minus - 12), 8, y + 3, Theme.TEXT);
        button(g, minus, y, 13, "-", Theme.BUTTON, null, (a, b, c) -> { dec.run(); set.touch(); });
        g.text(value, minus + 15 + (valW - g.width(value)) / 2, y + 3, Theme.TEXT);
        button(g, plus, y, 13, "+", Theme.BUTTON, null, (a, b, c) -> { inc.run(); set.touch(); });
    }

    private void switchRow(Gfx g, int w, int y, String label, boolean on, Runnable toggle) {
        g.text(host.tr(label), 8, y + 3, Theme.TEXT);
        String v = host.tr(on ? "on" : "off");
        button(g, w - 8 - 34, y, 34, v, on ? Theme.GOLD : Theme.BUTTON, null, (a, b, c) -> { toggle.run(); set.touch(); });
    }

    private void shiftTheme(int d) {
        set.theme = Math.floorMod(set.theme + d, Theme.COUNT);
        Theme.apply(set.theme, set.cover);
        set.touch();
        snd("flip");
    }

    private void drawSettings(Gfx g, int w, int h) {
        Ui.round(g, 0, 19, w, h - 19, 5, Theme.PAPER);
        ui.area(0, 19, w, h - 19, null, (a, b, c) -> { });
        String author = host.tr("set_author");
        g.text(Ui.fit(g, host.tr("settings_title"), w - 24 - g.width(author)), 8, 23, Theme.ACCENT);
        g.text(author, w - 8 - g.width(author), 23, Theme.FADED);
        int step = Math.max(11, Math.min(17, (h - 36 - 20) / 8)), y = 35;
        g.text(Ui.fit(g, host.tr("set_theme"), 40), 8, y + 3, Theme.TEXT);
        int tplus = w - 21, tval = 64, tminus = tplus - tval - 4 - 13;
        String tname = Ui.fit(g, host.tr("theme_" + Theme.NAMES[set.theme]), tval);
        button(g, tminus, y, 13, "<", Theme.BUTTON, null, (a, b, c) -> shiftTheme(-1));
        g.text(tname, tminus + 15 + (tval - g.width(tname)) / 2, y + 3, Theme.TEXT);
        button(g, tplus, y, 13, ">", Theme.BUTTON, null, (a, b, c) -> shiftTheme(1));
        if (set.theme == 0) {
            y += step;
            g.text(host.tr("set_cover"), 8, y + 3, Theme.TEXT);
            int sx = w - 8 - Theme.COVERS.length * 13;
            for (int i = 0; i < Theme.COVERS.length; i++) {
                final int idx = i;
                int cx = sx + i * 13;
                if (i == set.cover) Ui.round(g, cx - 1, y, 13, 13, 3, Theme.GOLD);
                Ui.round(g, cx, y + 1, 11, 11, 2, Theme.COVERS[i][0]);
                ui.area(cx, y + 1, 11, 11, null, (a, b, c) -> { set.cover = idx; Theme.apply(set.theme, idx); set.touch(); });
            }
        }
        y += step;
        stepper(g, w, y, "set_font", set.font + "%", () -> set.font = Math.max(80, set.font - 10), () -> set.font = Math.min(120, set.font + 10));
        y += step;
        stepper(g, w, y, "set_opacity", set.opacity + "%", () -> set.opacity = Math.max(30, set.opacity - 10), () -> set.opacity = Math.min(100, set.opacity + 10));
        y += step;
        switchRow(g, w, y, "set_sounds", set.sounds, () -> { set.sounds = !set.sounds; snd("tick"); });
        y += step;
        stepper(g, w, y, "set_volume", set.volume + "%", () -> { set.volume = Math.max(0, set.volume - 10); snd("tick"); }, () -> { set.volume = Math.min(100, set.volume + 10); snd("tick"); });
        y += step;
        switchRow(g, w, y, "set_anim", set.anim, () -> { set.anim = !set.anim; if (set.anim) flipAt = System.currentTimeMillis(); });
        y += step;
        switchRow(g, w, y, "set_autolog", set.autoLog, this::toggleAutoLog);
        String tips = host.tr("set_tips"), done = host.tr("done");
        int dw = g.width(done) + 14;
        button(g, 8, h - 17, Math.min(w - dw - 20, g.width(tips) + 10), tips, Theme.BUTTON, null, (a, b, c) -> { set.tourDone = false; set.touch(); tour = 0; settingsOpen = false; });
        button(g, w - dw - 8, h - 17, dw, done, Theme.ACCENT, null, (a, b, c) -> { if (settingsOnly) closeRequested = true; else settingsOpen = false; });
    }

    private void drawQuick(Gfx g) {
        if (!widgetsHidden) drawWidgets(g, null);
        int w = Math.min(240, screenW - 20);
        // раскладка «чипов» блокнотов по строкам
        List<Note> choices = quickChoices();
        if (quickTarget != null && !choices.contains(quickTarget)) quickTarget = null;
        List<int[]> chips = new ArrayList<>();   // {индекс, dx, ряд, ширина}
        int cx = 0, rowN = 0, maxRows = 4;
        for (int i = 0; i < choices.size(); i++) {
            Note c = choices.get(i);
            String lbl = c == null ? host.tr("quick_title") : title(c);
            int cw = Math.min(w - 10, Math.min(104, g.width(lbl) + (c == null ? 12 : 20)));
            if (cx > 0 && cx + cw > w - 10) { cx = 0; rowN++; }
            if (rowN >= maxRows) break;
            chips.add(new int[]{i, cx, rowN, cw});
            cx += cw + 3;
        }
        int rows = chips.isEmpty() ? 0 : chips.get(chips.size() - 1)[2] + 1;
        int h = 34 + 13 + rows * 15;
        int x = (screenW - w) / 2, y = Math.max(4, screenH - 70 - h);
        ui.area(0, 0, screenW, screenH, null, (a, b, c) -> closeRequested = true);
        Ui.round(g, x - 3, y - 2, w + 6, h + 6, 8, 0x50000000);
        Ui.round(g, x - 2, y - 2, w + 4, h + 4, 7, Theme.frame());
        Ui.round(g, x, y, w, h, 5, Theme.PAPER);
        ui.area(x, y, w, h, null, (a, b, c) -> { });
        g.text(host.tr("quick_label"), x + 5, y + 4, Theme.FADED);
        field(g, x + 4, y + 19, w - 8, quickText, host.tr("quick_placeholder"));
        g.text(Ui.fit(g, host.tr("quick_to"), w - 10), x + 5, y + 35, Theme.FADED);
        for (int[] ch : chips) {
            Note c = choices.get(ch[0]);
            boolean on = c == quickTarget;
            String lbl = Ui.fit(g, c == null ? host.tr("quick_title") : title(c), ch[3] - 8);
            int bx = x + 5 + ch[1], by = y + 47 + ch[2] * 15;
            boolean glob = c != null && world != null && owner(c) == global;
            button(g, bx, by, ch[3], lbl, on ? Theme.ACCENT : glob ? Theme.light() : Theme.BUTTON, null, (a, b, k) -> { quickTarget = c; snd("tick"); });
            if (c != null && !on) g.fill(bx + 3, by + 3, bx + 5, by + 10, tab(c));
        }
    }

    private void drawTour(Gfx g) {
        String text = tip(TOUR[tour]);
        int w = Math.min(260, screenW - 16);
        List<int[]> parts = Ui.wrap(g, text, w - 14);
        int h = 16 + parts.size() * ROW + 22;
        int x = (screenW - w) / 2, y = Math.max(2, screenH - h - 34);
        Ui.round(g, x - 2, y, w + 6, h + 6, 8, 0x50000000);
        Ui.round(g, x - 2, y - 2, w + 4, h + 4, 7, Theme.frame());
        Ui.round(g, x, y, w, h, 5, Theme.PAPER);
        ui.area(x - 2, y - 2, w + 4, h + 4, null, (a, b, c) -> { });
        g.text(host.tr("tour_title") + " " + (tour + 1) + "/" + TOUR.length, x + 6, y + 4, Theme.ACCENT);
        int ly = y + 16;
        for (int[] part : parts) { g.text(text.substring(part[0], part[1]), x + 6, ly, Theme.TEXT); ly += ROW; }
        boolean last = tour + 1 >= TOUR.length;
        String next = host.tr(last ? "tour_done" : "tour_next"), skip = host.tr("tour_skip");
        int nw = g.width(next) + 14, sw = g.width(skip) + 14;
        button(g, x + w - nw - 5, y + h - 17, nw, next, Theme.ACCENT, null, (a, b, c) -> { if (last) endTour(); else tour++; });
        if (!last) button(g, x + w - nw - sw - 8, y + h - 17, sw, skip, Theme.BUTTON, null, (a, b, c) -> endTour());
    }

    private List<Note> ordered() {
        List<Note> l = new ArrayList<>();
        for (Note n : shelf().notes) if (shown(n)) l.add(n);
        l.sort((a, b) -> a.auto != b.auto ? Boolean.compare(b.auto, a.auto) : Boolean.compare(b.bookmark, a.bookmark));
        return l;
    }

    private void drawList(Gfx g, int w, int top, int bottom) {
        int y = top + 4;
        if (world != null) {
            String label = host.tr(globalTab ? "tab_global" : "tab_world");
            button(g, 3, y, w - 6, Ui.fit(g, label, w - 10), Theme.light(), "switch_tab", (a, b, c) -> { globalTab = !globalTab; listScroll = 0; select(null); });
        } else {
            g.text(Ui.fit(g, host.tr("tab_global"), w - 6), 4, y + 3, Theme.FADED);
        }
        y += 16;
        List<Note> notes = ordered();
        int visible = Math.max(1, (bottom - y - 18) / 13);
        maxListScroll = Math.max(0, notes.size() - visible);
        listScroll = Math.max(0, Math.min(listScroll, maxListScroll));
        for (int i = listScroll; i < notes.size() && i < listScroll + visible; i++, y += 13) {
            Note n = notes.get(i);
            if (n == selected) Ui.box(g, 2, y, w - 5, 12, Theme.HOVER);
            else if (ui.over(2, y, w - 4, 12)) Ui.box(g, 2, y, w - 5, 12, Theme.SELECT);
            g.fill(4, y + 2, n.bookmark ? 8 : 6, y + 10, tab(n));
            g.text(Ui.fit(g, (n.draft ? "~ " : "") + title(n), w - 13), 10, y + 2, n.draft ? Theme.FADED : Theme.TEXT);
            if (n.auto && i + 1 < notes.size()) g.fill(4, y + 12, w - 4, y + 13, Theme.RULE);
            ui.area(2, y, w - 4, 12, null, (mx, my, b) -> { select(n); if (b == 1) noteMenu(n, mx, my); });
            if (ui.over(2, y, w - 4, 12)) {
                Ui.round(g, w - 15, y, 12, 12, 3, n == selected ? Theme.HOVER : Theme.SELECT);
                Ui.copyIcon(g, w - 13, y + 1, Theme.TEXT);
                ui.area(w - 15, y, 12, 12, host.tr("copy_note"), (a, b, c) -> copyNote(n));
            }
        }
        button(g, 4, bottom - 17, w - 6, "+ " + host.tr("new"), Theme.ACCENT, null, (a, b, c) -> newNote());
    }

    private void drawNote(Gfx g, Note n, int x, int top, int right, int h) {
        int listTop = top + 1, listBottom = h - 19;
        List<int[]> rows = new ArrayList<>();       // {пункт, начало, конец}
        int cursorRow = -1;
        for (int i = 0; i < n.lines.size(); i++) {
            Line l = n.lines.get(i);
            List<int[]> parts = Ui.wrap(g, l.text, Math.max(20, textWidth(g, n, i, x, right) - extra(g, l)));
            for (int p = 0; p < parts.size(); p++) {
                int[] s = parts.get(p);
                if (editing && editLine == l && cursor >= s[0] && (cursor < s[1] || p == parts.size() - 1)) cursorRow = rows.size();
                rows.add(new int[]{i, s[0], s[1]});
            }
        }
        int visible = Math.max(1, (listBottom - listTop) / ROW);
        maxScroll = Math.max(0, rows.size() - visible);
        if (followCursor && cursorRow >= 0) {
            if (cursorRow < scroll) scroll = cursorRow;
            if (cursorRow >= scroll + visible) scroll = cursorRow - visible + 1;
            followCursor = false;
        }
        if (revealLine != null) {
            for (int r = 0; r < rows.size(); r++) if (n.lines.get(rows.get(r)[0]) == revealLine) { scroll = Math.max(0, r - 1); break; }
            revealLine = null;
        }
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        rowLines.clear();
        for (int[] r : rows) rowLines.add(r[0]);
        rowsTop = listTop; rowsScroll = scroll; rowsVisible = visible;
        boolean moving = reordering && dragLineNote == n && dragLine != null;
        int from = moving ? n.lines.indexOf(dragLine) : -1;
        if (n.auto && n.lines.isEmpty()) {
            String e = host.tr("auto_empty");
            int ly = listTop;
            for (int[] part : Ui.wrap(g, e, right - x - 4)) { g.text(e.substring(part[0], part[1]), x, ly, Theme.FADED); ly += ROW; }
        }

        for (int i = 1; i <= visible; i++) g.fill(x - 2, listTop + i * ROW - 2, right, listTop + i * ROW - 1, Theme.RULE);
        int y = listTop;
        for (int r = scroll; r < rows.size() && r < scroll + visible; r++, y += ROW) {
            int[] row = rows.get(r);
            Line l = n.lines.get(row[0]);
            int ix = x + l.indent * 8;
            int tx = right - 12 - textWidth(g, n, row[0], x, right);
            boolean hover = menu == null && !moving && ui.over(x - 2, y - 1, right - x + 2, ROW);
            if (hover || (editing && editLine == l)) g.fill(x - 2, y - 1, right, y + ROW - 2, 0x28C08A30);
            if (moving && l == dragLine) g.fill(x - 2, y - 1, right, y + ROW - 2, 0x48C08A30);
            if (moving && r == dropRow && row[0] != from) {
                int by = row[0] > from ? y + ROW - 3 : y - 2;
                g.fill(x - 2, by, right, by + 2, Theme.ACCENT);
            }
            if (l == hitLine && System.currentTimeMillis() < hitUntil) g.fill(x - 2, y - 1, right, y + ROW - 2, 0x70E0B040);
            // левая кнопка — править, правая — меню пункта
            ui.area(x - 2, y - 1, right - x + 2, ROW, null, (mx, my, b) -> {
                if (b == 1) { lineMenu(n, l, mx, my); return; }
                edit(n, l, l.text.length());
                armLine(n, l, my);
            });
            if (l.priority > 0) g.fill(x - 3, y - 1, x - 1, y + ROW - 1, Theme.PRIORITY[l.priority]);
            if (row[1] == 0 && n.auto) {
                g.fill(ix + 3, y + 3, ix + 6, y + 6, Theme.FADED);
            } else if (row[1] == 0) {
                Ui.check(g, ix + 1, y, l.done, tab(n));
                ui.area(ix, y - 1, 11, ROW, null, (a, b, c) -> { l.done = !l.done; changed(n); });
                if (n.numbered) g.text(n.number(row[0]), ix + 13, y, Theme.FADED);
            }
            if (row[1] == 0 && l.item != null) {
                String cnt = counter(l);
                int cw = g.width(cnt), span = right - 12 - tx;
                g.text(cnt, right - 12 - cw, y, l.done ? Theme.TABS[2] : Theme.FADED);
                int bar = l.have <= 0 ? 0 : Math.min(span, span * l.have / Math.max(1, l.goal));
                g.fill(tx, y + 9, tx + bar, y + 10, l.done ? Theme.TABS[2] : tab(n));
            }
            String part = l.text.substring(row[1], row[2]);
            if (l.text.isEmpty() && !(editing && editLine == l)) g.text(Ui.fit(g, host.tr("placeholder"), right - 12 - tx), tx, y, Theme.FADED);
            g.text(part, tx, y, l.done ? Theme.FADED : Theme.TEXT);
            if (l.done && !part.isEmpty()) g.fill(tx, y + 4, tx + g.width(part), y + 5, Theme.FADED);
            if (r == cursorRow && blink()) {
                int cx = tx + g.width(l.text.substring(row[1], cursor));
                g.fill(cx, y - 1, cx + 1, y + 9, Theme.ACCENT);
            }
            final int start = row[1], end = row[2], textX = tx;
            final String text = l.text;
            final float sc = win.scale;
            final int originX = win.x;
            ui.area(tx, y - 1, right - 11 - tx, ROW, null, (mx, my, b) -> {
                if (b == 1) { lineMenu(n, l, mx, my); return; }
                int local = Math.round((mx - originX) / sc) - textX, at = start;
                while (at < end && g.width(text.substring(start, at + 1)) <= local + 2) at++;
                edit(n, l, at);
                armLine(n, l, my);
            });
            if (row[1] == 0 && hover) {
                Ui.copyIcon(g, right - 22, y, Theme.FADED);
                ui.area(right - 24, y - 1, 11, ROW, host.tr("copy"), (a, b, c) -> copyLine(l));
                g.text("...", right - 10, y - 1, Theme.TEXT);
                ui.area(right - 12, y - 1, 12, ROW, host.tr("line_menu"), (mx, my, c) -> lineMenu(n, l, mx, my));
            }
        }
        if (n.auto) {
            g.text(Ui.fit(g, host.tr("auto_readonly"), right - x - 4), x, h - 14, Theme.FADED);
            if (maxScroll > 0) {
                int len = listBottom - listTop, bar = Math.max(6, len * visible / rows.size());
                int by = listTop + (len - bar) * scroll / maxScroll;
                g.fill(right + 1, by, right + 3, by + bar, Theme.HOVER);
            }
            return;
        }
        int bw = g.width("+ " + host.tr("add_short")) + 10;
        button(g, x, h - 17, bw, "+ " + host.tr("add_short"), Theme.BUTTON, "add_line", (a, b, c) -> addLine(n, n.lines.size(), "", 0));
        int cw = g.width("XYZ") + 8;
        button(g, x + bw + 3, h - 17, cw, "XYZ", Theme.BUTTON, "coords", (a, b, c) -> {
            String p = host.position();
            if (p != null) { addLine(n, n.lines.size(), p, 0); stopEdit(); }
        });
        if (trashNote == null && trashLine == null) {
            String count = n.doneCount() + "/" + n.lines.size();
            if (x + bw + cw + 8 + g.width(count) < right - 10) g.text(count, x + bw + cw + 8, h - 14, Theme.FADED);
        }
        if (maxScroll > 0) {
            int len = listBottom - listTop, bar = Math.max(6, len * visible / rows.size());
            int by = listTop + (len - bar) * scroll / maxScroll;
            g.fill(right + 1, by, right + 3, by + bar, Theme.HOVER);
        }
    }

    private int textWidth(Gfx g, Note n, int i, int x, int right) {
        Line l = n.lines.get(i);
        int used = l.indent * 8 + 13 + (n.numbered ? g.width(n.number(i)) + 3 : 0);
        return Math.max(20, right - 12 - x - used);
    }

    private static boolean blink() { return System.currentTimeMillis() / 500 % 2 == 0; }

    // ---------- меню ----------

    private static class Item {
        final String label; final int color; final boolean stay; final Runnable run;
        Item(String label, int color, boolean stay, Runnable run) { this.label = label; this.color = color; this.stay = stay; this.run = run; }
    }

    private java.util.function.Supplier<List<Item>> menu;
    private int menuX, menuY;

    private void showMenu(int x, int y, java.util.function.Supplier<List<Item>> items) {
        menu = items;
        menuX = x;
        menuY = y;
    }

    private Item item(String key, Runnable r) { return new Item(host.tr(key), 0, false, r); }
    private Item toggle(String key, boolean on, Runnable r) { return new Item((on ? "• " : "  ") + host.tr(key), 0, true, r); }

    private void noteMenu(Note n, int x, int y) {
        stopEdit();
        showMenu(x, y, () -> {
            List<Item> l = new ArrayList<>();
            if (n.auto) {
                l.add(toggle("pin", n.pinned, () -> togglePin(n)));
                l.add(item("copy_note", () -> copyNote(n)));
                l.add(new Item(host.tr("book_bigger") + "  " + Math.round(win.scale * 100) + "%", 0, true, () -> scaleBook(0.1f)));
                l.add(new Item(host.tr("book_smaller"), 0, true, () -> scaleBook(-0.1f)));
                l.add(item("auto_off", () -> { settingsOpen = true; settingsOnly = false; searching = false; }));
                return l;
            }
            l.add(item("rename", () -> edit(n, null, n.title.length())));
            l.add(toggle("pin", n.pinned, () -> togglePin(n)));
            l.add(toggle("bookmark", n.bookmark, () -> { n.bookmark = !n.bookmark; changed(n); }));
            l.add(toggle("draft", n.draft, () -> { n.draft = !n.draft; changed(n); }));
            l.add(toggle("numbered", n.numbered, () -> { n.numbered = !n.numbered; changed(n); }));
            l.add(new Item(host.tr("color"), Theme.TABS[n.color], true, () -> { n.color = (n.color + 1) % Theme.TABS.length; changed(n); }));
            l.add(item("sort", () -> { n.sort(); changed(n); }));
            l.add(item("copy_note", () -> copyNote(n)));
            l.add(new Item(host.tr("book_bigger") + "  " + Math.round(win.scale * 100) + "%", 0, true, () -> scaleBook(0.1f)));
            l.add(new Item(host.tr("book_smaller"), 0, true, () -> scaleBook(-0.1f)));
            l.add(new Item(host.tr("delete"), Theme.DANGER, false, () -> removeNote(n)));
            return l;
        });
    }

    private void lineMenu(Note n, Line line, int x, int y) {
        stopEdit();
        showMenu(x, y, () -> {
            List<Item> l = new ArrayList<>();
            if (n.auto) { l.add(item("copy", () -> copyLine(line))); return l; }
            String[] names = {"prio0", "prio1", "prio2", "prio3"};
            for (int p = 3; p >= 0; p--) {
                final int v = p;
                l.add(new Item((line.priority == p ? "• " : "  ") + host.tr(names[p]), Theme.PRIORITY[p], false, () -> { line.priority = v; changed(n); }));
            }
            l.add(item("indent_in", () -> { line.indent = Math.min(2, line.indent + 1); changed(n); }));
            l.add(item("indent_out", () -> { line.indent = Math.max(0, line.indent - 1); changed(n); }));
            l.add(new Item(host.tr("move_up"), 0, true, () -> move(n, line, -1)));
            l.add(new Item(host.tr("move_down"), 0, true, () -> move(n, line, 1)));
            String held = host.heldItem();
            if (held != null) l.add(item("goal_held", () -> setGoal(n, line, held, line.item == null ? 64 : line.goal)));
            if (line.item != null) {
                l.add(new Item(host.tr("goal_more") + "  " + line.goal, 0, true, () -> setGoal(n, line, line.item, line.goal + (line.goal >= 64 ? 64 : 16))));
                l.add(new Item(host.tr("goal_less"), 0, true, () -> setGoal(n, line, line.item, line.goal - (line.goal > 64 ? 64 : 16))));
                l.add(item("goal_remove", () -> { line.item = null; line.goal = 0; line.have = -1; changed(n); }));
            }
            l.add(item("copy", () -> copyLine(line)));
            l.add(new Item(host.tr("delete_line"), Theme.DANGER, false, () -> removeLine(n, line)));
            return l;
        });
    }

    private void widgetMenu(Note n, int x, int y) {
        stopEdit();
        showMenu(x, y, () -> {
            List<Item> l = new ArrayList<>();
            l.add(new Item(host.tr("bigger") + "  " + Math.round(n.scale * 100) + "%", 0, true, () -> scaleNote(n, 0.1f)));
            l.add(new Item(host.tr("smaller"), 0, true, () -> scaleNote(n, -0.1f)));
            l.add(new Item(host.tr("opacity") + "  " + (n.alpha + 1) + "/4", 0, true, () -> { n.alpha = (n.alpha + 1) % 4; changed(n); }));
            l.add(toggle("collapse", n.collapsed, () -> { n.collapsed = !n.collapsed; changed(n); }));
            l.add(item("copy_note", () -> copyNote(n)));
            l.add(item("open_in_book", () -> { globalTab = owner(n) == global; select(n); }));
            l.add(new Item(host.tr("unpin"), Theme.DANGER, false, () -> togglePin(n)));
            return l;
        });
    }

    /** Нажали на пункт: если потянуть мышь, пункт (вместе с подпунктами) поедет за ней. */
    private void armLine(Note n, Line l, int my) {
        if (n.auto) return;
        dragMode = 3; drag = null;
        dragLine = l; dragLineNote = n;
        dragStartY = my; dropRow = -1; reordering = false;
    }

    private void lineDrag(int my) {
        if (dragLine == null || rowLines.isEmpty()) return;
        if (!reordering) {
            if (Math.abs(my - dragStartY) < 4) return;
            reordering = true;
            stopEdit();
        }
        float ly = (my - win.y) / win.scale;
        long now = System.currentTimeMillis();
        if (now - dragScrollAt > 90) {
            if (ly < rowsTop && scroll > 0) { scroll--; dragScrollAt = now; }
            else if (ly > rowsTop + rowsVisible * ROW && scroll < maxScroll) { scroll++; dragScrollAt = now; }
        }
        int r = rowsScroll + (int) Math.floor((ly - rowsTop) / ROW);
        dropRow = Math.max(0, Math.min(rowLines.size() - 1, r));
    }

    private void dropLine() {
        Note n = dragLineNote;
        if (n == null || dropRow < 0 || dropRow >= rowLines.size()) return;
        List<Line> ls = n.lines;
        int from = ls.indexOf(dragLine), to = rowLines.get(dropRow);
        if (from < 0 || to < 0 || to >= ls.size()) return;
        int end = from + 1;
        while (end < ls.size() && ls.get(end).indent > dragLine.indent) end++;
        if (to >= from && to < end) return;
        Line target = ls.get(to);
        List<Line> block = new ArrayList<>(ls.subList(from, end));
        ls.subList(from, end).clear();
        int t = ls.indexOf(target);
        if (to > from) { t++; while (t < ls.size() && ls.get(t).indent > target.indent) t++; }
        int max = t == 0 ? 0 : ls.get(t - 1).indent + 1, shift = Math.max(0, block.get(0).indent - max);
        for (Line b : block) b.indent = Math.max(0, b.indent - shift);
        ls.addAll(t, block);
        changed(n);
        snd("tick");
    }

    private void move(Note n, Line l, int d) {
        if (n.auto) return;
        int i = n.lines.indexOf(l), j = i + d;
        if (i < 0 || j < 0 || j >= n.lines.size()) return;
        java.util.Collections.swap(n.lines, i, j);
        changed(n);
    }

    private void scaleBook(float d) {
        win.scale = Math.max(0.5f, Math.min(1.5f, win.scale + d));
        win.touch();
    }

    private void scaleNote(Note n, float d) {
        n.scale = Math.max(0.5f, Math.min(1.5f, n.scale + d));
        changed(n);
    }

    private void drawMenu(Gfx g) {
        List<Item> items = menu.get();
        int w = 60;
        for (Item i : items) w = Math.max(w, g.width(i.label) + 20);
        int step = Math.max(9, Math.min(13, (screenH - 8) / items.size()));
        int h = items.size() * step + 4;
        int x = Math.max(2, Math.min(menuX, screenW - w - 2)), y = Math.max(2, Math.min(menuY, screenH - h - 2));
        ui.area(0, 0, screenW, screenH, null, (a, b, c) -> menu = null);
        Ui.round(g, x + 1, y + 2, w + 2, h + 2, 7, 0x50000000);
        Ui.round(g, x - 2, y - 2, w + 4, h + 4, 7, Theme.frame());
        Ui.round(g, x, y, w, h, 5, Theme.PAPER);
        ui.area(x, y, w, h, null, (a, b, c) -> { });
        int iy = y + 2;
        for (Item i : items) {
            if (ui.over(x + 2, iy, w - 4, step)) Ui.box(g, x + 2, iy, w - 4, step, Theme.HOVER);
            if (i.color != 0) g.fill(x + w - 9, iy + step / 2 - 2, x + w - 5, iy + step / 2 + 2, i.color);
            g.text(i.label, x + 6, iy + (step - 8) / 2, i.color == Theme.DANGER ? Theme.DANGER : Theme.TEXT);
            ui.area(x + 2, iy, w - 4, step, null, (a, b, c) -> { if (!i.stay) menu = null; i.run.run(); });
            iy += step;
        }
    }

    public boolean closeMenu() {
        if (menu != null) { menu = null; return true; }
        if (settingsOpen && !settingsOnly) { settingsOpen = false; return true; }
        return false;
    }

    // ---------- виджеты ----------

    private void drawWidgets(Gfx g, Ui u) {
        for (Shelf s : shelves()) for (Note n : s.notes) if (n.pinned && shown(n)) drawWidget(g, n, u);
    }

    private void drawWidget(Gfx g, Note n, Ui u) {
        float sc = n.scale;
        int w = n.w, h = n.collapsed ? 13 : n.h;
        int x = Math.max(0, Math.min(n.x, screenW - Math.round(w * sc)));
        int y = Math.max(0, Math.min(n.y, screenH - Math.round(13 * sc)));
        int alpha = (new int[]{0x40, 0x80, 0xC0, 0xF4}[n.alpha] * set.opacity / 100) << 24;
        g.push(x, y, sc);
        Ui.round(g, 1, 2, w, h, 7, 0x30000000);
        Ui.round(g, -2, -2, w + 4, h + 4, 8, alpha | (Theme.leather() & 0xFFFFFF));
        if (!n.collapsed) Ui.round(g, 0, 13, w, h - 13, 5, alpha | (Theme.PAPER & 0xFFFFFF));
        Ui.ribbon(g, w - (u != null ? 44 : 38), h - 2, 6, tab(n));
        Ui.round(g, 2, 3, 4, 7, 2, tab(n));
        g.text(Ui.fit(g, title(n), w - (u != null ? 40 : 36)), 9, 3, Theme.HEAD);
        if (u == null) {
            String c = n.doneCount() + "/" + n.lines.size();
            g.text(c, w - g.width(c) - 3, 3, Theme.GOLD);
        } else {
            u.transform(x, y, sc);
            widgetBoxes.add(new int[]{x, y, Math.round(w * sc), Math.round(h * sc)});
            widgetNotes.add(n);
            u.area(0, 0, w, h, null, (mx, my, b) -> { stopEdit(); if (b == 1) widgetMenu(n, mx, my); });
            u.area(0, 0, w, 13, host.tr("widget_hint"), (mx, my, b) -> {
                if (b == 1) { widgetMenu(n, mx, my); return; }
                dragMode = 1; drag = n; grabX = mx - x; grabY = my - y;
            });
            button(g, w - 28, -1, 13, "...", Theme.BUTTON, "menu", (mx, my, c) -> widgetMenu(n, mx, my));
            button(g, w - 14, -1, 13, "x", Theme.BUTTON, "unpin", (a, b, c) -> togglePin(n));
        }
        if (!n.collapsed) {
            int offset = Math.max(0, Math.min(widgetScroll.getOrDefault(n, 0), n.lines.size() - 1));
            widgetScroll.put(n, offset);
            int ly = 16;
            for (int i = offset; i < n.lines.size() && ly + 9 <= h; i++) {
                Line l = n.lines.get(i);
                int ix = 4 + l.indent * 7;
                if (l.priority > 0) g.fill(1, ly, 3, ly + 8, Theme.PRIORITY[l.priority]);
                Ui.check(g, ix, ly, l.done, Theme.TABS[n.color]);
                if (u != null) u.area(ix - 1, ly - 1, 11, ROW, null, (a, b, c) -> { l.done = !l.done; changed(n); });
                int tx = ix + 11;
                String text = (n.numbered ? n.number(i) + " " : "") + l.text;
                if (l.item != null) {
                    String cnt = counter(l);
                    g.text(cnt, w - g.width(cnt) - 3, ly, l.done ? Theme.TABS[2] : Theme.FADED);
                    int span = w - tx - 3, bar = l.have <= 0 ? 0 : Math.min(span, span * l.have / Math.max(1, l.goal));
                    g.fill(tx, ly + 9, tx + bar, ly + 10, l.done ? Theme.TABS[2] : Theme.TABS[n.color]);
                }
                for (int[] s : Ui.wrap(g, text, Math.max(20, w - tx - 3 - extra(g, l)))) {
                    if (ly + 9 > h) break;
                    String part = text.substring(s[0], s[1]);
                    g.text(part, tx, ly, l.done ? Theme.FADED : Theme.TEXT);
                    if (l.done) g.fill(tx, ly + 4, tx + g.width(part), ly + 5, Theme.FADED);
                    ly += ROW;
                }
            }
            if (u != null) {
                Ui.grip(g, w, h, Theme.flat ? Theme.FADED : Theme.leather());
                u.area(w - 11, h - 11, 11, 11, host.tr("resize"), (mx, my, c) -> {
                    dragMode = 2; drag = n; grabX = Math.round(n.w * sc) - mx; grabY = Math.round(n.h * sc) - my;
                });
            }
        }
        if (u != null) u.reset();
        g.pop();
    }

    // ---------- ввод ----------

    public boolean click(int mx, int my, int button) { return ui.click(mx, my, button); }

    public void drag(int mx, int my) {
        if (dragMode == 0) return;
        if (dragMode == 3) { lineDrag(my); return; }
        if (drag == null) {
            if (dragMode == 1) { win.x = mx - grabX; win.y = my - grabY; }
            else { win.w = Math.round((mx + grabX) / win.scale); win.h = Math.round((my + grabY) / win.scale); }
            win.fit(screenW, screenH);
            win.touch();
        } else {
            if (dragMode == 1) {
                drag.x = Math.max(0, Math.min(mx - grabX, screenW - Math.round(drag.w * drag.scale)));
                drag.y = Math.max(0, Math.min(my - grabY, screenH - Math.round(13 * drag.scale)));
            } else {
                drag.w = Math.max(60, Math.min(300, Math.round((mx + grabX) / drag.scale)));
                drag.h = Math.max(30, Math.min(300, Math.round((my + grabY) / drag.scale)));
            }
            changed(drag);
        }
    }

    public void release() {
        if (dragMode == 3 && reordering) dropLine();
        if (dragMode == 3) { dragLine = null; dragLineNote = null; reordering = false; dropRow = -1; }
        if (dragMode != 0) { dragMode = 0; drag = null; save(); }
    }

    /** Колесо листает, Ctrl + колесо меняет размер того, что под курсором. */
    public void scroll(int mx, int my, double delta, boolean ctrl) {
        if (menu != null || delta == 0) return;
        int d = delta > 0 ? -1 : 1;
        if (quickMode || settingsOpen) return;
        if (searching) { searchScroll = Math.max(0, Math.min(Math.max(0, hits.size() - searchVisible), searchScroll + d)); return; }
        int bw = Math.round(win.w * win.scale), bh = Math.round(win.h * win.scale);
        if (mx >= win.x && mx < win.x + bw && my >= win.y && my < win.y + bh) {
            if (ctrl) scaleBook(-d * 0.05f);
            else if (!win.hideList && mx < win.x + Math.min(76, win.w / 3) * win.scale) listScroll = Math.max(0, Math.min(maxListScroll, listScroll + d));
            else scroll = Math.max(0, Math.min(maxScroll, scroll + d * 2));
            return;
        }
        for (int i = widgetBoxes.size() - 1; i >= 0; i--) {
            int[] b = widgetBoxes.get(i);
            if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                Note n = widgetNotes.get(i);
                if (ctrl) scaleNote(n, -d * 0.05f);
                else widgetScroll.put(n, Math.max(0, widgetScroll.getOrDefault(n, 0) + d));
                return;
            }
        }
    }

    public boolean type(char c) {
        if (quickMode || searching) {
            if (c < 32 || c == 127 || c == '§') return false;
            finsert(String.valueOf(c));
            return true;
        }
        if (!editing || c < 32 || c == 127 || c == '§') return false;
        insert(String.valueOf(c));
        return true;
    }

    private void insert(String s) {
        String v = value();
        int room = (editLine == null ? 48 : 500) - v.length();
        if (room <= 0) return;
        if (s.length() > room) s = s.substring(0, room);
        value(v.substring(0, cursor) + s + v.substring(cursor));
        cursor += s.length();
        followCursor = true;
    }

    public boolean key(Key k, boolean shift) {
        if (quickMode || searching) return fieldKey(k);
        if (!editing) return false;
        String v = value();
        Note n = editNote;
        Line l = editLine;
        int i = l == null ? -1 : n.lines.indexOf(l);
        followCursor = true;
        switch (k) {
            case ESCAPE: stopEdit(); break;
            case LEFT: cursor = Math.max(0, cursor - 1); break;
            case RIGHT: cursor = Math.min(v.length(), cursor + 1); break;
            case HOME: cursor = 0; break;
            case END: cursor = v.length(); break;
            case BACKSPACE:
                if (cursor > 0) { value(v.substring(0, cursor - 1) + v.substring(cursor)); cursor--; }
                else if (l != null && v.isEmpty() && n.lines.size() > 1) {
                    removeLine(n, l);
                    Line p = n.lines.get(Math.max(0, i - 1));
                    edit(n, p, p.text.length());
                }
                break;
            case DELETE: if (cursor < v.length()) value(v.substring(0, cursor) + v.substring(cursor + 1)); break;
            case ENTER:
                if (l == null) {
                    if (n.lines.isEmpty()) addLine(n, 0, "", 0); else edit(n, n.lines.get(0), n.lines.get(0).text.length());
                } else {
                    String rest = v.substring(cursor);
                    value(v.substring(0, cursor));
                    addLine(n, i + 1, rest, l.indent);
                    cursor = 0;
                }
                break;
            case TAB: if (l != null) { l.indent = Math.max(0, Math.min(2, l.indent + (shift ? -1 : 1))); changed(n); } break;
            case UP: if (i > 0) edit(n, n.lines.get(i - 1), cursor); else if (i == 0) edit(n, null, cursor); break;
            case DOWN: if (i + 1 < n.lines.size()) edit(n, n.lines.get(i + 1), cursor); break;
            case PASTE: {
                String[] parts = host.clipboard().replace("\r", "").replace("§", "").replace("\t", " ").split("\n");
                if (parts.length == 0) break;
                insert(parts[0]);
                if (l != null) for (int p = 1; p < Math.min(parts.length, 200); p++) {
                    String s = parts[p].length() > 500 ? parts[p].substring(0, 500) : parts[p];
                    addLine(n, n.lines.indexOf(editLine) + 1, s, l.indent);
                }
                break;
            }
            case COPY: host.clipboard(v); break;
            default: break;
        }
        return true;
    }
}
