package dev.taskbleep;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Settings screen. Forge has no Mod Menu, so this is opened from
 * Mods -> Taskbleep -> Config, from /taskbleep config, or from an (optional) keybind.
 * Every change is applied immediately; the file is written when the screen closes.
 */
public class AlertConfigScreen extends Screen {
    private enum Tab {
        GENERAL("gui.taskbleep.tab.general"),
        PLAYERS("gui.taskbleep.tab.players"),
        MOBS("gui.taskbleep.tab.mobs"),
        EVENTS("gui.taskbleep.tab.events"),
        WHITELIST("gui.taskbleep.tab.whitelist"),
        SOUND("gui.taskbleep.tab.sound");

        final String key;

        Tab(String key) {
            this.key = key;
        }
    }

    private static Tab lastTab = Tab.GENERAL;

    private final Screen parent;
    private Tab tab = lastTab;
    private int cx;
    private int hiddenWhitelist;
    private int whitelistSize;
    private EditBox nameBox;

    public AlertConfigScreen(Screen parent) {
        super(Component.translatable("gui.taskbleep.title"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ layout helpers

    private int sx(int col) {
        return col == 1 ? cx + 5 : cx - 155;
    }

    private int sw(int col) {
        return col == 2 ? 310 : 150;
    }

    private int sy(int row) {
        return 50 + row * 22;
    }

    private void toggle(int col, int row, String key, boolean cur, Consumer<Boolean> set) {
        addRenderableWidget(CycleButton.onOffBuilder(cur).create(sx(col), sy(row), sw(col), 20,
                Component.translatable(key), (btn, v) -> {
                    set.accept(v);
                    AlertConfig.bake();
                }));
    }

    private void slider(int col, int row, String key, String unitKey, int min, int max, int cur, Consumer<Integer> set) {
        addRenderableWidget(new IntSlider(sx(col), sy(row), sw(col), 20,
                Component.translatable(key), Component.translatable(unitKey), min, max, cur, v -> {
                    set.accept(v);
                    AlertConfig.bake();
                }));
    }

    // ------------------------------------------------------------------ build

    @Override
    protected void init() {
        cx = this.width / 2;

        Tab[] tabs = Tab.values();
        int tw = 68;
        int gap = 2;
        int x0 = cx - (tabs.length * (tw + gap) - gap) / 2;
        for (int i = 0; i < tabs.length; i++) {
            final Tab t = tabs[i];
            Button b = Button.builder(Component.translatable(t.key), btn -> {
                tab = t;
                lastTab = t;
                rebuildWidgets();
            }).bounds(x0 + i * (tw + gap), 22, tw, 20).build();
            b.active = t != tab;
            addRenderableWidget(b);
        }

        switch (tab) {
            case GENERAL -> buildGeneral();
            case PLAYERS -> buildPlayers();
            case MOBS -> buildMobs();
            case EVENTS -> buildEvents();
            case WHITELIST -> buildWhitelist();
            case SOUND -> buildSound();
        }

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(cx - 100, this.height - 27, 200, 20).build());
    }

    private void buildGeneral() {
        toggle(0, 0, "gui.taskbleep.enabled", AlertConfig.enabled, AlertConfig.ENABLED::set);
        toggle(1, 0, "gui.taskbleep.flash", AlertConfig.flash, AlertConfig.FLASH::set);
        slider(2, 1, "gui.taskbleep.cooldown", "gui.taskbleep.unit.sec", 0, 120, AlertConfig.cooldownSec, AlertConfig.COOLDOWN::set);
        toggle(2, 2, "gui.taskbleep.alert_focused", AlertConfig.alertFocused, AlertConfig.ALERT_FOCUSED::set);
        toggle(2, 3, "gui.taskbleep.summary", AlertConfig.summary, AlertConfig.SUMMARY::set);
    }

    private void buildSound() {
        CustomSounds.rescan();
        toggle(0, 0, "gui.taskbleep.sound", AlertConfig.sound, AlertConfig.SOUND::set);

        addRenderableWidget(CycleButton.<SoundChoice>builder(s -> Component.translatable(s.display))
                .withValues(SoundChoice.values())
                .withInitialValue(AlertConfig.soundChoice)
                .create(sx(1), sy(0), sw(1), 20, Component.translatable("gui.taskbleep.sound_type"), (btn, v) -> {
                    AlertConfig.SOUND_TYPE.set(v);
                    AlertConfig.bake();
                    AlertHandler.playSound(v, AlertConfig.soundVolume);
                }));

        slider(2, 1, "gui.taskbleep.volume", "gui.taskbleep.unit.pct", 0, 100, AlertConfig.soundVolume, AlertConfig.VOLUME::set);

        List<String> files = CustomSounds.names();
        if (files.isEmpty()) {
            Button none = Button.builder(Component.translatable("gui.taskbleep.no_files"), b -> {}).bounds(sx(0), sy(2), sw(0), 20).build();
            none.active = false;
            addRenderableWidget(none);
        } else {
            String cur = files.contains(AlertConfig.customSound) ? AlertConfig.customSound : files.get(0);
            addRenderableWidget(CycleButton.<String>builder(Component::literal)
                    .withValues(files)
                    .withInitialValue(cur)
                    .create(sx(0), sy(2), sw(0), 20, Component.translatable("gui.taskbleep.custom_file"), (btn, v) -> {
                        AlertConfig.CUSTOM_SOUND.set(v);
                        AlertConfig.bake();
                        AlertHandler.playSound(SoundChoice.CUSTOM, AlertConfig.soundVolume);
                    }));
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.taskbleep.open_folder"), b -> {
            CustomSounds.ensureFolder();
            Util.getPlatform().openFile(CustomSounds.dir().toFile());
        }).bounds(sx(1), sy(2), sw(1), 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.taskbleep.reload_sounds"), b -> {
            CustomSounds.rescan();
            rebuildWidgets();
        }).bounds(sx(2), sy(3), sw(2), 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.taskbleep.test"), b -> {
            AlertHandler.INSTANCE.scheduleTest(5000);
            onClose();
            AlertHandler.INSTANCE.chat(Component.translatable("msg.taskbleep.test_scheduled"));
        }).bounds(sx(2), sy(4), sw(2), 20).build());
    }

    private void buildMobs() {
        toggle(0, 0, "gui.taskbleep.mobs", AlertConfig.mobs, AlertConfig.MOBS::set);
        slider(1, 0, "gui.taskbleep.mob_radius", "gui.taskbleep.unit.blocks", 5, 256, AlertConfig.mobRadius, AlertConfig.MOB_RADIUS::set);
        slider(2, 1, "gui.taskbleep.mob_cd", "gui.taskbleep.unit.sec", 0, 600, AlertConfig.mobCdSec, AlertConfig.MOB_CD::set);
    }

    private void buildPlayers() {
        toggle(0, 0, "gui.taskbleep.nearby", AlertConfig.nearby, AlertConfig.NEARBY::set);
        slider(1, 0, "gui.taskbleep.radius", "gui.taskbleep.unit.blocks", 5, 256, AlertConfig.radius, AlertConfig.RADIUS::set);
        slider(0, 1, "gui.taskbleep.scan", "gui.taskbleep.unit.ticks", 5, 100, AlertConfig.scanTicks, AlertConfig.SCAN_TICKS::set);
        slider(1, 1, "gui.taskbleep.player_cd", "gui.taskbleep.unit.sec", 0, 600, AlertConfig.playerCdSec, AlertConfig.PLAYER_CD::set);
        toggle(0, 2, "gui.taskbleep.ignore_npcs", AlertConfig.ignoreNpcs, AlertConfig.IGNORE_NPCS::set);
        toggle(1, 2, "gui.taskbleep.ignore_spec", AlertConfig.ignoreSpec, AlertConfig.IGNORE_SPEC::set);
        toggle(0, 3, "gui.taskbleep.ignore_team", AlertConfig.ignoreTeam, AlertConfig.IGNORE_TEAM::set);
    }

    private void buildEvents() {
        toggle(0, 0, "gui.taskbleep.mention", AlertConfig.mention, AlertConfig.MENTION::set);
        toggle(1, 0, "gui.taskbleep.low_health", AlertConfig.lowHealth, AlertConfig.LOW_HEALTH::set);
        slider(0, 1, "gui.taskbleep.low_health_thr", "gui.taskbleep.unit.hp", 1, 19, AlertConfig.lowHealthThr, AlertConfig.LOW_HEALTH_THR::set);
        toggle(1, 1, "gui.taskbleep.damage", AlertConfig.damage, AlertConfig.DAMAGE::set);
        toggle(0, 2, "gui.taskbleep.inv_full", AlertConfig.invFull, AlertConfig.INV_FULL::set);
        toggle(1, 2, "gui.taskbleep.low_food", AlertConfig.lowFood, AlertConfig.LOW_FOOD::set);
        toggle(0, 3, "gui.taskbleep.disconnect", AlertConfig.disconnect, AlertConfig.DISCONNECT::set);
        toggle(1, 3, "gui.taskbleep.death", AlertConfig.death, AlertConfig.DEATH::set);
        toggle(0, 4, "gui.taskbleep.durability", AlertConfig.durability, AlertConfig.DURABILITY::set);
        slider(1, 4, "gui.taskbleep.durability_left", "gui.taskbleep.unit.uses", 1, 200, AlertConfig.durabilityLeft, AlertConfig.DURABILITY_LEFT::set);

        EditBox kw = new EditBox(this.font, sx(2), sy(5) + 2, sw(2), 20, Component.translatable("gui.taskbleep.keywords"));
        kw.setMaxLength(256);
        kw.setValue(AlertConfig.keywords);
        kw.setHint(Component.translatable("gui.taskbleep.keywords"));
        kw.setResponder(s -> {
            AlertConfig.KEYWORDS.set(s);
            AlertConfig.bake();
        });
        addRenderableWidget(kw);
    }

    private void buildWhitelist() {
        int x = cx - 155;
        int y = 50;

        nameBox = new EditBox(this.font, x, y, 190, 20, Component.translatable("gui.taskbleep.wl_name"));
        nameBox.setMaxLength(32);
        nameBox.setHint(Component.translatable("gui.taskbleep.wl_name"));
        addRenderableWidget(nameBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.taskbleep.wl_add"), b -> {
            if (AlertConfig.whitelistAdd(nameBox.getValue())) rebuildWidgets();
        }).bounds(x + 194, y, 56, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.taskbleep.wl_nearby"), b -> {
            AlertHandler.INSTANCE.whitelistNearby();
            rebuildWidgets();
        }).bounds(x + 254, y, 56, 20).build());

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
            }).bounds(x + col * 104, 78 + row * 22, 102, 20).build());
        }
    }

    // ------------------------------------------------------------------ render / close

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        g.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);

        if (tab == Tab.PLAYERS) {
            g.drawWordWrap(this.font, Component.translatable("gui.taskbleep.hint.players"),
                    cx - 155, sy(4) + 6, 310, 0xAAAAAA);
        } else if (tab == Tab.MOBS) {
            g.drawWordWrap(this.font, Component.translatable("gui.taskbleep.hint.mobs"),
                    cx - 155, sy(3), 310, 0xAAAAAA);
        } else if (tab == Tab.SOUND) {
            g.drawWordWrap(this.font, Component.translatable("gui.taskbleep.hint.sound"),
                    cx - 155, sy(5) + 4, 310, 0xAAAAAA);
        } else if (tab == Tab.WHITELIST) {
            if (whitelistSize == 0) {
                g.drawCenteredString(this.font, Component.translatable("gui.taskbleep.wl_empty"),
                        cx, 90, 0xAAAAAA);
            } else if (hiddenWhitelist > 0) {
                g.drawCenteredString(this.font, Component.translatable("gui.taskbleep.wl_more", hiddenWhitelist),
                        cx, 78 + 5 * 22 + 2, 0xAAAAAA);
            }
        }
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
