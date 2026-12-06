package dev.taskbleep;

import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

/** Everything client-only is wired from here, so the main class stays server-safe. */
public final class ClientInit {
    public static final KeyMapping OPEN_CONFIG =
            new KeyMapping("key.taskbleep.open_config", GLFW.GLFW_KEY_UNKNOWN, "key.categories.taskbleep");
    public static final KeyMapping TOGGLE =
            new KeyMapping("key.taskbleep.toggle", GLFW.GLFW_KEY_UNKNOWN, "key.categories.taskbleep");

    private ClientInit() {}

    public static void init() {
        ModLoadingContext ctx = ModLoadingContext.get();
        ctx.registerConfig(ModConfig.Type.CLIENT, AlertConfig.SPEC);

        // Forge's built-in "Config" button in Mods list (Forge has no Mod Menu).
        ctx.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new AlertConfigScreen(parent)));

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(ClientInit::onRegisterKeys);
        modBus.addListener(ClientInit::onConfigEvent);
        modBus.addListener(CustomSounds::onAddPackFinders);
        CustomSounds.ensureFolder();

        MinecraftForge.EVENT_BUS.register(AlertHandler.INSTANCE);
        MinecraftForge.EVENT_BUS.addListener(ClientInit::onRegisterCommands);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent e) {
        e.register(OPEN_CONFIG);
        e.register(TOGGLE);
    }

    private static void onConfigEvent(ModConfigEvent e) {
        if (e.getConfig().getSpec() == AlertConfig.SPEC) {
            AlertConfig.bake();
        }
    }

    private static void onRegisterCommands(RegisterClientCommandsEvent e) {
        AlertCommands.register(e.getDispatcher());
    }
}
