package dogear.forge;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.mc.Common;
import dogear.mc.Platform;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

final class Client {
    private Client() {}

    private static Button pauseButton;

    static void init(IEventBus modBus) {
        Common.init(new Platform() {
            @Override public Path configDir() { return FMLPaths.CONFIGDIR.get(); }
            @Override public InputConstants.Key boundKey(KeyMapping key) { return key.getKey(); }
        });
        // кнопка «Настройки» в списке модов
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new dogear.mc.BookScreen(parent, 2)));
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(Common.OPEN);
            e.register(Common.HIDE);
            e.register(Common.MARK);
            e.register(Common.QUICK);
            e.register(Common.CHECK);
        });
        modBus.addListener((RegisterGuiOverlaysEvent e) ->
                e.registerAboveAll("widgets", (gui, graphics, partial, w, h) -> Common.hud(graphics)));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> { if (e.phase == TickEvent.Phase.END) Common.tick(); });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> Common.join());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> Common.leave());
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (!(e.getScreen() instanceof PauseScreen pause) || e.getListenersList().size() < 2) return;
            pauseButton = Common.pauseButton(pause);
            e.addListener(pauseButton);
        });
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) -> {
            if (pauseButton != null && e.getScreen().children().contains(pauseButton)) Common.pauseIcon(e.getGuiGraphics(), pauseButton);
        });
    }
}
