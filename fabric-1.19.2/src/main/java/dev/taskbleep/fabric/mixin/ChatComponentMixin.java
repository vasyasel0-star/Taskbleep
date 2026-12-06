package dev.taskbleep.fabric.mixin;

import dev.taskbleep.mc.AlertHandler;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public class ChatComponentMixin {
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"))
    private void taskbleep$onAddMessage(Component message, CallbackInfo ci) {
        AlertHandler.INSTANCE.onChatMessage(message, null);
    }
}
