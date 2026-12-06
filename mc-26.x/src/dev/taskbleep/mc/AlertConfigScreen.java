package dev.taskbleep.mc;

import dev.taskbleep.core.AlertConfig;
import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.core.SoundFolder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public class AlertConfigScreen extends Screen {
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

    private static final int COL_W = 156;
    private static final int FULL_W = 320;
    private static final int ROW = 22;

    private static Tab lastTab = Tab.GENERAL;

    private final Screen parent;
    private Tab tab = lastTab;
    private int cx;
    private int cy;
    private final List<Head> heads = new ArrayList<Head>();
    private String hintKey;
    private int hintY;
    private int hiddenWhitelist;
    private int whitelistSize;
    private EditBox nameBox;
    private AbstractWidget fileBtn;

    public AlertConfigScreen(Screen parent) {
        super(Component.translatable("gui.taskbleep.title"));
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

    private static Component tip(String key) {
        return Component.translatable(key + ".tip");
    }

    private static Component toggleLabel(String key, boolean v) {
        return Component.translatable(key)
                .append(Component.literal(": "))
                .append(Component.translatable(v ? "options.on" : "options.off")
                        .withStyle(v ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private void toggle(int col, String key, boolean cur, Consumer<Boolean> set) {
        final boolean[] state = {cur};
        addRenderableWidget(Button.builder(toggleLabel(key, state[0]), btn -> {
            state[0] = !state[0];
            set.accept(state[0]);
            btn.setMessage(toggleLabel(key, state[0]));
        }).bounds(x(col), cy, w(col), 20).tooltip(Tooltip.create(tip(key))).build());
    }

    private void slider(int col, String key, String unitKey, int min, int max, int cur, Consumer<Integer> set) {
        IntSlider s = new IntSlider(x(col), cy, w(col), 20,
                Component.translatable(key), Component.translatable(unitKey), min, max, cur, set);
        s.setTooltip(Tooltip.create(tip(key)));
        addRenderableWidget(s);
    }

    private Button button(int col, String key, Button.OnPress press) {
        Button b = Button.builder(Component.translatable(key), press)
                .bounds(x(col), cy, w(col), 20)
                .tooltip(Tooltip.create(tip(key)))
                .build();
        addRenderableWidget(b);
        return b;
    }

    @Override
    protected void init() {
        cx = this.width / 2;
        heads.clear();
        hintKey = null;

        Tab[] tabs = Tab.values();
        int tw = 66;
        int gap = 2;
        int x0 = cx - (tabs.length * (tw + gap) - gap) / 2;
        for (int i = 0; i < tabs.length; i++) {
            final Tab t = tabs[i];
            Button b = Button.builder(Component.translatable(t.key), btn -> {
                tab = t;
                lastTab = t;
                rebuildWidgets();
            }).bounds(x0 + i * (tw + gap), 20, tw, 20).build();
            b.active = t != tab;
            addRenderableWidget(b);
        }

        cy = 52;
        switch (tab) {
            case GENERAL -> buildGeneral();
            case SOUND -> buildSound();
            case PLAYERS -> buildPlayers();
            case MOBS -> buildMobs();
            case EVENTS -> buildEvents();
            case WHITELIST -> buildWhitelist();
        }

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(cx - 100, this.height - 27, 200, 20).build());
    }

    private void buildGeneral() {
        head("gui.taskbleep.sec.alerts");
        toggle(0, "gui.taskbleep.enabled", AlertConfig.enabled, v -> AlertConfig.enabled = v);
        toggle(1, "gui.taskbleep.flash", AlertConfig.flash, v -> AlertConfig.flash = v);
        next();

        head("gui.taskbleep.sec.afk");
        toggle(0, "gui.taskbleep.afk_mode", AlertConfig.afkMode, v -> AlertConfig.afkMode = v);
        slider(1, "gui.taskbleep.afk_seconds", "gui.taskbleep.unit.sec", 5, 600,
                Math.min(600, AlertConfig.afkSeconds), v -> AlertConfig.afkSeconds = v);
        next();
        toggle(2, "gui.taskbleep.alert_focused", AlertConfig.alertFocused, v -> AlertConfig.alertFocused = v);
        next();
        slider(2, "gui.taskbleep.cooldown", "gui.taskbleep.unit.sec", 0, 120,
                AlertConfig.cooldownSec, v -> AlertConfig.cooldownSec = v);
        next();
        toggle(2, "gui.taskbleep.summary", AlertConfig.summary, v -> AlertConfig.summary = v);
    }

    private void buildSound() {
        SoundFolder.rescan();

        head("gui.taskbleep.sec.playback");
        toggle(0, "gui.taskbleep.sound", AlertConfig.sound, v -> AlertConfig.sound = v);
        slider(1, "gui.taskbleep.volume", "gui.taskbleep.unit.pct", 0, 100,
                AlertConfig.soundVolume, v -> AlertConfig.soundVolume = v);
        next();

        head("gui.taskbleep.sec.choice");
        addRenderableWidget(Button.builder(
                Component.translatable("gui.taskbleep.sound_type")
                        .append(Component.literal(": "))
                        .append(Component.translatable(AlertConfig.soundChoice.display)),
                btn -> {
                    SoundChoice[] vals = SoundChoice.values();
                    SoundChoice nextVal = vals[(AlertConfig.soundChoice.ordinal() + 1) % vals.length];
                    AlertConfig.soundChoice = nextVal;
                    btn.setMessage(Component.translatable("gui.taskbleep.sound_type")
                            .append(Component.literal(": "))
                            .append(Component.translatable(nextVal.display)));
                    if (fileBtn != null) fileBtn.active = nextVal == SoundChoice.CUSTOM && !SoundFolder.names().isEmpty();
                    AlertHandler.playSound(nextVal, AlertConfig.soundVolume);
                })
                .bounds(x(0), cy, w(0), 20)
                .tooltip(Tooltip.create(tip("gui.taskbleep.sound_type")))
                .build());

        final List<String> files = SoundFolder.names();
        if (files.isEmpty()) {
            Button none = Button.builder(Component.translatable("gui.taskbleep.no_files"), b -> {})
                    .bounds(x(1), cy, w(1), 20)
                    .tooltip(Tooltip.create(tip("gui.taskbleep.custom_file")))
                    .build();
            none.active = false;
            fileBtn = none;
            addRenderableWidget(none);
        } else {
            String cur = files.contains(AlertConfig.customSound) ? AlertConfig.customSound : files.get(0);
            AlertConfig.customSound = cur;
            Button fb = Button.builder(
                    Component.translatable("gui.taskbleep.custom_file").append(Component.literal(": " + cur)),
                    btn -> {
                        int idx = files.indexOf(AlertConfig.customSound);
                        String nextFile = files.get((idx + 1) % files.size());
                        AlertConfig.customSound = nextFile;
                        btn.setMessage(Component.translatable("gui.taskbleep.custom_file").append(Component.literal(": " + nextFile)));
                        AlertHandler.playSound(SoundChoice.CUSTOM, AlertConfig.soundVolume);
                    })
                    .bounds(x(1), cy, w(1), 20)
                    .tooltip(Tooltip.create(tip("gui.taskbleep.custom_file")))
                    .build();
            fb.active = AlertConfig.soundChoice == SoundChoice.CUSTOM;
            fileBtn = fb;
            addRenderableWidget(fb);
        }
        next();

        button(0, "gui.taskbleep.open_folder", b -> {
            SoundFolder.ensureFolder();
            Util.getPlatform().openFile(SoundFolder.dir().toFile());
        });
        button(1, "gui.taskbleep.reload_sounds", b -> {
            SoundFolder.rescan();
            rebuildWidgets();
        });
        next();

        button(0, "gui.taskbleep.play_now", b -> AlertHandler.playSound(AlertConfig.soundChoice, AlertConfig.soundVolume));
        button(1, "gui.taskbleep.test", b -> {
            AlertHandler.INSTANCE.scheduleTest(5000);
            onClose();
            AlertHandler.INSTANCE.chat(Component.translatable("msg.taskbleep.test_scheduled"));
        });
        next();
        hint("gui.taskbleep.hint.sound");
    }

    private void buildPlayers() {
        head("gui.taskbleep.sec.nearby");
        toggle(0, "gui.taskbleep.nearby", AlertConfig.nearby, v -> AlertConfig.nearby = v);
        slider(1, "gui.taskbleep.radius", "gui.taskbleep.unit.blocks", 5, 256,
                AlertConfig.radius, v -> AlertConfig.radius = v);
        next();
        slider(0, "gui.taskbleep.scan", "gui.taskbleep.unit.ticks", 5, 100,
                AlertConfig.scanTicks, v -> AlertConfig.scanTicks = v);
        slider(1, "gui.taskbleep.player_cd", "gui.taskbleep.unit.sec", 0, 600,
                AlertConfig.playerCdSec, v -> AlertConfig.playerCdSec = v);
        next();

        head("gui.taskbleep.sec.filters");
        toggle(0, "gui.taskbleep.ignore_npcs", AlertConfig.ignoreNpcs, v -> AlertConfig.ignoreNpcs = v);
        toggle(1, "gui.taskbleep.ignore_spec", AlertConfig.ignoreSpec, v -> AlertConfig.ignoreSpec = v);
        next();
        toggle(0, "gui.taskbleep.ignore_team", AlertConfig.ignoreTeam, v -> AlertConfig.ignoreTeam = v);
        next();
        hint("gui.taskbleep.hint.players");
    }

    private void buildMobs() {
        head("gui.taskbleep.sec.mobs");
        toggle(0, "gui.taskbleep.mobs", AlertConfig.mobs, v -> AlertConfig.mobs = v);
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
        toggle(0, "gui.taskbleep.low_health", AlertConfig.lowHealth, v -> AlertConfig.lowHealth = v);
        slider(1, "gui.taskbleep.low_health_thr", "gui.taskbleep.unit.hp", 1, 19,
                AlertConfig.lowHealthThr, v -> AlertConfig.lowHealthThr = v);
        next();
        toggle(0, "gui.taskbleep.damage", AlertConfig.damage, v -> AlertConfig.damage = v);
        toggle(1, "gui.taskbleep.death", AlertConfig.death, v -> AlertConfig.death = v);
        next();
        toggle(0, "gui.taskbleep.inv_full", AlertConfig.invFull, v -> AlertConfig.invFull = v);
        toggle(1, "gui.taskbleep.low_food", AlertConfig.lowFood, v -> AlertConfig.lowFood = v);
        next();
        toggle(0, "gui.taskbleep.durability", AlertConfig.durability, v -> AlertConfig.durability = v);
        slider(1, "gui.taskbleep.durability_left", "gui.taskbleep.unit.uses", 1, 200,
                AlertConfig.durabilityLeft, v -> AlertConfig.durabilityLeft = v);
        next();
        toggle(0, "gui.taskbleep.disconnect", AlertConfig.disconnect, v -> AlertConfig.disconnect = v);
        toggle(1, "gui.taskbleep.mention", AlertConfig.mention, v -> AlertConfig.mention = v);
        next();

        EditBox kw = new EditBox(this.font, x(2), cy, w(2), 20, Component.translatable("gui.taskbleep.keywords"));
        kw.setMaxLength(256);
        kw.setValue(AlertConfig.keywords);
        kw.setHint(Component.translatable("gui.taskbleep.keywords"));
        kw.setTooltip(Tooltip.create(tip("gui.taskbleep.keywords")));
        kw.setResponder(s -> AlertConfig.keywords = s);
        addRenderableWidget(kw);
    }

    private void buildWhitelist() {
        int x = cx - 160;
        int y = cy + 2;

        nameBox = new EditBox(this.font, x, y, 196, 20, Component.translatable("gui.taskbleep.wl_name"));
        nameBox.setMaxLength(32);
        nameBox.setHint(Component.translatable("gui.taskbleep.wl_name"));
        addRenderableWidget(nameBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.taskbleep.wl_add"), b -> {
            if (AlertConfig.whitelistAdd(nameBox.getValue())) rebuildWidgets();
        }).bounds(x + 200, y, 56, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.taskbleep.wl_nearby"), b -> {
            AlertHandler.INSTANCE.whitelistNearby();
            rebuildWidgets();
        }).bounds(x + 260, y, 60, 20)
                .tooltip(Tooltip.create(tip("gui.taskbleep.wl_nearby"))).build());

        List<String> names = AlertConfig.whitelistNames();
        whitelistSize = names.size();
        int shown = Math.min(names.size(), 15);
        hiddenWhitelist = names.size() - shown;
        for (int i = 0; i < shown; i++) {
            final String name = names.get(i);
            int col = i % 3;
            int row = i / 3;
            addRenderableWidget(Button.builder(Component.literal("[x] " + name), b -> {
                AlertConfig.whitelistRemove(name);
                rebuildWidgets();
            }).bounds(x + col * 108, y + 28 + row * ROW, 104, 20).build());
        }
    }

    private void drawCentered(GuiGraphicsExtractor g, Component c, int x, int y, int color) {
        g.text(this.font, c, x - this.font.width(c) / 2, y, color);
    }

    private void drawWrap(GuiGraphicsExtractor g, Component c, int x, int y, int width, int color) {
        int yy = y;
        for (FormattedCharSequence line : this.font.split(c, width)) {
            g.text(this.font, line, x, yy, color);
            yy += 10;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);

        for (Head h : heads) {
            Component c = Component.translatable(h.key).withStyle(ChatFormatting.GOLD);
            g.text(this.font, c, cx - 160, h.y + 1, 0xFFFFFFFF);
            int tx = cx - 160 + this.font.width(c) + 6;
            g.fill(tx, h.y + 5, cx + 160, h.y + 6, 0x40FFFFFF);
        }

        if (hintKey != null) {
            drawWrap(g, Component.translatable(hintKey), cx - 160, hintY, FULL_W, 0xFFAAAAAA);
        }
        if (tab == Tab.WHITELIST) {
            if (whitelistSize == 0) {
                drawWrap(g, Component.translatable("gui.taskbleep.wl_empty"), cx - 160, 84, FULL_W, 0xFFAAAAAA);
            } else if (hiddenWhitelist > 0) {
                drawCentered(g, Component.translatable("gui.taskbleep.wl_more", hiddenWhitelist),
                        cx, 54 + 28 + 5 * ROW + 2, 0xFFAAAAAA);
            }
        }

        drawCentered(g, this.title, this.width / 2, 6, 0xFFFFAA00);
        g.text(this.font, "Taskbleep by STX-MODS", 4, this.height - 12, 0xFF777777, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int px0 = cx - 168;
        int px1 = cx + 168;
        int py0 = 44;
        int py1 = this.height - 34;
        g.fill(px0, py0, px1, py1, 0xA0000000);
        g.fill(px0, py0, px1, py0 + 1, 0x60FFFFFF);
        g.fill(px0, py1 - 1, px1, py1, 0x60FFFFFF);
        g.fill(px0, py0, px0 + 1, py1, 0x60FFFFFF);
        g.fill(px1 - 1, py0, px1, py1, 0x60FFFFFF);
    }

    @Override
    public void onClose() {
        AlertConfig.save();
        if (this.minecraft != null) this.minecraft.setScreenAndShow(parent);
    }

    private static final class IntSlider extends AbstractSliderButton {
        private final Component label;
        private final Component unit;
        private final int min;
        private final int max;
        private final Consumer<Integer> onChange;

        IntSlider(int x, int y, int w, int h, Component label, Component unit,
                  int min, int max, int cur, Consumer<Integer> onChange) {
            super(x, y, w, h, Component.empty(),
                    (double) (Math.max(min, Math.min(max, cur)) - min) / (double) (max - min));
            this.label = label;
            this.unit = unit;
            this.min = min;
            this.max = max;
            this.onChange = onChange;
            updateMessage();
        }

        private int current() {
            return min + (int) Math.round(this.value * (max - min));
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.empty().append(label).append(Component.literal(": " + current() + " ")).append(unit));
        }

        @Override
        protected void applyValue() {
            onChange.accept(current());
        }
    }
}
