package dogear.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.core.Dogear;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;

/** Общий для всех загрузчиков код. Загрузчик только подписывает эти методы на свои события. */
public final class Common {
    private Common() {}

    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("dogear", "dogear"));

    public static final KeyMapping OPEN = key("open", InputConstants.KEY_N);
    public static final KeyMapping HIDE = key("hide", InputConstants.KEY_H);
    public static final KeyMapping MARK = key("mark", InputConstants.KEY_B);
    public static final KeyMapping QUICK = key("quick", InputConstants.KEY_J);
    public static final KeyMapping CHECK = key("check", InputConstants.KEY_V);

    static Platform platform;
    private static Dogear dogear;

    public static void init(Platform p) { platform = p; }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.dogear." + name, InputConstants.Type.KEYBOARD, code, CATEGORY);
    }

    static Dogear dogear() {
        if (dogear == null) dogear = new Dogear(new McHost(), platform.configDir().resolve("dogear"));
        return dogear;
    }

    private static boolean wasDead;

    public static void join() { wasDead = false; dogear().enterWorld(worldFile()); }

    public static void leave() { wasDead = false; dogear().leaveWorld(); }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        dogear().tick();
        boolean dead = mc.player != null && mc.player.isDeadOrDying();
        if (dead && !wasDead) dogear().onDeath();
        wasDead = dead;
        while (OPEN.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new BookScreen(null));
        while (QUICK.consumeClick()) if (mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new BookScreen(null, true));
        while (CHECK.consumeClick()) if (mc.gui.screen() == null) dogear().checkNext(mc.hasShiftDown());
        while (HIDE.consumeClick()) dogear().widgetsHidden = !dogear().widgetsHidden;
        while (MARK.consumeClick()) {
            if (dogear().markPosition() && mc.player != null) {
                mc.gui.hud.setOverlayMessage(Component.translatable("dogear.marked"), false);
            }
        }
    }

    public static void hud(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen() || mc.gui.screen() instanceof BookScreen) return;
        dogear().renderHud(new McGfx(graphics), graphics.guiWidth(), graphics.guiHeight());
    }

    public static Button pauseButton(Screen pause) {
        return Button.builder(Component.empty(), b -> Minecraft.getInstance().gui.setScreen(new BookScreen(pause)))
                .bounds(pause.width - 28, 8, 20, 20)
                .tooltip(Tooltip.create(Component.literal("Dogear")))
                .build();
    }

    public static void pauseIcon(GuiGraphicsExtractor graphics, Button button) {
        dogear().renderIcon(new McGfx(graphics), button.getX() + 4, button.getY() + 3);
    }

    /** Одиночный мир хранит блокноты в своей папке, серверы - в config по адресу. */
    private static Path worldFile() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            return mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).resolve("dogear").resolve("notes.json");
        }
        ServerData server = mc.getCurrentServer();
        String id = server == null ? "unknown" : server.ip.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9а-яё._-]", "_");
        return platform.configDir().resolve("dogear").resolve("servers").resolve(id + ".json");
    }
}
