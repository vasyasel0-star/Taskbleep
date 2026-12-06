package dev.taskbleep.forge112;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.opengl.Display;

public final class AlertHandler112 {
    public static final AlertHandler112 INSTANCE = new AlertHandler112();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final TaskbleepCore core = new TaskbleepCore();
    private final List<ITextComponent> missed = new ArrayList<ITextComponent>();
    private final Set<UUID> present = new HashSet<UUID>();
    private final Map<UUID, Long> lastPlayerAlert = new HashMap<UUID, Long>();
    private final Set<Integer> presentMobs = new HashSet<Integer>();
    private final Map<String, Long> lastMobAlert = new HashMap<String, Long>();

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

    private AlertHandler112() {}

    public void scheduleTest(long delayMs) {
        testAtMs = System.currentTimeMillis() + delayMs;
    }

    public void requestOpenConfig() {
        openConfigRequested = true;
    }

    public void chat(ITextComponent c) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI == null) return;
        TextComponentTranslation prefix = new TextComponentTranslation("msg.taskbleep.prefix");
        prefix.getStyle().setColor(TextFormatting.GOLD);
        prefix.appendSibling(c);
        mc.ingameGUI.getChatGUI().printChatMessage(prefix);
    }

    public int whitelistNearby() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP self = mc.player;
        WorldClient level = mc.world;
        if (self == null || level == null) return 0;
        double r = AlertConfig.radius;
        double r2 = r * r;
        int added = 0;
        for (EntityPlayer p : level.playerEntities) {
            if (p == self || self.getDistanceSq(p) > r2) continue;
            if (AlertConfig.whitelistAdd(p.getName())) added++;
        }
        return added;
    }

    public static void playSound(SoundChoice choice, int volumePercent) {
        float vol = volumePercent / 100f;
        if (vol <= 0f) return;
        if (choice == SoundChoice.CUSTOM) {
            boolean ok = CustomSounds112.play(
                    AlertConfig.customSound,
                    volumePercent,
                    name -> INSTANCE.chat(new TextComponentTranslation("msg.taskbleep.decode_failed", name)),
                    fallback -> playSound(fallback, AlertConfig.soundVolume));
            if (ok) return;
        }
        SoundEvent ev = soundOf(choice);
        Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(
                ev.getSoundName(), SoundCategory.MASTER, vol, 1.0F, false, 0,
                ISound.AttenuationType.NONE, 0F, 0F, 0F));
    }

    private static SoundEvent soundOf(SoundChoice choice) {
        switch (choice) {
            case XP_ORB: return SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            case LEVEL_UP: return SoundEvents.ENTITY_PLAYER_LEVELUP;
            case ANVIL: return SoundEvents.BLOCK_ANVIL_LAND;
            case TOAST: return SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
            case BEACON: return SoundEvents.BLOCK_NOTE_PLING;
            case CHIME: return SoundEvents.BLOCK_NOTE_CHIME;
            case VILLAGER: return SoundEvents.ENTITY_VILLAGER_NO;
            default: return SoundEvents.BLOCK_NOTE_BELL;
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();

        handleKeys(mc);
        CustomSounds112.tick();

        boolean focused = Display.isActive();
        long now = System.currentTimeMillis();

        if (testAtMs > 0 && now >= testAtMs) {
            testAtMs = 0;
            fire(mc, new TextComponentTranslation("msg.taskbleep.test"), true);
        }

        if (!AlertConfig.enabled) {
            wasFocused = focused;
            wasAway = !focused;
            return;
        }

        EntityPlayerSP self = mc.player;
        WorldClient level = mc.world;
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

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (!AlertConfig.enabled || !AlertConfig.mention) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP self = mc.player;
        if (self == null) return;
        if (!AlertConfig.alertFocused && !isAway()) return;

        String text = e.getMessage().getUnformattedText();
        String name = self.getName();
        if (!core.mentionPattern(name).matcher(text).find()) return;
        if (TaskbleepCore.looksLikeOwn(text, name)) return;

        String snippet = text.length() > 80 ? text.substring(0, 80) + "..." : text;
        alert(mc, new TextComponentTranslation("msg.taskbleep.mention", snippet), false);
    }

    @SubscribeEvent
    public void onLogout(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            resetState();
            if (AlertConfig.enabled && AlertConfig.disconnect && isAway()) {
                fire(mc, new TextComponentTranslation("msg.taskbleep.disconnected"), true);
            }
        });
    }

    @SubscribeEvent
    public void onLogin(FMLNetworkEvent.ClientConnectedToServerEvent e) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (AlertConfig.soundChoice == SoundChoice.CUSTOM) {
                CustomSounds112.preload(
                        AlertConfig.customSound,
                        name -> chat(new TextComponentTranslation("msg.taskbleep.decode_failed", name)),
                        fallback -> playSound(fallback, AlertConfig.soundVolume));
            }
            resetState();
            missed.clear();
            lastPlayerAlert.clear();
            lastMobAlert.clear();
        });
    }

    private boolean isAway() {
        return !Display.isActive() || afk;
    }

    private void trackActivity(Minecraft mc, EntityPlayerSP self, boolean focused, long now) {
        if (!AlertConfig.afkMode || !focused) {
            afk = false;
            lastYaw = self.rotationYaw;
            lastPitch = self.rotationPitch;
            return;
        }
        GameSettings o = mc.gameSettings;
        boolean active = mc.currentScreen != null
                || self.rotationYaw != lastYaw || self.rotationPitch != lastPitch
                || o.keyBindForward.isKeyDown() || o.keyBindBack.isKeyDown()
                || o.keyBindLeft.isKeyDown() || o.keyBindRight.isKeyDown()
                || o.keyBindJump.isKeyDown() || o.keyBindSneak.isKeyDown()
                || o.keyBindAttack.isKeyDown() || o.keyBindUseItem.isKeyDown();
        lastYaw = self.rotationYaw;
        lastPitch = self.rotationPitch;
        if (active) lastActivityMs = now;
        afk = now - lastActivityMs >= AlertConfig.afkSeconds * 1000L;
    }

    private void handleKeys(Minecraft mc) {
        while (TaskbleepMod.OPEN_CONFIG.isPressed()) {
            openConfigRequested = true;
        }
        while (TaskbleepMod.TOGGLE.isPressed()) {
            boolean v = AlertConfig.toggleEnabled();
            if (mc.player != null) {
                mc.player.sendStatusMessage(new TextComponentTranslation(v ? "msg.taskbleep.enabled" : "msg.taskbleep.disabled"), true);
            }
        }
        if (openConfigRequested && !(mc.currentScreen instanceof AlertConfigScreen112)) {
            openConfigRequested = false;
            mc.displayGuiScreen(new AlertConfigScreen112(mc.currentScreen));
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

    private void prime(EntityPlayerSP self, WorldClient level) {
        lastHealth = self.getHealth();
        wasDead = self.isDead || lastHealth <= 0f;
        lowHealthLatched = lastHealth <= AlertConfig.lowHealthThr;
        wasInvFull = isInventoryFull(self);
        lowFoodLatched = self.getFoodStats().getFoodLevel() <= TaskbleepCore.LOW_FOOD_LEVEL;
        ItemStack low = findLowDurability(self);
        lastLowItem = low.isEmpty() ? null : low.getItem();
        present.clear();
        double r = AlertConfig.radius;
        double r2 = r * r;
        for (EntityPlayer o : level.playerEntities) {
            if (o != self && self.getDistanceSq(o) <= r2) present.add(o.getUniqueID());
        }
        presentMobs.clear();
        double mr = AlertConfig.mobRadius;
        double mr2 = mr * mr;
        for (Entity en : level.loadedEntityList) {
            if (isHostile(en) && self.getDistanceSq(en) <= mr2) presentMobs.add(en.getEntityId());
        }
        tickCounter = 0;
    }

    private void checkHealth(Minecraft mc, EntityPlayerSP self) {
        float hp = self.getHealth();
        if (self.isDead || hp <= 0f) {
            if (!wasDead) {
                wasDead = true;
                if (AlertConfig.death) alert(mc, new TextComponentTranslation("msg.taskbleep.death"), true);
            }
            lastHealth = hp;
            return;
        }
        wasDead = false;

        if (AlertConfig.damage && lastHealth >= 0f && hp < lastHealth - 0.01f) {
            alert(mc, new TextComponentTranslation("msg.taskbleep.damage",
                    TaskbleepCore.fmt((lastHealth - hp) / 2f), TaskbleepCore.fmt(hp / 2f)), false);
        }

        if (AlertConfig.lowHealth) {
            if (hp <= AlertConfig.lowHealthThr) {
                if (!lowHealthLatched) {
                    lowHealthLatched = true;
                    alert(mc, new TextComponentTranslation("msg.taskbleep.low_health", TaskbleepCore.fmt(hp / 2f)), false);
                }
            } else if (hp > AlertConfig.lowHealthThr + 2) {
                lowHealthLatched = false;
            }
        }
        lastHealth = hp;
    }

    private void scan(Minecraft mc, EntityPlayerSP self, WorldClient level) {
        if (AlertConfig.nearby) scanPlayers(mc, self, level);
        if (AlertConfig.mobs) scanMobs(mc, self, level);

        if (AlertConfig.invFull) {
            boolean full = isInventoryFull(self);
            if (full && !wasInvFull) alert(mc, new TextComponentTranslation("msg.taskbleep.inv_full"), false);
            wasInvFull = full;
        }

        if (AlertConfig.lowFood && !self.isCreative() && !self.isSpectator()) {
            int food = self.getFoodStats().getFoodLevel();
            if (food <= TaskbleepCore.LOW_FOOD_LEVEL) {
                if (!lowFoodLatched) {
                    lowFoodLatched = true;
                    alert(mc, new TextComponentTranslation("msg.taskbleep.low_food"), false);
                }
            } else if (food > TaskbleepCore.LOW_FOOD_LEVEL + 2) {
                lowFoodLatched = false;
            }
        }

        if (AlertConfig.durability) {
            ItemStack low = findLowDurability(self);
            if (low.isEmpty()) {
                lastLowItem = null;
            } else if (low.getItem() != lastLowItem) {
                lastLowItem = low.getItem();
                alert(mc, new TextComponentTranslation("msg.taskbleep.durability", low.getDisplayName()), false);
            }
        }
    }

    private void scanPlayers(Minecraft mc, EntityPlayerSP self, WorldClient level) {
        double r = AlertConfig.radius;
        double r2 = r * r;
        long now = System.currentTimeMillis();
        long cd = AlertConfig.playerCdSec * 1000L;
        NetHandlerPlayClient conn = mc.getConnection();
        Set<UUID> current = new HashSet<UUID>();

        for (EntityPlayer o : level.playerEntities) {
            if (o == self) continue;
            double d2 = self.getDistanceSq(o);
            if (d2 > r2) continue;
            UUID id = o.getUniqueID();
            current.add(id);
            if (present.contains(id)) continue;
            if (!passesFilters(self, o, conn)) continue;
            Long last = lastPlayerAlert.get(id);
            if (last != null && now - last < cd) continue;
            lastPlayerAlert.put(id, now);
            alert(mc, new TextComponentTranslation("msg.taskbleep.player_nearby",
                    o.getDisplayName(), Math.round(Math.sqrt(d2))), false);
        }

        present.clear();
        present.addAll(current);
        if (lastPlayerAlert.size() > 256) {
            lastPlayerAlert.values().removeIf(t -> now - t > 600_000L);
        }
    }

    private static boolean isHostile(Entity e) {
        return e instanceof IMob && e instanceof EntityLivingBase && e.isEntityAlive();
    }

    private void scanMobs(Minecraft mc, EntityPlayerSP self, WorldClient level) {
        double r = AlertConfig.mobRadius;
        double r2 = r * r;
        long now = System.currentTimeMillis();
        long cd = AlertConfig.mobCdSec * 1000L;
        Set<Integer> current = new HashSet<Integer>();

        for (Entity en : level.loadedEntityList) {
            if (!isHostile(en)) continue;
            double d2 = self.getDistanceSq(en);
            if (d2 > r2) continue;
            int id = en.getEntityId();
            current.add(id);
            if (presentMobs.contains(id)) continue;
            String key = String.valueOf(EntityList.getKey(en));
            Long last = lastMobAlert.get(key);
            if (last != null && now - last < cd) continue;
            lastMobAlert.put(key, now);
            alert(mc, new TextComponentTranslation("msg.taskbleep.mob_nearby",
                    en.getDisplayName(), Math.round(Math.sqrt(d2))), false);
        }

        presentMobs.clear();
        presentMobs.addAll(current);
        if (lastMobAlert.size() > 128) {
            lastMobAlert.values().removeIf(t -> now - t > 600_000L);
        }
    }

    private boolean passesFilters(EntityPlayerSP self, EntityPlayer o, NetHandlerPlayClient conn) {
        String name = o.getName();
        if (AlertConfig.whitelist.contains(name.toLowerCase(Locale.ROOT))) return false;
        if (AlertConfig.ignoreSpec && o.isSpectator()) return false;
        if (AlertConfig.ignoreTeam && self.isOnSameTeam(o)) return false;
        if (AlertConfig.ignoreNpcs && conn != null && conn.getPlayerInfo(o.getUniqueID()) == null) return false;
        return true;
    }

    private static boolean isInventoryFull(EntityPlayerSP p) {
        for (ItemStack s : p.inventory.mainInventory) {
            if (s.isEmpty()) return false;
        }
        return true;
    }

    private static ItemStack findLowDurability(EntityPlayerSP p) {
        int left = AlertConfig.durabilityLeft;
        ItemStack s = p.getHeldItemMainhand();
        if (isLow(s, left)) return s;
        s = p.getHeldItemOffhand();
        if (isLow(s, left)) return s;
        for (ItemStack a : p.inventory.armorInventory) {
            if (isLow(a, left)) return a;
        }
        return ItemStack.EMPTY;
    }

    private static boolean isLow(ItemStack s, int left) {
        return !s.isEmpty() && s.isItemStackDamageable() && s.getMaxDamage() - s.getItemDamage() <= left;
    }

    private void onFocusGained(Minecraft mc) {
        if (AlertConfig.summary && !missed.isEmpty() && mc.player != null) {
            TextComponentTranslation header = new TextComponentTranslation("msg.taskbleep.summary_header", missed.size());
            header.getStyle().setColor(TextFormatting.YELLOW);
            chat(header);
            int shown = Math.min(missed.size(), 10);
            for (int i = 0; i < shown; i++) {
                mc.ingameGUI.getChatGUI().printChatMessage(missed.get(i));
            }
            if (missed.size() > shown) {
                TextComponentTranslation more = new TextComponentTranslation("msg.taskbleep.summary_more", missed.size() - shown);
                more.getStyle().setColor(TextFormatting.GRAY);
                mc.ingameGUI.getChatGUI().printChatMessage(more);
            }
        }
        missed.clear();
    }

    private void alert(Minecraft mc, ITextComponent msg, boolean force) {
        if (isAway() && missed.size() < TaskbleepCore.MAX_MISSED) {
            TextComponentString ts = new TextComponentString("[" + LocalTime.now().format(TIME) + "] ");
            ts.getStyle().setColor(TextFormatting.GRAY);
            ts.appendSibling(msg);
            missed.add(ts);
        }
        fire(mc, msg, force);
    }

    private void fire(Minecraft mc, ITextComponent msg, boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastAlertMs < AlertConfig.cooldownSec * 1000L) return;
        lastAlertMs = now;

        boolean focused = Display.isActive();
        if (AlertConfig.flash && !focused) {
            flashWindowWin32();
        }
        if (AlertConfig.sound) {
            playSound(AlertConfig.soundChoice, AlertConfig.soundVolume);
        }
        if (focused && mc.player != null) {
            mc.player.sendStatusMessage(msg, true);
        }
    }

    private static void flashWindowWin32() {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (!os.contains("win")) return;
            long hwndVal = org.lwjgl.opengl.GLContext.getCapabilities() != null ? getWin32Hwnd() : 0L;
            if (hwndVal == 0L) return;
            WinUser.FLASHWINFO info = new WinUser.FLASHWINFO();
            info.hwnd = new HWND(Pointer.createConstant(hwndVal));
            info.dwFlags = WinUser.FLASHW_ALL | WinUser.FLASHW_TIMERNOFG;
            info.uCount = 3;
            info.dwTimeout = 0;
            info.cbSize = info.size();
            User32.INSTANCE.FlashWindowEx(info);
        } catch (Throwable ignored) {
        }
    }

    private static long getWin32Hwnd() {
        try {
            java.lang.reflect.Method getImpl = Display.class.getDeclaredMethod("getImplementation");
            getImpl.setAccessible(true);
            Object impl = getImpl.invoke(null);
            java.lang.reflect.Method getHwnd = impl.getClass().getDeclaredMethod("getHwnd");
            getHwnd.setAccessible(true);
            Object res = getHwnd.invoke(impl);
            return res instanceof Number ? ((Number) res).longValue() : 0L;
        } catch (Throwable ignored) {
            return 0L;
        }
    }
}
