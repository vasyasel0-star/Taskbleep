package dev.taskbleep;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Client config. The ForgeConfigSpec values are the storage; the plain static
 * fields below are a cache that is refreshed by bake() so the tick handler never
 * touches the config system.
 */
public final class AlertConfig {
    public static final ForgeConfigSpec SPEC;

    // general
    public static final ForgeConfigSpec.BooleanValue ENABLED, FLASH, SOUND, ALERT_FOCUSED, SUMMARY, AFK_MODE;
    public static final ForgeConfigSpec.EnumValue<SoundChoice> SOUND_TYPE;
    public static final ForgeConfigSpec.IntValue VOLUME, COOLDOWN, AFK_SECONDS;
    // players
    public static final ForgeConfigSpec.BooleanValue NEARBY, IGNORE_NPCS, IGNORE_SPEC, IGNORE_TEAM;
    public static final ForgeConfigSpec.IntValue RADIUS, SCAN_TICKS, PLAYER_CD;
    // events
    public static final ForgeConfigSpec.BooleanValue MENTION, LOW_HEALTH, DAMAGE, INV_FULL, LOW_FOOD, DISCONNECT, DEATH, DURABILITY;
    public static final ForgeConfigSpec.IntValue LOW_HEALTH_THR, DURABILITY_LEFT;
    public static final ForgeConfigSpec.ConfigValue<String> KEYWORDS;
    // custom sound (file name without extension, from the taskbleep folder)
    public static final ForgeConfigSpec.ConfigValue<String> CUSTOM_SOUND;
    // hostile mobs
    public static final ForgeConfigSpec.BooleanValue MOBS;
    public static final ForgeConfigSpec.IntValue MOB_RADIUS, MOB_CD;
    // whitelist
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> WHITELIST;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("general");
        ENABLED = b.comment("Master switch.").define("enabled", true);
        FLASH = b.comment("Flash the taskbar icon (dock bounce on macOS) when the window is not focused.").define("flash", true);
        SOUND = b.comment("Play a sound on alert.").define("sound", true);
        SOUND_TYPE = b.comment("Which sound to play.").defineEnum("soundType", SoundChoice.BELL);
        VOLUME = b.comment("Alert volume in percent (still scaled by the master volume).").defineInRange("volume", 70, 0, 100);
        COOLDOWN = b.comment("Minimum seconds between two alerts (flash/sound).").defineInRange("cooldownSeconds", 3, 0, 120);
        ALERT_FOCUSED = b.comment("Also alert (sound + action bar) while the game window is focused.").define("alertWhenFocused", false);
        AFK_MODE = b.comment("Treat the player as away (alert even though the game is focused) after being idle for afkSeconds.").define("afkMode", true);
        AFK_SECONDS = b.comment("Idle seconds (no keys, no mouse look, no open screen) before AFK mode kicks in.").defineInRange("afkSeconds", 60, 5, 1800);
        SUMMARY = b.comment("Print a chat summary of missed alerts when you return to the game.").define("summaryOnReturn", true);
        CUSTOM_SOUND = b.comment("File name (without .ogg) from the <game dir>/taskbleep folder. Used when soundType = CUSTOM.")
                .define("customSound", "");
        b.pop();

        b.push("players");
        NEARBY = b.comment("Alert when a new player comes within the radius.").define("nearbyPlayers", true);
        RADIUS = b.comment("Detection radius in blocks.").defineInRange("radius", 50, 5, 256);
        SCAN_TICKS = b.comment("How often to scan (ticks). Higher = lighter on CPU.").defineInRange("scanIntervalTicks", 20, 5, 100);
        PLAYER_CD = b.comment("Seconds before the same player can trigger an alert again.").defineInRange("perPlayerCooldownSeconds", 60, 0, 600);
        IGNORE_NPCS = b.comment("Ignore fake players that are not in the tab list (NPC plugins).").define("ignoreNpcs", true);
        IGNORE_SPEC = b.comment("Ignore spectators.").define("ignoreSpectators", true);
        IGNORE_TEAM = b.comment("Ignore players on your scoreboard team.").define("ignoreTeammates", true);
        b.pop();

        b.push("mobs");
        MOBS = b.comment("Alert when a hostile mob (zombie, skeleton, creeper, any Enemy) comes within the radius.").define("hostileMobs", true);
        MOB_RADIUS = b.comment("Hostile mob detection radius in blocks.").defineInRange("radius", 32, 5, 256);
        MOB_CD = b.comment("Seconds before the same mob TYPE can trigger an alert again (avoids spam from a pack).").defineInRange("perTypeCooldownSeconds", 30, 0, 600);
        b.pop();

        b.push("events");
        MENTION = b.comment("Alert when your name (or a keyword) appears in chat.").define("mention", true);
        KEYWORDS = b.comment("Extra keywords, comma separated.").define("keywords", "");
        LOW_HEALTH = b.comment("Alert when health drops to the threshold.").define("lowHealth", true);
        LOW_HEALTH_THR = b.comment("Health threshold in half-hearts (6 = 3 hearts).").defineInRange("lowHealthThreshold", 6, 1, 19);
        DAMAGE = b.comment("Alert when you take damage.").define("damage", true);
        INV_FULL = b.comment("Alert when the inventory becomes full.").define("inventoryFull", true);
        LOW_FOOD = b.comment("Alert when food is low.").define("lowFood", false);
        DISCONNECT = b.comment("Alert when you get disconnected.").define("disconnect", true);
        DEATH = b.comment("Alert when you die.").define("death", true);
        DURABILITY = b.comment("Alert when held item or armor is about to break.").define("durability", false);
        DURABILITY_LEFT = b.comment("Remaining uses that count as low durability.").defineInRange("durabilityLeft", 10, 1, 200);
        b.pop();

        b.push("whitelist");
        WHITELIST = b.comment("Players that never trigger the nearby-player alert.")
                .defineList("players", new ArrayList<String>(), o -> o instanceof String);
        b.pop();

        SPEC = b.build();
    }

    // ---- cached values (defaults match the spec) ----
    public static volatile boolean enabled = true, flash = true, sound = true, alertFocused = false, summary = true;
    public static volatile SoundChoice soundChoice = SoundChoice.BELL;
    public static volatile int soundVolume = 70, cooldownSec = 3;
    public static volatile boolean nearby = true, ignoreNpcs = true, ignoreSpec = true, ignoreTeam = true;
    public static volatile int radius = 50, scanTicks = 20, playerCdSec = 60;
    public static volatile boolean mention = true, lowHealth = true, damage = true, invFull = true,
            lowFood = false, disconnect = true, death = true, durability = false;
    public static volatile int lowHealthThr = 6, durabilityLeft = 10;
    public static volatile String keywords = "";
    public static volatile boolean afkMode = true;
    public static volatile int afkSeconds = 60;
    public static volatile String customSound = "";
    public static volatile boolean mobs = true;
    public static volatile int mobRadius = 32, mobCdSec = 30;
    public static volatile Set<String> whitelist = new HashSet<>();

    private AlertConfig() {}

    public static void bake() {
        enabled = ENABLED.get();
        flash = FLASH.get();
        sound = SOUND.get();
        alertFocused = ALERT_FOCUSED.get();
        summary = SUMMARY.get();
        soundChoice = SOUND_TYPE.get();
        soundVolume = VOLUME.get();
        cooldownSec = COOLDOWN.get();
        customSound = CUSTOM_SOUND.get();
        afkMode = AFK_MODE.get();
        afkSeconds = AFK_SECONDS.get();

        mobs = MOBS.get();
        mobRadius = MOB_RADIUS.get();
        mobCdSec = MOB_CD.get();

        nearby = NEARBY.get();
        radius = RADIUS.get();
        scanTicks = SCAN_TICKS.get();
        playerCdSec = PLAYER_CD.get();
        ignoreNpcs = IGNORE_NPCS.get();
        ignoreSpec = IGNORE_SPEC.get();
        ignoreTeam = IGNORE_TEAM.get();

        mention = MENTION.get();
        keywords = KEYWORDS.get();
        lowHealth = LOW_HEALTH.get();
        lowHealthThr = LOW_HEALTH_THR.get();
        damage = DAMAGE.get();
        invFull = INV_FULL.get();
        lowFood = LOW_FOOD.get();
        disconnect = DISCONNECT.get();
        death = DEATH.get();
        durability = DURABILITY.get();
        durabilityLeft = DURABILITY_LEFT.get();

        Set<String> set = new HashSet<>();
        for (String n : WHITELIST.get()) {
            set.add(n.toLowerCase(Locale.ROOT));
        }
        whitelist = set;
    }

    public static void save() {
        try {
            SPEC.save();
        } catch (Exception ignored) {
            // config not loaded yet - nothing to save
        }
    }

    public static boolean toggleEnabled() {
        boolean v = !enabled;
        ENABLED.set(v);
        bake();
        save();
        return v;
    }

    // ---- whitelist helpers ----
    public static List<String> whitelistNames() {
        List<String> l = new ArrayList<>(WHITELIST.get());
        l.sort(String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    public static boolean whitelistAdd(String name) {
        name = name == null ? "" : name.trim();
        if (name.isEmpty()) return false;
        List<String> l = new ArrayList<>(WHITELIST.get());
        for (String s : l) {
            if (s.equalsIgnoreCase(name)) return false;
        }
        l.add(name);
        WHITELIST.set(l);
        bake();
        save();
        return true;
    }

    public static boolean whitelistRemove(String name) {
        List<String> l = new ArrayList<>(WHITELIST.get());
        boolean removed = l.removeIf(s -> s.equalsIgnoreCase(name));
        if (removed) {
            WHITELIST.set(l);
            bake();
            save();
        }
        return removed;
    }

    public static void whitelistClear() {
        WHITELIST.set(new ArrayList<String>());
        bake();
        save();
    }
}
