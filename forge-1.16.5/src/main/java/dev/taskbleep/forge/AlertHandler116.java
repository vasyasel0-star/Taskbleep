package dev.taskbleep.forge;

import dev.taskbleep.core.AlertConfig;
import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.core.TaskbleepCore;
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
import net.minecraft.client.GameSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.client.network.play.ClientPlayNetHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import org.lwjgl.glfw.GLFW;

public final class AlertHandler116 {
    public static final AlertHandler116 INSTANCE = new AlertHandler116();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final TaskbleepCore core = new TaskbleepCore();
    private final List<ITextComponent> missed = new ArrayList<ITextComponent>();
    private final Set<UUID> present = new HashSet<UUID>();
    private final Map<UUID, Long> lastPlayerAlert = new HashMap<UUID, Long>();
    private final Set<Integer> presentMobs = new HashSet<Integer>();
    private final Map<EntityType<?>, Long> lastMobAlert = new HashMap<EntityType<?>, Long>();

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

    private AlertHandler116() {}

    public void scheduleTest(long delayMs) {
        testAtMs = System.currentTimeMillis() + delayMs;
    }

    public void requestOpenConfig() {
        openConfigRequested = true;
    }

    public void chat(ITextComponent c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) return;
        mc.gui.getChat().addMessage(new TranslationTextComponent("msg.taskbleep.prefix").withStyle(TextFormatting.GOLD).append(c));
    }

    public int whitelistNearby() {
        Minecraft mc = Minecraft.getInstance();
        ClientPlayerEntity self = mc.player;
        ClientWorld level = mc.level;
        if (self == null || level == null) return 0;
        double r = AlertConfig.radius;
        double r2 = r * r;
        int added = 0;
        for (PlayerEntity p : level.players()) {
            if (p == self || self.distanceToSqr(p) > r2) continue;
            if (AlertConfig.whitelistAdd(p.getName().getString())) added++;
        }
        return added;
    }

    public static void playSound(SoundChoice choice, int volumePercent) {
        float vol = volumePercent / 100f;
        if (vol <= 0f) return;
        if (choice == SoundChoice.CUSTOM) {
            boolean ok = CustomSounds116.play(
                    AlertConfig.customSound,
                    volumePercent,
                    name -> INSTANCE.chat(new TranslationTextComponent("msg.taskbleep.decode_failed", name)),
                    fallback -> playSound(fallback, AlertConfig.soundVolume));
            if (ok) return;
        }
        SoundEvent ev = soundOf(choice);
        Minecraft.getInstance().getSoundManager().play(new SimpleSound(
                ev.getLocation(), SoundCategory.MASTER, vol, 1.0F, false, 0,
                ISound.AttenuationType.NONE, 0.0D, 0.0D, 0.0D, true));
    }

    private static SoundEvent soundOf(SoundChoice choice) {
        switch (choice) {
            case XP_ORB: return SoundEvents.EXPERIENCE_ORB_PICKUP;
            case LEVEL_UP: return SoundEvents.PLAYER_LEVELUP;
            case ANVIL: return SoundEvents.ANVIL_LAND;
            case TOAST: return SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
            case BEACON: return SoundEvents.BEACON_POWER_SELECT;
            case CHIME: return SoundEvents.NOTE_BLOCK_CHIME;
            case VILLAGER: return SoundEvents.VILLAGER_NO;
            default: return SoundEvents.BELL_BLOCK;
        }
    }

    public void onClientTick() {
        Minecraft mc = Minecraft.getInstance();

        handleKeys(mc);
        CustomSounds116.tick();

        boolean focused = mc.isWindowActive();
        long now = System.currentTimeMillis();

        if (testAtMs > 0 && now >= testAtMs) {
            testAtMs = 0;
            fire(mc, new TranslationTextComponent("msg.taskbleep.test"), true);
        }

        if (!AlertConfig.enabled) {
            wasFocused = focused;
            wasAway = !focused;
            return;
        }

        ClientPlayerEntity self = mc.player;
        ClientWorld level = mc.level;
        if (self == null || level == null) {
            wasFocused = focused;
            wasAway = !focused;
            lastActivityMs = now;
            afk = false;
            resetState();
            return;
        }

        if (focused && !wasFocused) lastActivityMs = now;
        wasFocused = focused;
        trackActivity(mc, self, focused, now);

        boolean away = !focused || afk;
        if (!away && wasAway) onFocusGained(mc);
        boolean justLeft = away && !wasAway;
        wasAway = away;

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

    public void onChatMessage(ITextComponent message, UUID senderUuid) {
        if (!AlertConfig.enabled || !AlertConfig.mention || message == null) return;
        Minecraft mc = Minecraft.getInstance();
        ClientPlayerEntity self = mc.player;
        if (self == null) return;
        if (!AlertConfig.alertFocused && !isAway(mc)) return;
        if (senderUuid != null && self.getUUID().equals(senderUuid)) return;

        String text = message.getString();
        String name = self.getName().getString();
        if (!core.mentionPattern(name).matcher(text).find()) return;
        if (TaskbleepCore.looksLikeOwn(text, name)) return;

        String snippet = text.length() > 80 ? text.substring(0, 80) + "..." : text;
        alert(mc, new TranslationTextComponent("msg.taskbleep.mention", snippet), false);
    }

    public void onLogout() {
        Minecraft mc = Minecraft.getInstance();
        resetState();
        if (AlertConfig.enabled && AlertConfig.disconnect && isAway(mc)) {
            fire(mc, new TranslationTextComponent("msg.taskbleep.disconnected"), true);
        }
    }

    public void onLogin() {
        if (AlertConfig.soundChoice == SoundChoice.CUSTOM) {
            CustomSounds116.preload(
                    AlertConfig.customSound,
                    name -> chat(new TranslationTextComponent("msg.taskbleep.decode_failed", name)),
                    fallback -> playSound(fallback, AlertConfig.soundVolume));
        }
        resetState();
        missed.clear();
        lastPlayerAlert.clear();
        lastMobAlert.clear();
    }

    private boolean isAway(Minecraft mc) {
        return !mc.isWindowActive() || afk;
    }

    private void trackActivity(Minecraft mc, ClientPlayerEntity self, boolean focused, long now) {
        if (!AlertConfig.afkMode || !focused) {
            afk = false;
            lastYaw = self.yRot;
            lastPitch = self.xRot;
            return;
        }
        GameSettings o = mc.options;
        boolean active = mc.screen != null
                || self.yRot != lastYaw || self.xRot != lastPitch
                || o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown()
                || o.keyJump.isDown() || o.keyShift.isDown() || o.keyAttack.isDown() || o.keyUse.isDown();
        lastYaw = self.yRot;
        lastPitch = self.xRot;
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
                        new TranslationTextComponent(v ? "msg.taskbleep.enabled" : "msg.taskbleep.disabled"), true);
            }
        }
        if (openConfigRequested) {
            openConfigRequested = false;
            mc.setScreen(new AlertConfigScreen116(mc.screen));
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

    private void prime(ClientPlayerEntity self, ClientWorld level) {
        lastHealth = self.getHealth();
        wasDead = self.isDeadOrDying();
        lowHealthLatched = lastHealth <= AlertConfig.lowHealthThr;
        wasInvFull = isInventoryFull(self);
        lowFoodLatched = self.getFoodData().getFoodLevel() <= TaskbleepCore.LOW_FOOD_LEVEL;
        ItemStack low = findLowDurability(self);
        lastLowItem = low == null ? null : low.getItem();
        present.clear();
        double r = AlertConfig.radius;
        double r2 = r * r;
        for (PlayerEntity o : level.players()) {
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

    private void checkHealth(Minecraft mc, ClientPlayerEntity self) {
        float hp = self.getHealth();
        if (self.isDeadOrDying()) {
            if (!wasDead) {
                wasDead = true;
                if (AlertConfig.death) alert(mc, new TranslationTextComponent("msg.taskbleep.death"), true);
            }
            lastHealth = hp;
            return;
        }
        wasDead = false;

        if (AlertConfig.damage && lastHealth >= 0f && hp < lastHealth - 0.01f) {
            alert(mc, new TranslationTextComponent("msg.taskbleep.damage",
                    TaskbleepCore.fmt((lastHealth - hp) / 2f), TaskbleepCore.fmt(hp / 2f)), false);
        }

        if (AlertConfig.lowHealth) {
            if (hp <= AlertConfig.lowHealthThr) {
                if (!lowHealthLatched) {
                    lowHealthLatched = true;
                    alert(mc, new TranslationTextComponent("msg.taskbleep.low_health", TaskbleepCore.fmt(hp / 2f)), false);
                }
            } else if (hp > AlertConfig.lowHealthThr + 2) {
                lowHealthLatched = false;
            }
        }
        lastHealth = hp;
    }

    private void scan(Minecraft mc, ClientPlayerEntity self, ClientWorld level) {
        if (AlertConfig.nearby) scanPlayers(mc, self, level);
        if (AlertConfig.mobs) scanMobs(mc, self, level);

        if (AlertConfig.invFull) {
            boolean full = isInventoryFull(self);
            if (full && !wasInvFull) alert(mc, new TranslationTextComponent("msg.taskbleep.inv_full"), false);
            wasInvFull = full;
        }

        if (AlertConfig.lowFood && !self.isCreative() && !self.isSpectator()) {
            int food = self.getFoodData().getFoodLevel();
            if (food <= TaskbleepCore.LOW_FOOD_LEVEL) {
                if (!lowFoodLatched) {
                    lowFoodLatched = true;
                    alert(mc, new TranslationTextComponent("msg.taskbleep.low_food"), false);
                }
            } else if (food > TaskbleepCore.LOW_FOOD_LEVEL + 2) {
                lowFoodLatched = false;
            }
        }

        if (AlertConfig.durability) {
            ItemStack low = findLowDurability(self);
            if (low == null) {
                lastLowItem = null;
            } else if (low.getItem() != lastLowItem) {
                lastLowItem = low.getItem();
                alert(mc, new TranslationTextComponent("msg.taskbleep.durability", low.getHoverName()), false);
            }
        }
    }

    private void scanPlayers(Minecraft mc, ClientPlayerEntity self, ClientWorld level) {
        double r = AlertConfig.radius;
        double r2 = r * r;
        long now = System.currentTimeMillis();
        long cd = AlertConfig.playerCdSec * 1000L;
        ClientPlayNetHandler conn = mc.getConnection();
        Set<UUID> current = new HashSet<UUID>();

        for (PlayerEntity o : level.players()) {
            if (o == self) continue;
            double d2 = self.distanceToSqr(o);
            if (d2 > r2) continue;
            UUID id = o.getUUID();
            current.add(id);
            if (present.contains(id)) continue;
            if (!passesFilters(self, o, conn)) continue;
            Long last = lastPlayerAlert.get(id);
            if (last != null && now - last < cd) continue;
            lastPlayerAlert.put(id, now);
            alert(mc, new TranslationTextComponent("msg.taskbleep.player_nearby",
                    o.getName(), Math.round(Math.sqrt(d2))), false);
        }

        present.clear();
        present.addAll(current);
        if (lastPlayerAlert.size() > 256) {
            lastPlayerAlert.values().removeIf(t -> now - t > 600_000L);
        }
    }

    private static boolean isHostile(Entity e) {
        return e instanceof IMob && e instanceof LivingEntity && ((LivingEntity) e).isAlive();
    }

    private void scanMobs(Minecraft mc, ClientPlayerEntity self, ClientWorld level) {
        double r = AlertConfig.mobRadius;
        double r2 = r * r;
        long now = System.currentTimeMillis();
        long cd = AlertConfig.mobCdSec * 1000L;
        Set<Integer> current = new HashSet<Integer>();

        for (Entity en : level.entitiesForRendering()) {
            if (!isHostile(en)) continue;
            double d2 = self.distanceToSqr(en);
            if (d2 > r2) continue;
            int id = en.getId();
            current.add(id);
            if (presentMobs.contains(id)) continue;
            Long last = lastMobAlert.get(en.getType());
            if (last != null && now - last < cd) continue;
            lastMobAlert.put(en.getType(), now);
            alert(mc, new TranslationTextComponent("msg.taskbleep.mob_nearby",
                    en.getName(), Math.round(Math.sqrt(d2))), false);
        }

        presentMobs.clear();
        presentMobs.addAll(current);
        if (lastMobAlert.size() > 128) {
            lastMobAlert.values().removeIf(t -> now - t > 600_000L);
        }
    }

    private boolean passesFilters(ClientPlayerEntity self, PlayerEntity o, ClientPlayNetHandler conn) {
        String name = o.getName().getString();
        if (AlertConfig.whitelist.contains(name.toLowerCase(Locale.ROOT))) return false;
        if (AlertConfig.ignoreSpec && o.isSpectator()) return false;
        if (AlertConfig.ignoreTeam && self.isAlliedTo(o)) return false;
        if (AlertConfig.ignoreNpcs && conn != null && conn.getPlayerInfo(o.getUUID()) == null) return false;
        return true;
    }

    private static boolean isInventoryFull(ClientPlayerEntity p) {
        for (int i = 0; i < 36; i++) {
            if (p.inventory.getItem(i).isEmpty()) return false;
        }
        return true;
    }

    private static ItemStack findLowDurability(ClientPlayerEntity p) {
        int left = AlertConfig.durabilityLeft;
        ItemStack s = p.getMainHandItem();
        if (isLow(s, left)) return s;
        s = p.getOffhandItem();
        if (isLow(s, left)) return s;
        EquipmentSlotType[] slots = {EquipmentSlotType.HEAD, EquipmentSlotType.CHEST, EquipmentSlotType.LEGS, EquipmentSlotType.FEET};
        for (EquipmentSlotType slot : slots) {
            ItemStack a = p.getItemBySlot(slot);
            if (isLow(a, left)) return a;
        }
        return null;
    }

    private static boolean isLow(ItemStack s, int left) {
        return !s.isEmpty() && s.isDamageableItem() && s.getMaxDamage() - s.getDamageValue() <= left;
    }

    private void onFocusGained(Minecraft mc) {
        if (AlertConfig.summary && !missed.isEmpty() && mc.player != null) {
            chat(new TranslationTextComponent("msg.taskbleep.summary_header", missed.size()).withStyle(TextFormatting.YELLOW));
            int shown = Math.min(missed.size(), 10);
            for (int i = 0; i < shown; i++) {
                mc.gui.getChat().addMessage(missed.get(i));
            }
            if (missed.size() > shown) {
                mc.gui.getChat().addMessage(new TranslationTextComponent("msg.taskbleep.summary_more", missed.size() - shown)
                        .withStyle(TextFormatting.GRAY));
            }
        }
        missed.clear();
    }

    private void alert(Minecraft mc, ITextComponent msg, boolean force) {
        if (isAway(mc) && missed.size() < TaskbleepCore.MAX_MISSED) {
            missed.add(new StringTextComponent("[" + LocalTime.now().format(TIME) + "] ")
                    .withStyle(TextFormatting.GRAY).append(msg));
        }
        fire(mc, msg, force);
    }

    private void fire(Minecraft mc, ITextComponent msg, boolean force) {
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
}
