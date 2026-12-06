package dev.taskbleep.fabric.mixin;

import dev.taskbleep.mc.AlertHandler;
import java.util.UUID;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {
    @Inject(method = "handleChat", at = @At("HEAD"))
    private void taskbleep$onChat(ChatType type, Component message, UUID senderUuid, CallbackInfo ci) {
        AlertHandler.INSTANCE.onChatMessage(message, senderUuid);
    }
}
