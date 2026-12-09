package dogear.neoforge;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.mc.BookScreen;
import dogear.mc.Common;
import dogear.mc.Platform;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

final class Client {
    private Client() {}

    private static Button pauseButton;

    static void init(IEventBus modBus, ModContainer container) {
        Common.init(new Platform() {
            @Override public Path configDir() { return FMLPaths.CONFIGDIR.get(); }
            @Override public InputConstants.Key boundKey(KeyMapping key) { return key.getKey(); }
        });
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mc, parent) -> new BookScreen(parent, 2));
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(Common.OPEN);
            e.register(Common.HIDE);
            e.register(Common.MARK);
            e.register(Common.QUICK);
            e.register(Common.CHECK);
        });
        modBus.addListener((RegisterGuiLayersEvent e) ->
                e.registerAboveAll(ResourceLocation.fromNamespaceAndPath("dogear", "widgets"),
                        (graphics, delta) -> Common.hud(graphics)));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> Common.tick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> Common.join());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> Common.leave());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (!(e.getScreen() instanceof PauseScreen pause) || e.getListenersList().size() < 2) return;
            pauseButton = Common.pauseButton(pause);
            e.addListener(pauseButton);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) -> {
            if (pauseButton != null && e.getScreen().children().contains(pauseButton)) Common.pauseIcon(e.getGuiGraphics(), pauseButton);
        });
    }
}
