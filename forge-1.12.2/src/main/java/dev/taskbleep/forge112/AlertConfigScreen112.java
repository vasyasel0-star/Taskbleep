package dev.taskbleep.forge112;

import dev.taskbleep.core.AlertConfig;
import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.core.SoundFolder;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.Sys;

public class AlertConfigScreen112 extends GuiScreen {
    private enum Tab {
        GENERAL("gui.taskbleep.tab.general"),
        SOUND("gui.taskbleep.tab.sound"),
        PLAYERS("gui.taskbleep.tab.players"),
        MOBS("gui.taskbleep.tab.mobs"),
        EVENTS("gui.taskbleep.tab.events"),
        WHITELIST("gui.taskbleep.tab.whitelist");

        final String key;

        Tab(String key) {
            this.key = key;
        }
    }

    private static final class Head {
        final int y;
        final String key;

        Head(int y, String key) {
            this.y = y;
            this.key = key;
        }
    }

    private static final class BtnAction {
        final int id;
        final Runnable onClick;
        final String tipKey;

        BtnAction(int id, Runnable onClick, String tipKey) {
            this.id = id;
            this.onClick = onClick;
            this.tipKey = tipKey;
        }
    }

    private static final int COL_W = 156;
    private static final int FULL_W = 320;
    private static final int ROW = 22;

    private static Tab lastTab = Tab.GENERAL;

    private final GuiScreen parent;
    private Tab tab = lastTab;
    private int cx;
    private int cy;
    private int nextId;
    private final List<Head> heads = new ArrayList<Head>();
    private final List<BtnAction> actions = new ArrayList<BtnAction>();
    private final List<SliderBtn> sliders = new ArrayList<SliderBtn>();
    private String hintKey;
    private int hintY;
    private int hiddenWhitelist;
    private int whitelistSize;
    private GuiTextField kwBox;
    private GuiTextField nameBox;
    private GuiButton fileBtn;

    public AlertConfigScreen112(GuiScreen parent) {
        this.parent = parent;
    }

    private int x(int col) {
        return col == 1 ? cx + 4 : cx - 160;
    }

    private int w(int col) {
        return col == 2 ? FULL_W : COL_W;
    }

    private void next() {
        cy += ROW;
    }

    private void head(String key) {
        cy += 2;
        heads.add(new Head(cy, key));
        cy += 14;
    }

    private void hint(String key) {
        hintKey = key;
        hintY = cy + 4;
    }

    private static String tr(String key, Object... args) {
        return I18n.format(key, args);
    }

    private void rebuild() {
        initGui();
    }

    private static String toggleText(String key, boolean v) {
        return tr(key) + ": " + (v ? TextFormatting.GREEN + tr("options.on") : TextFormatting.RED + tr("options.off"));
    }

    private void toggle(int col, String key, Supplier<Boolean> get, Consumer<Boolean> set) {
        int id = nextId++;
        GuiButton b = new GuiButton(id, x(col), cy, w(col), 20, toggleText(key, get.get()));
        this.buttonList.add(b);
        actions.add(new BtnAction(id, () -> {
            boolean nv = !get.get();
            set.accept(nv);
            b.displayString = toggleText(key, nv);
        }, key + ".tip"));
    }

    private void slider(int col, String key, String unitKey, int min, int max, int cur, Consumer<Integer> set) {
        int id = nextId++;
        SliderBtn s = new SliderBtn(id, x(col), cy, w(col), 20, tr(key), tr(unitKey), min, max, cur, set);
        this.buttonList.add(s);
        sliders.add(s);
        actions.add(new BtnAction(id, null, key + ".tip"));
    }

    private GuiButton button(int col, String key, Runnable onClick) {
        int id = nextId++;
        GuiButton b = new GuiButton(id, x(col), cy, w(col), 20, tr(key));
        this.buttonList.add(b);
        actions.add(new BtnAction(id, onClick, key + ".tip"));
        return b;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        heads.clear();
        actions.clear();
        sliders.clear();
        hintKey = null;
        kwBox = null;
        nameBox = null;
        fileBtn = null;
        nextId = 1;
        cx = this.width / 2;

        Tab[] tabs = Tab.values();
        int tw = 66;
        int gap = 2;
        int x0 = cx - (tabs.length * (tw + gap) - gap) / 2;
        for (int i = 0; i < tabs.length; i++) {
            final Tab t = tabs[i];
            int id = nextId++;
            GuiButton b = new GuiButton(id, x0 + i * (tw + gap), 20, tw, 20, tr(t.key));
            b.enabled = t != tab;
            this.buttonList.add(b);
            actions.add(new BtnAction(id, () -> {
                tab = t;
                lastTab = t;
                rebuild();
            }, null));
        }

        cy = 52;
        switch (tab) {
            case GENERAL: buildGeneral(); break;
            case SOUND: buildSound(); break;
            case PLAYERS: buildPlayers(); break;
            case MOBS: buildMobs(); break;
            case EVENTS: buildEvents(); break;
            case WHITELIST: buildWhitelist(); break;
        }

        int doneId = nextId++;
        this.buttonList.add(new GuiButton(doneId, cx - 100, this.height - 27, 200, 20, tr("gui.done")));
        actions.add(new BtnAction(doneId, this::closeScreen, null));
    }

    private void buildGeneral() {
        head("gui.taskbleep.sec.alerts");
        toggle(0, "gui.taskbleep.enabled", () -> AlertConfig.enabled, v -> AlertConfig.enabled = v);
        toggle(1, "gui.taskbleep.flash", () -> AlertConfig.flash, v -> AlertConfig.flash = v);
        next();

        head("gui.taskbleep.sec.afk");
        toggle(0, "gui.taskbleep.afk_mode", () -> AlertConfig.afkMode, v -> AlertConfig.afkMode = v);
        slider(1, "gui.taskbleep.afk_seconds", "gui.taskbleep.unit.sec", 5, 600,
                Math.min(600, AlertConfig.afkSeconds), v -> AlertConfig.afkSeconds = v);
        next();
        toggle(2, "gui.taskbleep.alert_focused", () -> AlertConfig.alertFocused, v -> AlertConfig.alertFocused = v);
        next();
        slider(2, "gui.taskbleep.cooldown", "gui.taskbleep.unit.sec", 0, 120,
                AlertConfig.cooldownSec, v -> AlertConfig.cooldownSec = v);
        next();
        toggle(2, "gui.taskbleep.summary", () -> AlertConfig.summary, v -> AlertConfig.summary = v);
    }

    private void buildSound() {
        SoundFolder.rescan();

        head("gui.taskbleep.sec.playback");
        toggle(0, "gui.taskbleep.sound", () -> AlertConfig.sound, v -> AlertConfig.sound = v);
        slider(1, "gui.taskbleep.volume", "gui.taskbleep.unit.pct", 0, 100,
                AlertConfig.soundVolume, v -> AlertConfig.soundVolume = v);
        next();

        head("gui.taskbleep.sec.choice");
        int typeId = nextId++;
        GuiButton typeBtn = new GuiButton(typeId, x(0), cy, w(0), 20,
                tr("gui.taskbleep.sound_type") + ": " + tr(AlertConfig.soundChoice.display));
        this.buttonList.add(typeBtn);
        actions.add(new BtnAction(typeId, () -> {
            SoundChoice[] vals = SoundChoice.values();
            SoundChoice nextVal = vals[(AlertConfig.soundChoice.ordinal() + 1) % vals.length];
            AlertConfig.soundChoice = nextVal;
            typeBtn.displayString = tr("gui.taskbleep.sound_type") + ": " + tr(nextVal.display);
            if (fileBtn != null) fileBtn.enabled = nextVal == SoundChoice.CUSTOM && !SoundFolder.names().isEmpty();
            AlertHandler112.playSound(nextVal, AlertConfig.soundVolume);
        }, "gui.taskbleep.sound_type.tip"));

        final List<String> files = SoundFolder.names();
        int fileId = nextId++;
        if (files.isEmpty()) {
            GuiButton none = new GuiButton(fileId, x(1), cy, w(1), 20, tr("gui.taskbleep.no_files"));
            none.enabled = false;
            fileBtn = none;
            this.buttonList.add(none);
            actions.add(new BtnAction(fileId, null, "gui.taskbleep.custom_file.tip"));
        } else {
            String cur = files.contains(AlertConfig.customSound) ? AlertConfig.customSound : files.get(0);
            AlertConfig.customSound = cur;
            GuiButton fb = new GuiButton(fileId, x(1), cy, w(1), 20, tr("gui.taskbleep.custom_file") + ": " + cur);
            fb.enabled = AlertConfig.soundChoice == SoundChoice.CUSTOM;
            fileBtn = fb;
            this.buttonList.add(fb);
            actions.add(new BtnAction(fileId, () -> {
                int idx = files.indexOf(AlertConfig.customSound);
                String nextFile = files.get((idx + 1) % files.size());
                AlertConfig.customSound = nextFile;
                fb.displayString = tr("gui.taskbleep.custom_file") + ": " + nextFile;
                AlertHandler112.playSound(SoundChoice.CUSTOM, AlertConfig.soundVolume);
            }, "gui.taskbleep.custom_file.tip"));
        }
        next();

        button(0, "gui.taskbleep.open_folder", () -> {
            SoundFolder.ensureFolder();
            Sys.openURL("file://" + SoundFolder.dir().toAbsolutePath().toString());
        });
        button(1, "gui.taskbleep.reload_sounds", () -> {
            SoundFolder.rescan();
            rebuild();
        });
        next();

        button(0, "gui.taskbleep.play_now", () -> AlertHandler112.playSound(AlertConfig.soundChoice, AlertConfig.soundVolume));
        button(1, "gui.taskbleep.test", () -> {
            AlertHandler112.INSTANCE.scheduleTest(5000);
            closeScreen();
            AlertHandler112.INSTANCE.chat(new TextComponentTranslation("msg.taskbleep.test_scheduled"));
        });
        next();
        hint("gui.taskbleep.hint.sound");
    }

    private void buildPlayers() {
        head("gui.taskbleep.sec.nearby");
        toggle(0, "gui.taskbleep.nearby", () -> AlertConfig.nearby, v -> AlertConfig.nearby = v);
        slider(1, "gui.taskbleep.radius", "gui.taskbleep.unit.blocks", 5, 256,
                AlertConfig.radius, v -> AlertConfig.radius = v);
        next();
        slider(0, "gui.taskbleep.scan", "gui.taskbleep.unit.ticks", 5, 100,
                AlertConfig.scanTicks, v -> AlertConfig.scanTicks = v);
        slider(1, "gui.taskbleep.player_cd", "gui.taskbleep.unit.sec", 0, 600,
                AlertConfig.playerCdSec, v -> AlertConfig.playerCdSec = v);
        next();

        head("gui.taskbleep.sec.filters");
        toggle(0, "gui.taskbleep.ignore_npcs", () -> AlertConfig.ignoreNpcs, v -> AlertConfig.ignoreNpcs = v);
        toggle(1, "gui.taskbleep.ignore_spec", () -> AlertConfig.ignoreSpec, v -> AlertConfig.ignoreSpec = v);
        next();
        toggle(0, "gui.taskbleep.ignore_team", () -> AlertConfig.ignoreTeam, v -> AlertConfig.ignoreTeam = v);
        next();
        hint("gui.taskbleep.hint.players");
    }

    private void buildMobs() {
        head("gui.taskbleep.sec.mobs");
        toggle(0, "gui.taskbleep.mobs", () -> AlertConfig.mobs, v -> AlertConfig.mobs = v);
        slider(1, "gui.taskbleep.mob_radius", "gui.taskbleep.unit.blocks", 5, 256,
                AlertConfig.mobRadius, v -> AlertConfig.mobRadius = v);
        next();
        slider(2, "gui.taskbleep.mob_cd", "gui.taskbleep.unit.sec", 0, 600,
                AlertConfig.mobCdSec, v -> AlertConfig.mobCdSec = v);
        next();
        hint("gui.taskbleep.hint.mobs");
    }

    private void buildEvents() {
        head("gui.taskbleep.sec.self");
        toggle(0, "gui.taskbleep.low_health", () -> AlertConfig.lowHealth, v -> AlertConfig.lowHealth = v);
        slider(1, "gui.taskbleep.low_health_thr", "gui.taskbleep.unit.hp", 1, 19,
                AlertConfig.lowHealthThr, v -> AlertConfig.lowHealthThr = v);
        next();
        toggle(0, "gui.taskbleep.damage", () -> AlertConfig.damage, v -> AlertConfig.damage = v);
        toggle(1, "gui.taskbleep.death", () -> AlertConfig.death, v -> AlertConfig.death = v);
        next();
        toggle(0, "gui.taskbleep.inv_full", () -> AlertConfig.invFull, v -> AlertConfig.invFull = v);
        toggle(1, "gui.taskbleep.low_food", () -> AlertConfig.lowFood, v -> AlertConfig.lowFood = v);
        next();
        toggle(0, "gui.taskbleep.durability", () -> AlertConfig.durability, v -> AlertConfig.durability = v);
        slider(1, "gui.taskbleep.durability_left", "gui.taskbleep.unit.uses", 1, 200,
                AlertConfig.durabilityLeft, v -> AlertConfig.durabilityLeft = v);
        next();
        toggle(0, "gui.taskbleep.disconnect", () -> AlertConfig.disconnect, v -> AlertConfig.disconnect = v);
        toggle(1, "gui.taskbleep.mention", () -> AlertConfig.mention, v -> AlertConfig.mention = v);
        next();

        kwBox = new GuiTextField(nextId++, this.fontRenderer, x(2), cy, w(2), 20);
        kwBox.setMaxStringLength(256);
        kwBox.setText(AlertConfig.keywords);
    }

    private void buildWhitelist() {
        int x = cx - 160;
        int y = cy + 2;

        nameBox = new GuiTextField(nextId++, this.fontRenderer, x, y, 196, 20);
        nameBox.setMaxStringLength(32);

        int addId = nextId++;
        this.buttonList.add(new GuiButton(addId, x + 200, y, 56, 20, tr("gui.taskbleep.wl_add")));
        actions.add(new BtnAction(addId, () -> {
            if (AlertConfig.whitelistAdd(nameBox.getText())) rebuild();
        }, null));

        int nbId = nextId++;
        this.buttonList.add(new GuiButton(nbId, x + 260, y, 60, 20, tr("gui.taskbleep.wl_nearby")));
        actions.add(new BtnAction(nbId, () -> {
            AlertHandler112.INSTANCE.whitelistNearby();
            rebuild();
        }, "gui.taskbleep.wl_nearby.tip"));

        List<String> names = AlertConfig.whitelistNames();
        whitelistSize = names.size();
        int shown = Math.min(names.size(), 15);
        hiddenWhitelist = names.size() - shown;
        for (int i = 0; i < shown; i++) {
            final String name = names.get(i);
            int col = i % 3;
            int row = i / 3;
            int rmId = nextId++;
            this.buttonList.add(new GuiButton(rmId, x + col * 108, y + 28 + row * ROW, 104, 20, "[x] " + name));
            actions.add(new BtnAction(rmId, () -> {
                AlertConfig.whitelistRemove(name);
                rebuild();
            }, null));
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        for (BtnAction a : actions) {
            if (a.id == button.id && a.onClick != null) {
                a.onClick.run();
                return;
            }
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (kwBox != null) kwBox.updateCursorCounter();
        if (nameBox != null) nameBox.updateCursorCounter();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (kwBox != null) kwBox.mouseClicked(mouseX, mouseY, mouseButton);
        if (nameBox != null) nameBox.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (kwBox != null && kwBox.textboxKeyTyped(typedChar, keyCode)) {
            AlertConfig.keywords = kwBox.getText();
            return;
        }
        if (nameBox != null && nameBox.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        int px0 = cx - 168;
        int px1 = cx + 168;
        int py0 = 44;
        int py1 = this.height - 34;
        Gui.drawRect(px0, py0, px1, py1, 0xA0000000);
        Gui.drawRect(px0, py0, px1, py0 + 1, 0x60FFFFFF);
        Gui.drawRect(px0, py1 - 1, px1, py1, 0x60FFFFFF);
        Gui.drawRect(px0, py0, px0 + 1, py1, 0x60FFFFFF);
        Gui.drawRect(px1 - 1, py0, px1, py1, 0x60FFFFFF);

        drawCenteredString(this.fontRenderer, tr("gui.taskbleep.title"), this.width / 2, 6, 0xFFAA00);

        for (Head h : heads) {
            String s = TextFormatting.GOLD + tr(h.key);
            this.fontRenderer.drawStringWithShadow(s, cx - 160, h.y + 1, 0xFFFFFF);
            int tx = cx - 160 + this.fontRenderer.getStringWidth(s) + 6;
            Gui.drawRect(tx, h.y + 5, cx + 160, h.y + 6, 0x40FFFFFF);
        }

        if (hintKey != null) {
            this.fontRenderer.drawSplitString(tr(hintKey), cx - 160, hintY, FULL_W, 0xAAAAAA);
        }
        if (tab == Tab.WHITELIST) {
            if (whitelistSize == 0) {
                this.fontRenderer.drawSplitString(tr("gui.taskbleep.wl_empty"), cx - 160, 84, FULL_W, 0xAAAAAA);
            } else if (hiddenWhitelist > 0) {
                drawCenteredString(this.fontRenderer, tr("gui.taskbleep.wl_more", hiddenWhitelist),
                        cx, 54 + 28 + 5 * ROW + 2, 0xAAAAAA);
            }
        }

        this.fontRenderer.drawStringWithShadow("Taskbleep by STX-MODS", 4, this.height - 12, 0x777777);

        if (kwBox != null) kwBox.drawTextBox();
        if (nameBox != null) nameBox.drawTextBox();

        super.drawScreen(mouseX, mouseY, partialTicks);

        for (GuiButton b : this.buttonList) {
            if (b.isMouseOver()) {
                for (BtnAction a : actions) {
                    if (a.id == b.id && a.tipKey != null) {
                        drawHoveringText(this.fontRenderer.listFormattedStringToWidth(tr(a.tipKey), 200), mouseX, mouseY);
                        break;
                    }
                }
                break;
            }
        }
    }

    private void closeScreen() {
        AlertConfig.save();
        this.mc.displayGuiScreen(parent);
    }

    @Override
    public void onGuiClosed() {
        AlertConfig.save();
    }

    private static final class SliderBtn extends GuiButton {
        private final String label;
        private final String unit;
        private final int min;
        private final int max;
        private final Consumer<Integer> onChange;
        private double value;
        private boolean dragging;

        SliderBtn(int id, int x, int y, int w, int h, String label, String unit,
                  int min, int max, int cur, Consumer<Integer> onChange) {
            super(id, x, y, w, h, "");
            this.label = label;
            this.unit = unit;
            this.min = min;
            this.max = max;
            this.onChange = onChange;
            this.value = (double) (Math.max(min, Math.min(max, cur)) - min) / (double) (max - min);
            updateText();
        }

        private int current() {
            return min + (int) Math.round(value * (max - min));
        }

        private void updateText() {
            this.displayString = label + ": " + current() + " " + unit;
        }

        private void setFromMouse(int mouseX) {
            value = Math.max(0.0D, Math.min(1.0D, (double) (mouseX - (this.x + 4)) / (double) (this.width - 8)));
            updateText();
            onChange.accept(current());
        }

        @Override
        protected int getHoverState(boolean mouseOver) {
            return 0;
        }

        @Override
        protected void mouseDragged(net.minecraft.client.Minecraft mc, int mouseX, int mouseY) {
            if (this.visible) {
                if (this.dragging) {
                    setFromMouse(mouseX);
                }
                mc.getTextureManager().bindTexture(BUTTON_TEXTURES);
                net.minecraft.client.renderer.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                int sx = this.x + (int) (this.value * (double) (this.width - 8));
                this.drawTexturedModalRect(sx, this.y, 0, 66, 4, 20);
                this.drawTexturedModalRect(sx + 4, this.y, 196, 66, 4, 20);
            }
        }

        @Override
        public boolean mousePressed(net.minecraft.client.Minecraft mc, int mouseX, int mouseY) {
            if (super.mousePressed(mc, mouseX, mouseY)) {
                setFromMouse(mouseX);
                this.dragging = true;
                return true;
            }
            return false;
        }

        @Override
        public void mouseReleased(int mouseX, int mouseY) {
            this.dragging = false;
        }
    }
}
