package dev.taskbleep.core;

public enum SoundChoice {
    XP_ORB("sound.taskbleep.xp_orb"),
    LEVEL_UP("sound.taskbleep.level_up"),
    BELL("sound.taskbleep.bell"),
    ANVIL("sound.taskbleep.anvil"),
    TOAST("sound.taskbleep.toast"),
    BEACON("sound.taskbleep.beacon"),
    CHIME("sound.taskbleep.chime"),
    VILLAGER("sound.taskbleep.villager"),
    CUSTOM("sound.taskbleep.custom");

    public final String display;

    SoundChoice(String display) {
        this.display = display;
    }
}
