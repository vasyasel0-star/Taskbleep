package dev.taskbleep.mc;

import net.minecraft.client.Minecraft;

/** Version-specific helpers (direct field access, compiles on MC 1.18.2 - 26.1). */
final class McCompat {
    private McCompat() {}

    static void flashWindow(long handle) {
        org.lwjgl.glfw.GLFW.glfwRequestWindowAttention(handle);
    }

    static boolean hasScreen(Minecraft mc) {
        return mc.screen != null;
    }

    static void openScreen(Minecraft mc, McBridge bridge) {
        mc.setScreen(bridge.createConfigScreen(mc.screen));
    }
}
