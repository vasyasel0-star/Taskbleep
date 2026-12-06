package dev.taskbleep;

import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public enum SoundChoice {
    XP_ORB("XP Orb", () -> SoundEvents.EXPERIENCE_ORB_PICKUP),
    LEVEL_UP("Level Up", () -> SoundEvents.PLAYER_LEVELUP),
    BELL("Bell", () -> SoundEvents.BELL_BLOCK),
    ANVIL("Anvil", () -> SoundEvents.ANVIL_LAND),
    TOAST("Toast", () -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE),
    BEACON("Beacon", () -> SoundEvents.BEACON_POWER_SELECT),
    CHIME("Amethyst", () -> SoundEvents.AMETHYST_BLOCK_CHIME),
    VILLAGER("Villager", () -> SoundEvents.VILLAGER_NO);

    public final String display;
    private final Supplier<SoundEvent> event;

    SoundChoice(String display, Supplier<SoundEvent> event) {
        this.display = display;
        this.event = event;
    }

    public SoundEvent event() {
        return event.get();
    }
}
