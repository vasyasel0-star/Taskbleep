package dogear.forge;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.mc.BookScreen;
import dogear.mc.Common;
import dogear.mc.Platform;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

final class Client {
    private Client() {}

    private static Button pauseButton;

    static void init(FMLJavaModLoadingContext context) {
        Common.init(new Platform() {
            @Override public Path configDir() { return FMLPaths.CONFIGDIR.get(); }
            @Override public InputConstants.Key boundKey(KeyMapping key) { return key.getKey(); }
        });
        // кнопка «Настройки» в списке модов
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new BookScreen(parent, 2)));

        // EventBus 7: у каждого события своя шина (BUS)
        RegisterKeyMappingsEvent.BUS.addListener(e -> {
            e.register(Common.OPEN);
            e.register(Common.HIDE);
            e.register(Common.MARK);
            e.register(Common.QUICK);
            e.register(Common.CHECK);
        });
        AddGuiOverlayLayersEvent.BUS.addListener(e ->
                e.getLayeredDraw().add(Identifier.fromNamespaceAndPath("dogear", "widgets"),
                        (graphics, delta) -> Common.hud(graphics)));

        // события шины Forge
        TickEvent.ClientTickEvent.Post.BUS.addListener(e -> Common.tick());
        ClientPlayerNetworkEvent.LoggingIn.BUS.addListener(e -> Common.join());
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(e -> Common.leave());
        ScreenEvent.Init.Post.BUS.addListener(e -> {
            if (!(e.getScreen() instanceof PauseScreen pause) || e.getListenersList().size() < 2) return;
            pauseButton = Common.pauseButton(pause);
            e.addListener(pauseButton);
        });
        ScreenEvent.Render.Post.BUS.addListener(e -> {
            if (pauseButton != null && e.getScreen().children().contains(pauseButton)) Common.pauseIcon(e.getGuiGraphics(), pauseButton);
        });
    }
}
