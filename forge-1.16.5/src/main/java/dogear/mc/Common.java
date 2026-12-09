package dogear.mc;

import com.mojang.blaze3d.matrix.MatrixStack;
import dogear.core.Dogear;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.storage.FolderName;
import org.lwjgl.glfw.GLFW;

public final class Common {
    private Common() {}

    public static final KeyBinding OPEN = key("open", GLFW.GLFW_KEY_N);
    public static final KeyBinding HIDE = key("hide", GLFW.GLFW_KEY_H);
    public static final KeyBinding MARK = key("mark", GLFW.GLFW_KEY_B);
    public static final KeyBinding QUICK = key("quick", GLFW.GLFW_KEY_J);
    public static final KeyBinding CHECK = key("check", GLFW.GLFW_KEY_V);

    static Platform platform;
    private static Dogear dogear;

    public static void init(Platform p) { platform = p; }

    private static KeyBinding key(String name, int code) {
        return new KeyBinding("key.dogear." + name, InputMappings.Type.KEYSYM, code, "key.categories.dogear");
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
        while (OPEN.consumeClick()) if (mc.screen == null) mc.setScreen(new BookScreen(null));
        while (QUICK.consumeClick()) if (mc.screen == null && mc.player != null) mc.setScreen(new BookScreen(null, true));
        while (CHECK.consumeClick()) if (mc.screen == null) dogear().checkNext(Screen.hasShiftDown());
        while (HIDE.consumeClick()) dogear().widgetsHidden = !dogear().widgetsHidden;
        while (MARK.consumeClick()) {
            if (dogear().markPosition() && mc.player != null) {
                mc.player.displayClientMessage(new TranslationTextComponent("dogear.marked"), true);
            }
        }
    }

    public static void hud(MatrixStack pose) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.screen instanceof BookScreen) return;
        dogear().renderHud(new McGfx(pose), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    public static Button pauseButton(Screen pause) {
        return new Button(pause.width - 28, 8, 20, 20, StringTextComponent.EMPTY,
                b -> Minecraft.getInstance().setScreen(new BookScreen(pause)),
                (b, pose, mx, my) -> pause.renderTooltip(pose, new StringTextComponent("Dogear"), mx, my));
    }

    public static void pauseIcon(MatrixStack pose, Button button) {
        dogear().renderIcon(new McGfx(pose), button.x + 4, button.y + 3);
    }

    private static Path worldFile() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            return mc.getSingleplayerServer().getWorldPath(FolderName.ROOT).resolve("dogear").resolve("notes.json");
        }
        ServerData server = mc.getCurrentServer();
        String id = server == null ? "unknown" : server.ip.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9а-яё._-]", "_");
        return platform.configDir().resolve("dogear").resolve("servers").resolve(id + ".json");
    }
}
