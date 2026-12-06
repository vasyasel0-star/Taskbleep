package dev.taskbleep.forge112;

import dev.taskbleep.core.AlertConfig;
import dev.taskbleep.core.SoundFolder;
import dev.taskbleep.core.TaskbleepCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = TaskbleepCore.MOD_ID, name = TaskbleepCore.MOD_NAME, version = TaskbleepCore.VERSION, clientSideOnly = true,
     guiFactory = "dev.taskbleep.forge112.TaskbleepGuiFactory")
public class TaskbleepMod {
    public static final KeyBinding OPEN_CONFIG =
            new KeyBinding("key.taskbleep.open_config", Keyboard.KEY_NONE, "key.categories.taskbleep");
    public static final KeyBinding TOGGLE =
            new KeyBinding("key.taskbleep.toggle", Keyboard.KEY_NONE, "key.categories.taskbleep");

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        AlertConfig.init(event.getModConfigurationDirectory().toPath());
        SoundFolder.init(event.getModConfigurationDirectory().toPath().getParent());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(OPEN_CONFIG);
        ClientRegistry.registerKeyBinding(TOGGLE);
        MinecraftForge.EVENT_BUS.register(AlertHandler112.INSTANCE);
        ClientCommandHandler.instance.registerCommand(new TaskbleepCommand());
    }
}
