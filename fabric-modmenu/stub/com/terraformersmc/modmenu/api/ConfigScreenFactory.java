package com.terraformersmc.modmenu.api;

import net.minecraft.client.gui.screens.Screen;

/**
 * Compile-time stub of Mod Menu's ConfigScreenFactory (same signature as the real one).
 * It lives in a separate source set and is NOT packaged into the mod jar;
 * at runtime the real Mod Menu class is used.
 */
@FunctionalInterface
public interface ConfigScreenFactory<S extends Screen> {
    S create(Screen parent);
}
