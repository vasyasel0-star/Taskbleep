package dev.taskbleep.forge;

import dev.taskbleep.core.AlertConfig;
import dev.taskbleep.core.SoundFolder;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

public final class ClientInit {
    public static final KeyBinding OPEN_CONFIG =
            new KeyBinding("key.taskbleep.open_config", GLFW.GLFW_KEY_UNKNOWN, "key.categories.taskbleep");
    public static final KeyBinding TOGGLE =
            new KeyBinding("key.taskbleep.toggle", GLFW.GLFW_KEY_UNKNOWN, "key.categories.taskbleep");

    private ClientInit() {}

    public static void init() {
        AlertConfig.init(FMLPaths.CONFIGDIR.get());
        SoundFolder.init(FMLPaths.GAMEDIR.get());

        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.CONFIGGUIFACTORY,
                () -> (mc, parent) -> new AlertConfigScreen116(parent));

        FMLJavaModLoadingContext.get().getModEventBus().addListener((FMLClientSetupEvent e) -> {
            ClientRegistry.registerKeyBinding(OPEN_CONFIG);
            ClientRegistry.registerKeyBinding(TOGGLE);
        });

        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) AlertHandler116.INSTANCE.onClientTick();
        });
        MinecraftForge.EVENT_BUS.addListener((ClientChatReceivedEvent e) ->
                AlertHandler116.INSTANCE.onChatMessage(e.getMessage(), e.getSenderUUID()));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedInEvent e) ->
                AlertHandler116.INSTANCE.onLogin());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent e) ->
                AlertHandler116.INSTANCE.onLogout());
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onClientChat);
    }

    private static void onClientChat(ClientChatEvent e) {
        String msg = e.getMessage().trim();
        if (!msg.equals("/taskbleep") && !msg.startsWith("/taskbleep ")) return;
        e.setCanceled(true);
        Minecraft.getInstance().gui.getChat().addRecentChat(e.getMessage());

        String[] parts = msg.split("\\s+");
        AlertHandler116 h = AlertHandler116.INSTANCE;
        if (parts.length < 2 || "config".equalsIgnoreCase(parts[1])) {
            h.requestOpenConfig();
            return;
        }
        String sub = parts[1].toLowerCase();
        if ("test".equals(sub)) {
            h.scheduleTest(5000);
            h.chat(new TranslationTextComponent("msg.taskbleep.test_scheduled"));
        } else if ("toggle".equals(sub)) {
            boolean v = AlertConfig.toggleEnabled();
            h.chat(new TranslationTextComponent(v ? "msg.taskbleep.enabled" : "msg.taskbleep.disabled"));
        } else if ("whitelist".equals(sub) && parts.length >= 3) {
            String act = parts[2].toLowerCase();
            if ("add".equals(act) && parts.length >= 4) {
                h.chat(new TranslationTextComponent(AlertConfig.whitelistAdd(parts[3])
                        ? "msg.taskbleep.wl_added" : "msg.taskbleep.wl_exists", parts[3]));
            } else if ("remove".equals(act) && parts.length >= 4) {
                h.chat(new TranslationTextComponent(AlertConfig.whitelistRemove(parts[3])
                        ? "msg.taskbleep.wl_removed" : "msg.taskbleep.wl_notfound", parts[3]));
            } else if ("list".equals(act)) {
                List<String> names = AlertConfig.whitelistNames();
                h.chat(names.isEmpty()
                        ? new TranslationTextComponent("msg.taskbleep.wl_empty")
                        : new TranslationTextComponent("msg.taskbleep.wl_list", String.join(", ", names)));
            } else if ("nearby".equals(act)) {
                h.chat(new TranslationTextComponent("msg.taskbleep.wl_nearby", h.whitelistNearby()));
            } else if ("clear".equals(act)) {
                AlertConfig.whitelistClear();
                h.chat(new TranslationTextComponent("msg.taskbleep.wl_cleared"));
            }
        }
    }
}
