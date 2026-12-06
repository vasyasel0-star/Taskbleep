package dev.taskbleep;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Settings screen: tabs on top, a dark panel with section headings, two columns of controls,
 * a tooltip on every control. Opened from Mods -> Taskbleep -> Config, /taskbleep config or a keybind.
 * Every change is applied immediately; the file is written when the screen closes.
 */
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

    private record Head(int y, String key) {}

    private static final int COL_W = 156;
    private static final int FULL_W = 320;
    private static final int ROW = 22;

    private static Tab lastTab = Tab.GENERAL;

    private final Screen parent;
    private Tab tab = lastTab;
    private int cx;
    private int cy;
    private final List<Head> heads = new ArrayList<>();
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

    // ------------------------------------------------------------------ layout helpers

    private int x(int col) {
        return col == 1 ? cx + 4 : cx - 160;
    }

    private int w(int col) {
        return col == 2 ? FULL_W : COL_W;
    }

    /** Next row. */
    private void next() {
        cy += ROW;
    }

    /** Section heading (drawn in render()). */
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

    private void toggle(int col, String key, boolean cur, Consumer<Boolean> set) {
        addRenderableWidget(CycleButton.booleanBuilder(
                        Component.translatable("options.on").withStyle(ChatFormatting.GREEN),
                        Component.translatable("options.off").withStyle(ChatFormatting.RED))
                .withInitialValue(cur)
                .withTooltip(v -> Tooltip.create(tip(key)))
                .create(x(col), cy, w(col), 20, Component.translatable(key), (btn, v) -> {
                    set.accept(v);
                    AlertConfig.bake();
                }));
    }

    private void slider(int col, String key, String unitKey, int min, int max, int cur, Consumer<Integer> set) {
        IntSlider s = new IntSlider(x(col), cy, w(col), 20,
                Component.translatable(key), Component.translatable(unitKey), min, max, cur, v -> {
                    set.accept(v);
                    AlertConfig.bake();
                });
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

    // ------------------------------------------------------------------ build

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
        toggle(0, "gui.taskbleep.enabled", AlertConfig.enabled, AlertConfig.ENABLED::set);
        toggle(1, "gui.taskbleep.flash", AlertConfig.flash, AlertConfig.FLASH::set);
        next();

        head("gui.taskbleep.sec.afk");
        toggle(0, "gui.taskbleep.afk_mode", AlertConfig.afkMode, AlertConfig.AFK_MODE::set);
        slider(1, "gui.taskbleep.afk_seconds", "gui.taskbleep.unit.sec", 5, 600, Math.min(600, AlertConfig.afkSeconds), AlertConfig.AFK_SECONDS::set);
        next();
        toggle(2, "gui.taskbleep.alert_focused", AlertConfig.alertFocused, AlertConfig.ALERT_FOCUSED::set);
        next();
        slider(2, "gui.taskbleep.cooldown", "gui.taskbleep.unit.sec", 0, 120, AlertConfig.cooldownSec, AlertConfig.COOLDOWN::set);
        next();
        toggle(2, "gui.taskbleep.summary", AlertConfig.summary, AlertConfig.SUMMARY::set);
    }

    private void buildSound() {
        CustomSounds.rescan();

        head("gui.taskbleep.sec.playback");
        toggle(0, "gui.taskbleep.sound", AlertConfig.sound, AlertConfig.SOUND::set);
        slider(1, "gui.taskbleep.volume", "gui.taskbleep.unit.pct", 0, 100, AlertConfig.soundVolume, AlertConfig.VOLUME::set);
        next();

        head("gui.taskbleep.sec.choice");
        CycleButton<SoundChoice> type = CycleButton.<SoundChoice>builder(s -> Component.translatable(s.display))
                .withValues(SoundChoice.values())
                .withInitialValue(AlertConfig.soundChoice)
                .withTooltip(v -> Tooltip.create(tip("gui.taskbleep.sound_type")))
                .create(x(0), cy, w(0), 20, Component.translatable("gui.taskbleep.sound_type"), (btn, v) -> {
                    AlertConfig.SOUND_TYPE.set(v);
                    AlertConfig.bake();
                    if (fileBtn != null) fileBtn.active = v == SoundChoice.CUSTOM && !CustomSounds.names().isEmpty();
                    AlertHandler.playSound(v, AlertConfig.soundVolume);
                });
        addRenderableWidget(type);

        List<String> files = CustomSounds.names();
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
            if (!cur.equals(AlertConfig.customSound)) {
                AlertConfig.CUSTOM_SOUND.set(cur);
                AlertConfig.bake();
            }
            CycleButton<String> fb = CycleButton.<String>builder(Component::literal)
                    .withValues(files)
                    .withInitialValue(cur)
                    .withTooltip(v -> Tooltip.create(tip("gui.taskbleep.custom_file")))
                    .create(x(1), cy, w(1), 20, Component.translatable("gui.taskbleep.custom_file"), (btn, v) -> {
                        AlertConfig.CUSTOM_SOUND.set(v);
                        AlertConfig.bake();
                        AlertHandler.playSound(SoundChoice.CUSTOM, AlertConfig.soundVolume);
                    });
            fb.active = AlertConfig.soundChoice == SoundChoice.CUSTOM;
            fileBtn = fb;
            addRenderableWidget(fb);
        }
        next();

        button(0, "gui.taskbleep.open_folder", b -> {
            CustomSounds.ensureFolder();
            Util.getPlatform().openFile(CustomSounds.dir().toFile());
        });
        button(1, "gui.taskbleep.reload_sounds", b -> {
            CustomSounds.rescan();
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
        toggle(0, "gui.taskbleep.nearby", AlertConfig.nearby, AlertConfig.NEARBY::set);
        slider(1, "gui.taskbleep.radius", "gui.taskbleep.unit.blocks", 5, 256, AlertConfig.radius, AlertConfig.RADIUS::set);
        next();
        slider(0, "gui.taskbleep.scan", "gui.taskbleep.unit.ticks", 5, 100, AlertConfig.scanTicks, AlertConfig.SCAN_TICKS::set);
        slider(1, "gui.taskbleep.player_cd", "gui.taskbleep.unit.sec", 0, 600, AlertConfig.playerCdSec, AlertConfig.PLAYER_CD::set);
        next();

        head("gui.taskbleep.sec.filters");
        toggle(0, "gui.taskbleep.ignore_npcs", AlertConfig.ignoreNpcs, AlertConfig.IGNORE_NPCS::set);
        toggle(1, "gui.taskbleep.ignore_spec", AlertConfig.ignoreSpec, AlertConfig.IGNORE_SPEC::set);
        next();
        toggle(0, "gui.taskbleep.ignore_team", AlertConfig.ignoreTeam, AlertConfig.IGNORE_TEAM::set);
        next();
        hint("gui.taskbleep.hint.players");
    }

    private void buildMobs() {
        head("gui.taskbleep.sec.mobs");
        toggle(0, "gui.taskbleep.mobs", AlertConfig.mobs, AlertConfig.MOBS::set);
        slider(1, "gui.taskbleep.mob_radius", "gui.taskbleep.unit.blocks", 5, 256, AlertConfig.mobRadius, AlertConfig.MOB_RADIUS::set);
        next();
        slider(2, "gui.taskbleep.mob_cd", "gui.taskbleep.unit.sec", 0, 600, AlertConfig.mobCdSec, AlertConfig.MOB_CD::set);
        next();
        hint("gui.taskbleep.hint.mobs");
    }

    private void buildEvents() {
        head("gui.taskbleep.sec.self");
        toggle(0, "gui.taskbleep.low_health", AlertConfig.lowHealth, AlertConfig.LOW_HEALTH::set);
        slider(1, "gui.taskbleep.low_health_thr", "gui.taskbleep.unit.hp", 1, 19, AlertConfig.lowHealthThr, AlertConfig.LOW_HEALTH_THR::set);
        next();
        toggle(0, "gui.taskbleep.damage", AlertConfig.damage, AlertConfig.DAMAGE::set);
        toggle(1, "gui.taskbleep.death", AlertConfig.death, AlertConfig.DEATH::set);
        next();
        toggle(0, "gui.taskbleep.inv_full", AlertConfig.invFull, AlertConfig.INV_FULL::set);
        toggle(1, "gui.taskbleep.low_food", AlertConfig.lowFood, AlertConfig.LOW_FOOD::set);
        next();
        toggle(0, "gui.taskbleep.durability", AlertConfig.durability, AlertConfig.DURABILITY::set);
        slider(1, "gui.taskbleep.durability_left", "gui.taskbleep.unit.uses", 1, 200, AlertConfig.durabilityLeft, AlertConfig.DURABILITY_LEFT::set);
        next();
        toggle(0, "gui.taskbleep.disconnect", AlertConfig.disconnect, AlertConfig.DISCONNECT::set);
        toggle(1, "gui.taskbleep.mention", AlertConfig.mention, AlertConfig.MENTION::set);
        next();

        EditBox kw = new EditBox(this.font, x(2), cy, w(2), 20, Component.translatable("gui.taskbleep.keywords"));
        kw.setMaxLength(256);
        kw.setValue(AlertConfig.keywords);
        kw.setHint(Component.translatable("gui.taskbleep.keywords"));
        kw.setTooltip(Tooltip.create(tip("gui.taskbleep.keywords")));
        kw.setResponder(s -> {
            AlertConfig.KEYWORDS.set(s);
            AlertConfig.bake();
        });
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

    // ------------------------------------------------------------------ render / close

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);

        // panel
        int px0 = cx - 168;
        int px1 = cx + 168;
        int py0 = 44;
        int py1 = this.height - 34;
        g.fill(px0, py0, px1, py1, 0xA0000000);
        g.renderOutline(px0, py0, px1 - px0, py1 - py0, 0x60FFFFFF);

        g.drawCenteredString(this.font, this.title, this.width / 2, 6, 0xFFAA00);

        // section headings with a rule
        for (Head h : heads) {
            Component c = Component.translatable(h.key()).withStyle(ChatFormatting.GOLD);
            g.drawString(this.font, c, cx - 160, h.y() + 1, 0xFFFFFF);
            int tx = cx - 160 + this.font.width(c) + 6;
            g.fill(tx, h.y() + 5, cx + 160, h.y() + 6, 0x40FFFFFF);
        }

        if (hintKey != null) {
            g.drawWordWrap(this.font, Component.translatable(hintKey), cx - 160, hintY, FULL_W, 0xAAAAAA);
        }
        if (tab == Tab.WHITELIST) {
            if (whitelistSize == 0) {
                g.drawWordWrap(this.font, Component.translatable("gui.taskbleep.wl_empty"), cx - 160, 84, FULL_W, 0xAAAAAA);
            } else if (hiddenWhitelist > 0) {
                g.drawCenteredString(this.font, Component.translatable("gui.taskbleep.wl_more", hiddenWhitelist),
                        cx, 54 + 28 + 5 * ROW + 2, 0xAAAAAA);
            }
        }

        g.drawString(this.font, "Taskbleep by STX-MODS", 4, this.height - 12, 0x777777);

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        AlertConfig.save();
        this.minecraft.setScreen(parent);
    }

    // ------------------------------------------------------------------ widgets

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
