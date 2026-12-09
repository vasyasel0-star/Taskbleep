package dogear.forge;

import dogear.mc.BookScreen;
import dogear.mc.Common;
import dogear.mc.Platform;
import java.nio.file.Path;
import net.minecraft.client.gui.screen.IngameMenuScreen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;

final class Client {
    private Client() {}

    private static Button pauseButton;

    static void init(IEventBus modBus) {
        Common.init(new Platform() {
            @Override public Path configDir() { return FMLPaths.CONFIGDIR.get(); }
            @Override public InputMappings.Input boundKey(KeyBinding key) { return key.getKey(); }
        });
        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.CONFIGGUIFACTORY,
                () -> (mc, parent) -> new BookScreen(parent, 2));
        modBus.addListener((FMLClientSetupEvent e) -> {
            ClientRegistry.registerKeyBinding(Common.OPEN);
            ClientRegistry.registerKeyBinding(Common.HIDE);
            ClientRegistry.registerKeyBinding(Common.MARK);
            ClientRegistry.registerKeyBinding(Common.QUICK);
            ClientRegistry.registerKeyBinding(Common.CHECK);
        });
        MinecraftForge.EVENT_BUS.addListener((RenderGameOverlayEvent.Post e) -> {
            if (e.getType() == RenderGameOverlayEvent.ElementType.ALL) Common.hud(e.getMatrixStack());
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) Common.tick();
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedInEvent e) -> Common.join());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent e) -> Common.leave());
        MinecraftForge.EVENT_BUS.addListener((GuiScreenEvent.InitGuiEvent.Post e) -> {
            if (!(e.getGui() instanceof IngameMenuScreen) || e.getWidgetList().size() < 2) return;
            pauseButton = Common.pauseButton(e.getGui());
            e.addWidget(pauseButton);
        });
        MinecraftForge.EVENT_BUS.addListener((GuiScreenEvent.DrawScreenEvent.Post e) -> {
            if (pauseButton != null && e.getGui().children().contains(pauseButton)) {
                Common.pauseIcon(e.getMatrixStack(), pauseButton);
            }
        });
    }
}
