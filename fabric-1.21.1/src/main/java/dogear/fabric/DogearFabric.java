package dogear.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.mc.Common;
import dogear.mc.Platform;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;

public class DogearFabric implements ClientModInitializer {
    @Override public void onInitializeClient() {
        Common.init(new Platform() {
            @Override public Path configDir() { return FabricLoader.getInstance().getConfigDir(); }
            @Override public InputConstants.Key boundKey(KeyMapping key) { return KeyBindingHelper.getBoundKeyOf(key); }
        });
        KeyBindingHelper.registerKeyBinding(Common.OPEN);
        KeyBindingHelper.registerKeyBinding(Common.HIDE);
        KeyBindingHelper.registerKeyBinding(Common.MARK);
        KeyBindingHelper.registerKeyBinding(Common.QUICK);
        KeyBindingHelper.registerKeyBinding(Common.CHECK);
        HudRenderCallback.EVENT.register((graphics, delta) -> Common.hud(graphics));
        ClientTickEvents.END_CLIENT_TICK.register(client -> Common.tick());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(Common::join));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Common::leave));
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof PauseScreen) || Screens.getButtons(screen).size() < 2) return;
            Button button = Common.pauseButton(screen);
            Screens.getButtons(screen).add(button);
            ScreenEvents.afterRender(screen).register((s, graphics, mx, my, d) -> Common.pauseIcon(graphics, button));
        });
    }
}
