package dev.taskbleep;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * All the logic. Designed to be cheap:
 *  - while the window is focused (and alertWhenFocused is off) the tick handler
 *    only copies one float and returns;
 *  - while unfocused, health/death checks are O(1) per tick and the heavier
 *    scans (players, inventory, durability) run once per scan interval.
 */
public final class AlertHandler {
    public static final AlertHandler INSTANCE = new AlertHandler();

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_MISSED = 50;
    private static final int LOW_FOOD_LEVEL = 6;

    private final List<Component> missed = new ArrayList<>();
    private final Set<UUID> present = new HashSet<>();
    private final Map<UUID, Long> lastPlayerAlert = new HashMap<>();
    private final Set<Integer> presentMobs = new HashSet<>();
    private final Map<EntityType<?>, Long> lastMobAlert = new HashMap<>();

    private boolean wasFocused = true;
    private boolean wasAway = false;
    private boolean afk = false;
    private long lastActivityMs = System.currentTimeMillis();
    private float lastYaw, lastPitch;
    private boolean primed = false;
    private boolean wasDead, lowHealthLatched, lowFoodLatched, wasInvFull;
    private Item lastLowItem;
    private float lastHealth = -1f;
    private int tickCounter;
    private long lastAlertMs;
    private long testAtMs;
    private boolean openConfigRequested;

    private String mentionKey = "";
    private Pattern mentionPattern;

    private AlertHandler() {}

    // ------------------------------------------------------------------ public API

    public void scheduleTest(long delayMs) {
        testAtMs = System.currentTimeMillis() + delayMs;
    }

    public void requestOpenConfig() {
        openConfigRequested = true;
    }

    public void chat(Component c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) return;
        mc.gui.getChat().addMessage(
                Component.translatable("msg.taskbleep.prefix").withStyle(ChatFormatting.GOLD).append(c));
    }

    /** Adds everybody currently inside the radius to the whitelist. */
    public int whitelistNearby() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        ClientLevel level = mc.level;
        if (self == null || level == null) return 0;
        double r = AlertConfig.radius;
        double r2 = r * r;
        int added = 0;
        for (Player p : level.players()) {
            if (p == self || self.distanceToSqr(p) > r2) continue;
            if (AlertConfig.whitelistAdd(p.getName().getString())) added++;
        }
        return added;
    }

    public static void playSound(SoundChoice choice, int volumePercent) {
        float vol = volumePercent / 100f;
        if (vol <= 0f) return;
        if (choice == SoundChoice.CUSTOM && CustomSounds.play(AlertConfig.customSound, volumePercent)) return;
        SoundEvent ev = choice.event(); // CUSTOM without a usable file falls back to the bell
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ev, 1.0F, vol));
    }

    // ------------------------------------------------------------------ events

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();

        handleKeys(mc);
        CustomSounds.tick();

        boolean focused = mc.isWindowActive();
        long now = System.currentTimeMillis();

        if (testAtMs > 0 && now >= testAtMs) {
            testAtMs = 0;
            fire(mc, Component.translatable("msg.taskbleep.test"), true);
        }

        if (!AlertConfig.enabled) {
            wasFocused = focused;
            wasAway = !focused;
            return;
        }

        LocalPlayer self = mc.player;
        ClientLevel level = mc.level;
        if (self == null || level == null) {
            wasFocused = focused;
            wasAway = !focused;
            lastActivityMs = now;
            afk = false;
            resetState();
            return;
        }

        if (focused && !wasFocused) lastActivityMs = now; // just came back: not AFK
        wasFocused = focused;
        trackActivity(mc, self, focused, now);

        boolean away = !focused || afk;
        if (!away && wasAway) onFocusGained(mc);
        boolean justLeft = away && !wasAway;
        wasAway = away;

        // Cheap path: player is playing, nothing to do.
        if (!away && !AlertConfig.alertFocused) {
            lastHealth = self.getHealth();
            primed = false;
            return;
        }

        if (justLeft || !primed) {
            prime(self, level);
            primed = true;
        }

        checkHealth(mc, self);

        if (++tickCounter >= AlertConfig.scanTicks) {
            tickCounter = 0;
            scan(mc, self, level);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (!AlertConfig.enabled || !AlertConfig.mention) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        if (self == null) return;
        if (!AlertConfig.alertFocused && !isAway(mc)) return;
        if (self.getUUID().equals(e.getSender())) return;

        String text = e.getMessage().getString();
        String name = self.getName().getString();
        if (!mentionPattern(name).matcher(text).find()) return;
        if (looksLikeOwn(text, name)) return;

        String snippet = text.length() > 80 ? text.substring(0, 80) + "..." : text;
        alert(mc, Component.translatable("msg.taskbleep.mention", snippet), false);
    }

    @SubscribeEvent
    public void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        Minecraft mc = Minecraft.getInstance();
        resetState();
        if (AlertConfig.enabled && AlertConfig.disconnect && isAway(mc)) {
            fire(mc, Component.translatable("msg.taskbleep.disconnected"), true);
        }
    }

    @SubscribeEvent
    public void onLogin(ClientPlayerNetworkEvent.LoggingIn e) {
        if (AlertConfig.soundChoice == SoundChoice.CUSTOM) CustomSounds.preload(AlertConfig.customSound);
        resetState();
        missed.clear();
        lastPlayerAlert.clear();
        lastMobAlert.clear();
    }

    // ------------------------------------------------------------------ logic

    /** True when the window is not focused, or the player has been idle (AFK mode) for long enough. */
    private boolean isAway(Minecraft mc) {
        return !mc.isWindowActive() || afk;
    }

    /** Idle detection: any key held, mouse look, or an open screen counts as activity. */
    private void trackActivity(Minecraft mc, LocalPlayer self, boolean focused, long now) {
        if (!AlertConfig.afkMode || !focused) {
            afk = false;
            lastYaw = self.getYRot();
            lastPitch = self.getXRot();
            return;
        }
        net.minecraft.client.Options o = mc.options;
        boolean active = mc.screen != null
                || self.getYRot() != lastYaw || self.getXRot() != lastPitch
                || o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown()
                || o.keyJump.isDown() || o.keyShift.isDown() || o.keyAttack.isDown() || o.keyUse.isDown();
        lastYaw = self.getYRot();
        lastPitch = self.getXRot();
        if (active) lastActivityMs = now;
        afk = now - lastActivityMs >= AlertConfig.afkSeconds * 1000L;
    }

    private void handleKeys(Minecraft mc) {
        while (ClientInit.OPEN_CONFIG.consumeClick()) {
            openConfigRequested = true;
        }
        while (ClientInit.TOGGLE.consumeClick()) {
            boolean v = AlertConfig.toggleEnabled();
            if (mc.player != null) {
                mc.player.displayClientMessage(
                        Component.translatable(v ? "msg.taskbleep.enabled" : "msg.taskbleep.disabled"), true);
            }
        }
        if (openConfigRequested && !(mc.screen instanceof AlertConfigScreen)) {
            openConfigRequested = false;
            mc.setScreen(new AlertConfigScreen(mc.screen));
        }
    }

    private void resetState() {
        primed = false;
        present.clear();
        presentMobs.clear();
        lastHealth = -1f;
        wasDead = false;
        lowHealthLatched = false;
        lowFoodLatched = false;
        wasInvFull = false;
        lastLowItem = null;
        tickCounter = 0;
    }

    /** Snapshot of the current situation so that things you already know about do not alert. */
    private void prime(LocalPlayer self, ClientLevel level) {
        lastHealth = self.getHealth();
        wasDead = self.isDeadOrDying();
        lowHealthLatched = lastHealth <= AlertConfig.lowHealthThr;
        wasInvFull = isInventoryFull(self);
        lowFoodLatched = self.getFoodData().getFoodLevel() <= LOW_FOOD_LEVEL;
        ItemStack low = findLowDurability(self);
        lastLowItem = low == null ? null : low.getItem();
        present.clear();
        double r = AlertConfig.radius;
        double r2 = r * r;
        for (Player o : level.players()) {
            if (o != self && self.distanceToSqr(o) <= r2) present.add(o.getUUID());
        }
        presentMobs.clear();
        double mr = AlertConfig.mobRadius;
        double mr2 = mr * mr;
        for (Entity en : level.entitiesForRendering()) {
            if (isHostile(en) && self.distanceToSqr(en) <= mr2) presentMobs.add(en.getId());
        }
        tickCounter = 0;
    }

    private void checkHealth(Minecraft mc, LocalPlayer self) {
        float hp = self.getHealth();

        if (self.isDeadOrDying()) {
            if (!wasDead) {
                wasDead = true;
                if (AlertConfig.death) alert(mc, Component.translatable("msg.taskbleep.death"), true);
            }
            lastHealth = hp;
            return;
        }
        wasDead = false;

        if (AlertConfig.damage && lastHealth >= 0f && hp < lastHealth - 0.01f) {
            alert(mc, Component.translatable("msg.taskbleep.damage",
                    fmt((lastHealth - hp) / 2f), fmt(hp / 2f)), false);
        }

        if (AlertConfig.lowHealth) {
            if (hp <= AlertConfig.lowHealthThr) {
                if (!lowHealthLatched) {
                    lowHealthLatched = true;
                    alert(mc, Component.translatable("msg.taskbleep.low_health", fmt(hp / 2f)), false);
                }
            } else if (hp > AlertConfig.lowHealthThr + 2) {
                lowHealthLatched = false;
            }
        }
        lastHealth = hp;
    }

    private void scan(Minecraft mc, LocalPlayer self, ClientLevel level) {
        if (AlertConfig.nearby) scanPlayers(mc, self, level);
        if (AlertConfig.mobs) scanMobs(mc, self, level);

        if (AlertConfig.invFull) {
            boolean full = isInventoryFull(self);
            if (full && !wasInvFull) alert(mc, Component.translatable("msg.taskbleep.inv_full"), false);
            wasInvFull = full;
        }

        if (AlertConfig.lowFood && !self.isCreative() && !self.isSpectator()) {
            int food = self.getFoodData().getFoodLevel();
            if (food <= LOW_FOOD_LEVEL) {
                if (!lowFoodLatched) {
                    lowFoodLatched = true;
                    alert(mc, Component.translatable("msg.taskbleep.low_food"), false);
                }
            } else if (food > LOW_FOOD_LEVEL + 2) {
                lowFoodLatched = false;
            }
        }

        if (AlertConfig.durability) {
            ItemStack low = findLowDurability(self);
            if (low == null) {
                lastLowItem = null;
            } else if (low.getItem() != lastLowItem) {
                lastLowItem = low.getItem();
                alert(mc, Component.translatable("msg.taskbleep.durability", low.getHoverName()), false);
            }
        }
    }

    private void scanPlayers(Minecraft mc, LocalPlayer self, ClientLevel level) {
        double r = AlertConfig.radius;
        double r2 = r * r;
        long now = System.currentTimeMillis();
        long cd = AlertConfig.playerCdSec * 1000L;
        ClientPacketListener conn = mc.getConnection();
        Set<UUID> current = new HashSet<>();

        for (Player o : level.players()) {
            if (o == self) continue;
            double d2 = self.distanceToSqr(o);
            if (d2 > r2) continue;
            UUID id = o.getUUID();
            current.add(id);
            if (present.contains(id)) continue;            // already was inside the radius
            if (!passesFilters(self, o, conn)) continue;
            Long last = lastPlayerAlert.get(id);
            if (last != null && now - last < cd) continue;  // same player flickering at the edge
            lastPlayerAlert.put(id, now);
            alert(mc, Component.translatable("msg.taskbleep.player_nearby",
                    o.getName(), Math.round(Math.sqrt(d2))), false);
        }

        present.clear();
        present.addAll(current);

        if (lastPlayerAlert.size() > 256) {
            lastPlayerAlert.values().removeIf(t -> now - t > 600_000L);
        }
    }

    private static boolean isHostile(Entity e) {
        return e instanceof Enemy && e instanceof LivingEntity le && le.isAlive();
    }

    private void scanMobs(Minecraft mc, LocalPlayer self, ClientLevel level) {
        double r = AlertConfig.mobRadius;
        double r2 = r * r;
        long now = System.currentTimeMillis();
        long cd = AlertConfig.mobCdSec * 1000L;
        Set<Integer> current = new HashSet<>();

        for (Entity en : level.entitiesForRendering()) {
            if (!isHostile(en)) continue;
            double d2 = self.distanceToSqr(en);
            if (d2 > r2) continue;
            int id = en.getId();
            current.add(id);
            if (presentMobs.contains(id)) continue;          // was already inside the radius
            Long last = lastMobAlert.get(en.getType());
            if (last != null && now - last < cd) continue;   // same mob type alerted recently
            lastMobAlert.put(en.getType(), now);
            alert(mc, Component.translatable("msg.taskbleep.mob_nearby",
                    en.getName(), Math.round(Math.sqrt(d2))), false);
        }

        presentMobs.clear();
        presentMobs.addAll(current);

        if (lastMobAlert.size() > 128) {
            lastMobAlert.values().removeIf(t -> now - t > 600_000L);
        }
    }

    private boolean passesFilters(LocalPlayer self, Player o, ClientPacketListener conn) {
        String name = o.getName().getString();
        if (AlertConfig.whitelist.contains(name.toLowerCase(Locale.ROOT))) return false;
        if (AlertConfig.ignoreSpec && o.isSpectator()) return false;
        if (AlertConfig.ignoreTeam && self.isAlliedTo(o)) return false;
        if (AlertConfig.ignoreNpcs && conn != null && conn.getPlayerInfo(o.getUUID()) == null) return false;
        return true;
    }

    private static boolean isInventoryFull(LocalPlayer p) {
        for (ItemStack s : p.getInventory().items) {
            if (s.isEmpty()) return false;
        }
        return true;
    }

    private static ItemStack findLowDurability(LocalPlayer p) {
        int left = AlertConfig.durabilityLeft;
        ItemStack s = p.getMainHandItem();
        if (isLow(s, left)) return s;
        s = p.getOffhandItem();
        if (isLow(s, left)) return s;
        for (ItemStack a : p.getInventory().armor) {
            if (isLow(a, left)) return a;
        }
        return null;
    }

    private static boolean isLow(ItemStack s, int left) {
        return !s.isEmpty() && s.isDamageableItem() && s.getMaxDamage() - s.getDamageValue() <= left;
    }

    private void onFocusGained(Minecraft mc) {
        if (AlertConfig.summary && !missed.isEmpty() && mc.player != null) {
            chat(Component.translatable("msg.taskbleep.summary_header", missed.size()).withStyle(ChatFormatting.YELLOW));
            int shown = Math.min(missed.size(), 10);
            for (int i = 0; i < shown; i++) {
                mc.gui.getChat().addMessage(missed.get(i));
            }
            if (missed.size() > shown) {
                mc.gui.getChat().addMessage(Component.translatable("msg.taskbleep.summary_more",
                        missed.size() - shown).withStyle(ChatFormatting.GRAY));
            }
        }
        missed.clear();
    }

    // ------------------------------------------------------------------ effects

    /** Records the event for the summary and fires the effects (subject to cooldown). */
    private void alert(Minecraft mc, Component msg, boolean force) {
        if (isAway(mc) && missed.size() < MAX_MISSED) {
            missed.add(Component.literal("[" + LocalTime.now().format(TIME) + "] ")
                    .withStyle(ChatFormatting.GRAY).append(msg));
        }
        fire(mc, msg, force);
    }

    private void fire(Minecraft mc, Component msg, boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastAlertMs < AlertConfig.cooldownSec * 1000L) return;
        lastAlertMs = now;

        boolean focused = mc.isWindowActive();
        if (AlertConfig.flash && !focused) {
            GLFW.glfwRequestWindowAttention(mc.getWindow().getWindow());
        }
        if (AlertConfig.sound) {
            playSound(AlertConfig.soundChoice, AlertConfig.soundVolume);
        }
        if (focused && mc.player != null) {
            mc.player.displayClientMessage(msg, true);
        }
    }

    // ------------------------------------------------------------------ helpers

    private Pattern mentionPattern(String name) {
        String kw = AlertConfig.keywords;
        String key = name + "\u0000" + kw;
        if (!key.equals(mentionKey) || mentionPattern == null) {
            List<String> terms = new ArrayList<>();
            terms.add(name);
            for (String k : kw.split(",")) {
                k = k.trim();
                if (!k.isEmpty()) terms.add(k);
            }
            StringBuilder sb = new StringBuilder("(?<![\\p{L}\\p{N}_])(?:");
            for (int i = 0; i < terms.size(); i++) {
                if (i > 0) sb.append('|');
                sb.append(Pattern.quote(terms.get(i)));
            }
            sb.append(")(?![\\p{L}\\p{N}_])");
            mentionPattern = Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            mentionKey = key;
        }
        return mentionPattern;
    }

    /** Detects "<Name> hi", "[VIP] Name: hi", "Name » hi" - i.e. our own message echoed back. */
    private static boolean looksLikeOwn(String text, String name) {
        Matcher m = Pattern.compile(
                "^\\s*(?:\\[[^\\]]{0,24}\\]\\s*)*[<\\[]?" + Pattern.quote(name) + "[>\\]]?\\s*[:\u00bb>]",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text);
        return m.find();
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
