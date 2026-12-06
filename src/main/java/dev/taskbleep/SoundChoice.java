package dev.taskbleep;

import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public enum SoundChoice {
    XP_ORB("sound.taskbleep.xp_orb", () -> SoundEvents.EXPERIENCE_ORB_PICKUP),
    LEVEL_UP("sound.taskbleep.level_up", () -> SoundEvents.PLAYER_LEVELUP),
    BELL("sound.taskbleep.bell", () -> SoundEvents.BELL_BLOCK),
    ANVIL("sound.taskbleep.anvil", () -> SoundEvents.ANVIL_LAND),
    TOAST("sound.taskbleep.toast", () -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE),
    BEACON("sound.taskbleep.beacon", () -> SoundEvents.BEACON_POWER_SELECT),
    CHIME("sound.taskbleep.chime", () -> SoundEvents.AMETHYST_BLOCK_CHIME),
    VILLAGER("sound.taskbleep.villager", () -> SoundEvents.VILLAGER_NO),
    /** Your own .ogg from the taskbleep folder (see CustomSounds). The event here is only a fallback. */
    CUSTOM("sound.taskbleep.custom", () -> SoundEvents.BELL_BLOCK);

    /** Translation key of the display name. */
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
