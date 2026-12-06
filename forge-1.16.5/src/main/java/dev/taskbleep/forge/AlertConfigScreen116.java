package dev.taskbleep.forge;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.taskbleep.core.AlertConfig;
import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.core.SoundFolder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.DialogTexts;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AbstractSlider;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.IReorderingProcessor;
import net.minecraft.util.Util;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

public class AlertConfigScreen116 extends Screen {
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
    private TextFieldWidget nameBox;
    private Button fileBtn;

    public AlertConfigScreen116(Screen parent) {
        super(new TranslationTextComponent("gui.taskbleep.title"));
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

    private static ITextComponent tip(String key) {
        return new TranslationTextComponent(key + ".tip");
    }

    private void rebuild() {
        if (this.minecraft != null) this.init(this.minecraft, this.width, this.height);
    }

    private static ITextComponent toggleLabel(String key, boolean v) {
        return new TranslationTextComponent(key)
                .append(new StringTextComponent(": "))
                .append(new TranslationTextComponent(v ? "options.on" : "options.off")
                        .withStyle(v ? TextFormatting.GREEN : TextFormatting.RED));
    }

    private void toggle(int col, String key, Supplier<Boolean> get, Consumer<Boolean> set) {
        addButton(new Button(x(col), cy, w(col), 20, toggleLabel(key, get.get()), btn -> {
            boolean nextVal = !get.get();
            set.accept(nextVal);
            btn.setMessage(toggleLabel(key, nextVal));
        }, (btn, pose, mx, my) -> renderTooltip(pose, tip(key), mx, my)));
    }

    private void slider(int col, String key, String unitKey, int min, int max, int cur, Consumer<Integer> set) {
        addButton(new IntSlider(x(col), cy, w(col), 20,
                new TranslationTextComponent(key), new TranslationTextComponent(unitKey), min, max, cur, set));
    }

    private Button button(int col, String key, Button.IPressable press) {
        Button b = new Button(x(col), cy, w(col), 20, new TranslationTextComponent(key), press,
                (btn, pose, mx, my) -> renderTooltip(pose, tip(key), mx, my));
        addButton(b);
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
            Button b = new Button(x0 + i * (tw + gap), 20, tw, 20, new TranslationTextComponent(t.key), btn -> {
                tab = t;
                lastTab = t;
                rebuild();
            });
            b.active = t != tab;
            addButton(b);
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

        addButton(new Button(cx - 100, this.height - 27, 200, 20, DialogTexts.GUI_DONE, b -> onClose()));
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
        addButton(new Button(x(0), cy, w(0), 20,
                new TranslationTextComponent("gui.taskbleep.sound_type")
                        .append(new StringTextComponent(": "))
                        .append(new TranslationTextComponent(AlertConfig.soundChoice.display)),
                btn -> {
                    SoundChoice[] vals = SoundChoice.values();
                    SoundChoice nextVal = vals[(AlertConfig.soundChoice.ordinal() + 1) % vals.length];
                    AlertConfig.soundChoice = nextVal;
                    btn.setMessage(new TranslationTextComponent("gui.taskbleep.sound_type")
                            .append(new StringTextComponent(": "))
                            .append(new TranslationTextComponent(nextVal.display)));
                    if (fileBtn != null) fileBtn.active = nextVal == SoundChoice.CUSTOM && !SoundFolder.names().isEmpty();
                    AlertHandler116.playSound(nextVal, AlertConfig.soundVolume);
                },
                (btn, pose, mx, my) -> renderTooltip(pose, tip("gui.taskbleep.sound_type"), mx, my)));

        final List<String> files = SoundFolder.names();
        if (files.isEmpty()) {
            Button none = new Button(x(1), cy, w(1), 20, new TranslationTextComponent("gui.taskbleep.no_files"), b -> {});
            none.active = false;
            fileBtn = none;
            addButton(none);
        } else {
            String cur = files.contains(AlertConfig.customSound) ? AlertConfig.customSound : files.get(0);
            AlertConfig.customSound = cur;
            Button fb = new Button(x(1), cy, w(1), 20,
                    new TranslationTextComponent("gui.taskbleep.custom_file").append(new StringTextComponent(": " + cur)),
                    btn -> {
                        int idx = files.indexOf(AlertConfig.customSound);
                        String nextFile = files.get((idx + 1) % files.size());
                        AlertConfig.customSound = nextFile;
                        btn.setMessage(new TranslationTextComponent("gui.taskbleep.custom_file")
                                .append(new StringTextComponent(": " + nextFile)));
                        AlertHandler116.playSound(SoundChoice.CUSTOM, AlertConfig.soundVolume);
                    },
                    (btn, pose, mx, my) -> renderTooltip(pose, tip("gui.taskbleep.custom_file"), mx, my));
            fb.active = AlertConfig.soundChoice == SoundChoice.CUSTOM;
            fileBtn = fb;
            addButton(fb);
        }
        next();

        button(0, "gui.taskbleep.open_folder", b -> {
            SoundFolder.ensureFolder();
            Util.getPlatform().openFile(SoundFolder.dir().toFile());
        });
        button(1, "gui.taskbleep.reload_sounds", b -> {
            SoundFolder.rescan();
            rebuild();
        });
        next();

        button(0, "gui.taskbleep.play_now", b -> AlertHandler116.playSound(AlertConfig.soundChoice, AlertConfig.soundVolume));
        button(1, "gui.taskbleep.test", b -> {
            AlertHandler116.INSTANCE.scheduleTest(5000);
            onClose();
            AlertHandler116.INSTANCE.chat(new TranslationTextComponent("msg.taskbleep.test_scheduled"));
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

        TextFieldWidget kw = new TextFieldWidget(this.font, x(2), cy, w(2), 20, new TranslationTextComponent("gui.taskbleep.keywords"));
        kw.setMaxLength(256);
        kw.setValue(AlertConfig.keywords);
        kw.setResponder(s -> AlertConfig.keywords = s);
        addButton(kw);
    }

    private void buildWhitelist() {
        int x = cx - 160;
        int y = cy + 2;

        nameBox = new TextFieldWidget(this.font, x, y, 196, 20, new TranslationTextComponent("gui.taskbleep.wl_name"));
        nameBox.setMaxLength(32);
        addButton(nameBox);

        addButton(new Button(x + 200, y, 56, 20, new TranslationTextComponent("gui.taskbleep.wl_add"), b -> {
            if (AlertConfig.whitelistAdd(nameBox.getValue())) rebuild();
        }));

        addButton(new Button(x + 260, y, 60, 20, new TranslationTextComponent("gui.taskbleep.wl_nearby"), b -> {
            AlertHandler116.INSTANCE.whitelistNearby();
            rebuild();
        }, (btn, pose, mx, my) -> renderTooltip(pose, tip("gui.taskbleep.wl_nearby"), mx, my)));

        List<String> names = AlertConfig.whitelistNames();
        whitelistSize = names.size();
        int shown = Math.min(names.size(), 15);
        hiddenWhitelist = names.size() - shown;
        for (int i = 0; i < shown; i++) {
            final String name = names.get(i);
            int col = i % 3;
            int row = i / 3;
            addButton(new Button(x + col * 108, y + 28 + row * ROW, 104, 20,
                    new StringTextComponent("[x] " + name), b -> {
                        AlertConfig.whitelistRemove(name);
                        rebuild();
                    }));
        }
    }

    private void drawWrap(MatrixStack pose, ITextComponent c, int x, int y, int width, int color) {
        int yy = y;
        for (IReorderingProcessor line : this.font.split(c, width)) {
            this.font.draw(pose, line, x, yy, color);
            yy += 10;
        }
    }

    @Override
    public void render(MatrixStack pose, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(pose);

        int px0 = cx - 168;
        int px1 = cx + 168;
        int py0 = 44;
        int py1 = this.height - 34;
        AbstractGui.fill(pose, px0, py0, px1, py1, 0xA0000000);
        AbstractGui.fill(pose, px0, py0, px1, py0 + 1, 0x60FFFFFF);
        AbstractGui.fill(pose, px0, py1 - 1, px1, py1, 0x60FFFFFF);
        AbstractGui.fill(pose, px0, py0, px0 + 1, py1, 0x60FFFFFF);
        AbstractGui.fill(pose, px1 - 1, py0, px1, py1, 0x60FFFFFF);

        drawCenteredString(pose, this.font, this.title, this.width / 2, 6, 0xFFAA00);

        for (Head h : heads) {
            ITextComponent c = new TranslationTextComponent(h.key).withStyle(TextFormatting.GOLD);
            this.font.draw(pose, c, cx - 160, h.y + 1, 0xFFFFFF);
            int tx = cx - 160 + this.font.width(c) + 6;
            AbstractGui.fill(pose, tx, h.y + 5, cx + 160, h.y + 6, 0x40FFFFFF);
        }

        if (hintKey != null) {
            drawWrap(pose, new TranslationTextComponent(hintKey), cx - 160, hintY, FULL_W, 0xAAAAAA);
        }
        if (tab == Tab.WHITELIST) {
            if (whitelistSize == 0) {
                drawWrap(pose, new TranslationTextComponent("gui.taskbleep.wl_empty"), cx - 160, 84, FULL_W, 0xAAAAAA);
            } else if (hiddenWhitelist > 0) {
                drawCenteredString(pose, this.font, new TranslationTextComponent("gui.taskbleep.wl_more", hiddenWhitelist),
                        cx, 54 + 28 + 5 * ROW + 2, 0xAAAAAA);
            }
        }

        this.font.draw(pose, "Taskbleep by STX-MODS", 4, this.height - 12, 0x777777);

        super.render(pose, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        AlertConfig.save();
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    private static final class IntSlider extends AbstractSlider {
        private final ITextComponent label;
        private final ITextComponent unit;
        private final int min;
        private final int max;
        private final Consumer<Integer> onChange;

        IntSlider(int x, int y, int w, int h, ITextComponent label, ITextComponent unit,
                  int min, int max, int cur, Consumer<Integer> onChange) {
            super(x, y, w, h, StringTextComponent.EMPTY,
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
            setMessage(new StringTextComponent("").append(label).append(new StringTextComponent(": " + current() + " ")).append(unit));
        }

        @Override
        protected void applyValue() {
            onChange.accept(current());
        }
    }
}
