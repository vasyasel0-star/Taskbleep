package dev.taskbleep.neoforge;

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
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientInit {
    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("taskbleep", "taskbleep"));
    public static final KeyMapping OPEN_CONFIG =
            new KeyMapping("key.taskbleep.open_config", -1, CATEGORY);
    public static final KeyMapping TOGGLE =
            new KeyMapping("key.taskbleep.toggle", -1, CATEGORY);

    private ClientInit() {}

    public static void init(IEventBus modBus, ModContainer container) {
        AlertHandler.init(new McBridge() {
            @Override public Path configDir() { return FMLPaths.CONFIGDIR.get(); }
            @Override public Path gameDir() { return FMLPaths.GAMEDIR.get(); }
            @Override public KeyMapping openConfigKey() { return OPEN_CONFIG; }
            @Override public KeyMapping toggleKey() { return TOGGLE; }
            @Override public Screen createConfigScreen(Screen parent) { return new AlertConfigScreen(parent); }
            @Override public long windowHandle(Minecraft mc) { return mc.getWindow().handle(); }
            @Override public String profileName(PlayerInfo info) { return info.getProfile().name(); }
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
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, 1.0F, volume));
            }

            @Override public MutableComponent literal(String text) { return Component.literal(text); }
            @Override public MutableComponent translatable(String key, Object... args) { return Component.translatable(key, args); }
            @Override public MutableComponent formatGold(MutableComponent c) { return c.withStyle(ChatFormatting.GOLD); }
            @Override public MutableComponent formatYellow(MutableComponent c) { return c.withStyle(ChatFormatting.YELLOW); }
            @Override public MutableComponent formatGray(MutableComponent c) { return c.withStyle(ChatFormatting.GRAY); }
            @Override public void addChatMessage(Minecraft mc, Component c) { mc.gui.chatListener().handleSystemMessage(c, false); }
            @Override public void actionBar(Minecraft mc, Component c) { mc.gui.chatListener().handleSystemMessage(c, true); }
            @Override public boolean hasScreen(Minecraft mc) { return !mc.mouseHandler.isMouseGrabbed(); }
            @Override public void openConfig(Minecraft mc) { mc.setScreenAndShow(createConfigScreen(null)); }
            @Override public void flashWindow(Minecraft mc) {
                try {
                    Class.forName("org.lwjgl.glfw.GLFW")
                            .getMethod("glfwRequestWindowAttention", long.class)
                            .invoke(null, windowHandle(mc));
                } catch (Throwable ignored) {}
            }
        });

        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mc, parent) -> new AlertConfigScreen(parent));

        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(OPEN_CONFIG);
            e.register(TOGGLE);
        });

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> AlertHandler.INSTANCE.onClientTick());
        NeoForge.EVENT_BUS.addListener((ClientChatReceivedEvent e) ->
                AlertHandler.INSTANCE.onChatMessage(e.getMessage(), e.getSender()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) ->
                AlertHandler.INSTANCE.onLogin());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) ->
                AlertHandler.INSTANCE.onLogout());
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) ->
                AlertCommands.register(e.getDispatcher(), Commands::literal, Commands::argument));
    }
}
