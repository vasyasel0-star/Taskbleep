package dev.taskbleep.forge;

import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.mc.AlertCommands;
import dev.taskbleep.mc.AlertConfigScreen;
import dev.taskbleep.mc.AlertHandler;
import dev.taskbleep.mc.McBridge;
import java.nio.file.Path;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.client.ConfigGuiHandler;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

public final class ClientInit {
    public static final KeyMapping OPEN_CONFIG =
            new KeyMapping("key.taskbleep.open_config", GLFW.GLFW_KEY_UNKNOWN, "key.categories.taskbleep");
    public static final KeyMapping TOGGLE =
            new KeyMapping("key.taskbleep.toggle", GLFW.GLFW_KEY_UNKNOWN, "key.categories.taskbleep");

    private ClientInit() {}

    public static void init() {
        AlertHandler.init(new McBridge() {
            @Override public Path configDir() { return FMLPaths.CONFIGDIR.get(); }
            @Override public Path gameDir() { return FMLPaths.GAMEDIR.get(); }
            @Override public KeyMapping openConfigKey() { return OPEN_CONFIG; }
            @Override public KeyMapping toggleKey() { return TOGGLE; }
            @Override public Screen createConfigScreen(Screen parent) { return new AlertConfigScreen(parent); }
            @Override public long windowHandle(Minecraft mc) { return mc.getWindow().getWindow(); }
            @Override public String profileName(PlayerInfo info) { return info.getProfile().getName(); }
            @Override public Inventory inventory(LocalPlayer player) { return player.getInventory(); }
            @Override public float yRot(LocalPlayer player) { return player.getYRot(); }
            @Override public float xRot(LocalPlayer player) { return player.getXRot(); }

            @Override
            public SoundEvent soundOf(SoundChoice choice) {
                switch (choice) {
                    case XP_ORB: return SoundEvents.EXPERIENCE_ORB_PICKUP;
                    case LEVEL_UP: return SoundEvents.PLAYER_LEVELUP;
                    case ANVIL: return SoundEvents.ANVIL_LAND;
                    case TOAST: return SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
                    case BEACON: return SoundEvents.BEACON_POWER_SELECT;
                    case CHIME: return SoundEvents.AMETHYST_BLOCK_CHIME;
                    case VILLAGER: return SoundEvents.VILLAGER_NO;
                    default: return SoundEvents.BELL_BLOCK;
                }
            }

            @Override
            public void playUiSound(SoundEvent event, float volume) {
                Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                        event.getLocation(), SoundSource.MASTER, volume, 1.0F, false, 0,
                        SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true));
            }

            @Override public MutableComponent literal(String text) { return new TextComponent(text); }
            @Override public MutableComponent translatable(String key, Object... args) { return new TranslatableComponent(key, args); }
            @Override public MutableComponent formatGold(MutableComponent c) { return c.withStyle(ChatFormatting.GOLD); }
            @Override public MutableComponent formatYellow(MutableComponent c) { return c.withStyle(ChatFormatting.YELLOW); }
            @Override public MutableComponent formatGray(MutableComponent c) { return c.withStyle(ChatFormatting.GRAY); }
            @Override public void addChatMessage(Minecraft mc, Component c) { mc.gui.getChat().addMessage(c); }
            @Override public void actionBar(Minecraft mc, Component c) { if (mc.player != null) mc.player.displayClientMessage(c, true); }
        });

        ModLoadingContext.get().registerExtensionPoint(ConfigGuiHandler.ConfigGuiFactory.class,
                () -> new ConfigGuiHandler.ConfigGuiFactory((mc, parent) -> new AlertConfigScreen(parent)));

        FMLJavaModLoadingContext.get().getModEventBus().addListener((FMLClientSetupEvent e) -> {
            ClientRegistry.registerKeyBinding(OPEN_CONFIG);
            ClientRegistry.registerKeyBinding(TOGGLE);
        });

        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) AlertHandler.INSTANCE.onClientTick();
        });
        MinecraftForge.EVENT_BUS.addListener((ClientChatReceivedEvent e) ->
                AlertHandler.INSTANCE.onChatMessage(e.getMessage(), e.getSenderUUID()));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedInEvent e) ->
                AlertHandler.INSTANCE.onLogin());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent e) ->
                AlertHandler.INSTANCE.onLogout());
        MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) ->
                AlertCommands.register(e.getDispatcher(), Commands::literal, Commands::argument));
    }
}
