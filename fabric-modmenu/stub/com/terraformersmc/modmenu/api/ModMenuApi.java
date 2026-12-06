package com.terraformersmc.modmenu.api;

/** Compile-time stub of Mod Menu's ModMenuApi. Not packaged into the mod jar. */
public interface ModMenuApi {
    default ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> null;
    }
}
