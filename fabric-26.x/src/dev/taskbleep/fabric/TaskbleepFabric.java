package dev.taskbleep.fabric;

import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.mc.AlertCommands;
import dev.taskbleep.mc.AlertConfigScreen;
import dev.taskbleep.mc.AlertHandler;
import dev.taskbleep.mc.McBridge;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

public class TaskbleepFabric implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("taskbleep", "taskbleep"));
    public static final KeyMapping OPEN_CONFIG =
            new KeyMapping("key.taskbleep.open_config", -1, CATEGORY);
    public static final KeyMapping TOGGLE =
            new KeyMapping("key.taskbleep.toggle", -1, CATEGORY);

    @Override
    public void onInitializeClient() {
        AlertHandler.init(new McBridge() {
            @Override public Path configDir() { return FabricLoader.getInstance().getConfigDir(); }
            @Override public Path gameDir() { return FabricLoader.getInstance().getGameDir(); }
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

        KeyMappingHelper.registerKeyMapping(OPEN_CONFIG);
        KeyMappingHelper.registerKeyMapping(TOGGLE);

        ClientTickEvents.END_CLIENT_TICK.register(client -> AlertHandler.INSTANCE.onClientTick());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(AlertHandler.INSTANCE::onLogin));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(AlertHandler.INSTANCE::onLogout));

        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, timestamp) ->
                AlertHandler.INSTANCE.onChatMessage(message, sender != null ? sender.id() : null));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) AlertHandler.INSTANCE.onChatMessage(message, null);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                AlertCommands.register(dispatcher, ClientCommands::literal, ClientCommands::argument));
    }
}
