package dev.taskbleep.mc;

import net.minecraft.client.Minecraft;

/** Helpers for MC 26.2+ (no direct GLFW / Minecraft.screen access). */
final class McCompat {
    private McCompat() {}

    static void flashWindow(long handle) {
        try {
            Class.forName("org.lwjgl.glfw.GLFW")
                    .getMethod("glfwRequestWindowAttention", long.class)
                    .invoke(null, handle);
        } catch (Throwable ignored) {}
    }

    static boolean hasScreen(Minecraft mc) {
        return !mc.mouseHandler.isMouseGrabbed();
    }

    static void openScreen(Minecraft mc, McBridge bridge) {
        mc.setScreenAndShow(bridge.createConfigScreen(null));
    }

    static void openFolder(java.io.File dir) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            String path = dir.getAbsolutePath();
            if (os.contains("win")) {
                new ProcessBuilder("explorer", path).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", path).start();
            } else {
                new ProcessBuilder("xdg-open", path).start();
            }
        } catch (Throwable ignored) {}
    }
}
