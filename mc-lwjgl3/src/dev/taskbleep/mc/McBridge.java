package dev.taskbleep.mc;

import dev.taskbleep.core.SoundChoice;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Inventory;

public interface McBridge {
    Path configDir();

    Path gameDir();

    KeyMapping openConfigKey();

    KeyMapping toggleKey();

    Screen createConfigScreen(Screen parent);

    long windowHandle(Minecraft mc);

    String profileName(PlayerInfo info);

    Inventory inventory(LocalPlayer player);

    float yRot(LocalPlayer player);

    float xRot(LocalPlayer player);

    SoundEvent soundOf(SoundChoice choice);

    void playUiSound(SoundEvent event, float volume);

    MutableComponent literal(String text);

    MutableComponent translatable(String key, Object... args);

    MutableComponent formatGold(MutableComponent c);

    MutableComponent formatYellow(MutableComponent c);

    MutableComponent formatGray(MutableComponent c);

    void addChatMessage(Minecraft mc, Component c);

    void actionBar(Minecraft mc, Component c);

    default void flashWindow(Minecraft mc) {
        org.lwjgl.glfw.GLFW.glfwRequestWindowAttention(windowHandle(mc));
    }

    default boolean hasScreen(Minecraft mc) {
        return mc.screen != null;
    }

    default void openConfig(Minecraft mc) {
        mc.setScreen(createConfigScreen(mc.screen));
    }
}
