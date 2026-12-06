package dev.taskbleep.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Loader-independent JSON config stored in &lt;configDir&gt;/taskbleep.json.
 * Plain volatile static fields act as a fast cache for the tick handler.
 */
public final class AlertConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path configFile;

    // ---- cached values (defaults match original ForgeConfigSpec) ----
    public static volatile boolean enabled = true;
    public static volatile boolean flash = true;
    public static volatile boolean sound = true;
    public static volatile boolean alertFocused = false;
    public static volatile boolean summary = true;
    public static volatile SoundChoice soundChoice = SoundChoice.BELL;
    public static volatile int soundVolume = 70;
    public static volatile int cooldownSec = 3;
    public static volatile String customSound = "";
    public static volatile boolean afkMode = true;
    public static volatile int afkSeconds = 60;

    public static volatile boolean nearby = true;
    public static volatile int radius = 50;
    public static volatile int scanTicks = 20;
    public static volatile int playerCdSec = 60;
    public static volatile boolean ignoreNpcs = true;
    public static volatile boolean ignoreSpec = true;
    public static volatile boolean ignoreTeam = true;

    public static volatile boolean mobs = true;
    public static volatile int mobRadius = 32;
    public static volatile int mobCdSec = 30;

    public static volatile boolean mention = true;
    public static volatile String keywords = "";
    public static volatile boolean lowHealth = true;
    public static volatile int lowHealthThr = 6;
    public static volatile boolean damage = true;
    public static volatile boolean invFull = true;
    public static volatile boolean lowFood = false;
    public static volatile boolean disconnect = true;
    public static volatile boolean death = true;
    public static volatile boolean durability = false;
    public static volatile int durabilityLeft = 10;

    private static final List<String> whitelistRaw = new ArrayList<String>();
    public static volatile Set<String> whitelist = Collections.emptySet();

    private AlertConfig() {}

    private static final class Data {
        boolean enabled = true;
        boolean flash = true;
        boolean sound = true;
        SoundChoice soundType = SoundChoice.BELL;
        int volume = 70;
        int cooldownSeconds = 3;
        boolean alertWhenFocused = false;
        boolean afkMode = true;
        int afkSeconds = 60;
        boolean summaryOnReturn = true;
        String customSound = "";

        boolean nearbyPlayers = true;
        int radius = 50;
        int scanIntervalTicks = 20;
        int perPlayerCooldownSeconds = 60;
        boolean ignoreNpcs = true;
        boolean ignoreSpectators = true;
        boolean ignoreTeammates = true;

        boolean hostileMobs = true;
        int mobRadius = 32;
        int mobPerTypeCooldownSeconds = 30;

        boolean mention = true;
        String keywords = "";
        boolean lowHealth = true;
        int lowHealthThreshold = 6;
        boolean damage = true;
        boolean inventoryFull = true;
        boolean lowFood = false;
        boolean disconnect = true;
        boolean death = true;
        boolean durability = false;
        int durabilityLeft = 10;

        List<String> whitelist = new ArrayList<String>();
    }

    public static void init(Path configDir) {
        configFile = configDir.resolve("taskbleep.json");
        load();
    }

    public static synchronized void load() {
        if (configFile == null) return;
        if (!Files.exists(configFile)) {
            save();
            return;
        }
        try {
            String raw = new String(Files.readAllBytes(configFile), StandardCharsets.UTF_8);
            Data d = GSON.fromJson(raw, Data.class);
            if (d == null) d = new Data();
            applyData(d);
        } catch (Exception ignored) {
            save();
        }
    }

    private static void applyData(Data d) {
        enabled = d.enabled;
        flash = d.flash;
        sound = d.sound;
        soundChoice = d.soundType != null ? d.soundType : SoundChoice.BELL;
        soundVolume = clamp(d.volume, 0, 100);
        cooldownSec = clamp(d.cooldownSeconds, 0, 120);
        alertFocused = d.alertWhenFocused;
        afkMode = d.afkMode;
        afkSeconds = clamp(d.afkSeconds, 5, 1800);
        summary = d.summaryOnReturn;
        customSound = d.customSound != null ? d.customSound : "";

        nearby = d.nearbyPlayers;
        radius = clamp(d.radius, 5, 256);
        scanTicks = clamp(d.scanIntervalTicks, 5, 100);
        playerCdSec = clamp(d.perPlayerCooldownSeconds, 0, 600);
        ignoreNpcs = d.ignoreNpcs;
        ignoreSpec = d.ignoreSpectators;
        ignoreTeam = d.ignoreTeammates;

        mobs = d.hostileMobs;
        mobRadius = clamp(d.mobRadius, 5, 256);
        mobCdSec = clamp(d.mobPerTypeCooldownSeconds, 0, 600);

        mention = d.mention;
        keywords = d.keywords != null ? d.keywords : "";
        lowHealth = d.lowHealth;
        lowHealthThr = clamp(d.lowHealthThreshold, 1, 19);
        damage = d.damage;
        invFull = d.inventoryFull;
        lowFood = d.lowFood;
        disconnect = d.disconnect;
        death = d.death;
        durability = d.durability;
        durabilityLeft = clamp(d.durabilityLeft, 1, 200);

        whitelistRaw.clear();
        if (d.whitelist != null) {
            for (String s : d.whitelist) {
                if (s != null && !s.trim().isEmpty()) {
                    whitelistRaw.add(s.trim());
                }
            }
        }
        rebuildWhitelistSet();
    }

    public static synchronized void save() {
        if (configFile == null) return;
        Data d = new Data();
        d.enabled = enabled;
        d.flash = flash;
        d.sound = sound;
        d.soundType = soundChoice != null ? soundChoice : SoundChoice.BELL;
        d.volume = clamp(soundVolume, 0, 100);
        d.cooldownSeconds = clamp(cooldownSec, 0, 120);
        d.alertWhenFocused = alertFocused;
        d.afkMode = afkMode;
        d.afkSeconds = clamp(afkSeconds, 5, 1800);
        d.summaryOnReturn = summary;
        d.customSound = customSound != null ? customSound : "";

        d.nearbyPlayers = nearby;
        d.radius = clamp(radius, 5, 256);
        d.scanIntervalTicks = clamp(scanTicks, 5, 100);
        d.perPlayerCooldownSeconds = clamp(playerCdSec, 0, 600);
        d.ignoreNpcs = ignoreNpcs;
        d.ignoreSpectators = ignoreSpec;
        d.ignoreTeammates = ignoreTeam;

        d.hostileMobs = mobs;
        d.mobRadius = clamp(mobRadius, 5, 256);
        d.mobPerTypeCooldownSeconds = clamp(mobCdSec, 0, 600);

        d.mention = mention;
        d.keywords = keywords != null ? keywords : "";
        d.lowHealth = lowHealth;
        d.lowHealthThreshold = clamp(lowHealthThr, 1, 19);
        d.damage = damage;
        d.inventoryFull = invFull;
        d.lowFood = lowFood;
        d.disconnect = disconnect;
        d.death = death;
        d.durability = durability;
        d.durabilityLeft = clamp(durabilityLeft, 1, 200);

        d.whitelist = new ArrayList<String>(whitelistRaw);
        try {
            Files.createDirectories(configFile.getParent());
            Files.write(configFile, GSON.toJson(d).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static void rebuildWhitelistSet() {
        Set<String> set = new HashSet<String>();
        for (String n : whitelistRaw) {
            set.add(n.toLowerCase(Locale.ROOT));
        }
        whitelist = set;
    }

    public static synchronized boolean toggleEnabled() {
        enabled = !enabled;
        save();
        return enabled;
    }

    public static synchronized List<String> whitelistNames() {
        List<String> l = new ArrayList<String>(whitelistRaw);
        Collections.sort(l, String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    public static synchronized boolean whitelistAdd(String name) {
        name = name == null ? "" : name.trim();
        if (name.isEmpty()) return false;
        for (String s : whitelistRaw) {
            if (s.equalsIgnoreCase(name)) return false;
        }
        whitelistRaw.add(name);
        rebuildWhitelistSet();
        save();
        return true;
    }

    public static synchronized boolean whitelistRemove(String name) {
        if (name == null) return false;
        boolean removed = false;
        for (int i = whitelistRaw.size() - 1; i >= 0; i--) {
            if (whitelistRaw.get(i).equalsIgnoreCase(name)) {
                whitelistRaw.remove(i);
                removed = true;
            }
        }
        if (removed) {
            rebuildWhitelistSet();
            save();
        }
        return removed;
    }

    public static synchronized void whitelistClear() {
        whitelistRaw.clear();
        rebuildWhitelistSet();
        save();
    }
}
