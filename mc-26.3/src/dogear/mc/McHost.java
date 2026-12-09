package dogear.mc;

import dogear.core.Host;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.language.I18n;
import java.util.Locale;
import net.minecraft.core.BlockPos;

final class McHost implements Host {
    @Override public String tr(String key) { return I18n.get("dogear." + key); }

    @Override public String position() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        BlockPos p = mc.player.blockPosition();
        return "XYZ " + p.getX() + " " + p.getY() + " " + p.getZ() + " (" + mc.level.dimension().identifier().getPath() + ")";
    }

    @Override public String key(String action) {
        net.minecraft.client.KeyMapping k = switch (action) {
            case "open" -> Common.OPEN;
            case "hide" -> Common.HIDE;
            case "mark" -> Common.MARK;
            case "quick" -> Common.QUICK;
            default -> Common.CHECK;
        };
        return k.getTranslatedKeyMessage().getString();
    }

    @Override public void sound(String name, float volume) {
        SoundEvent e;
        float pitch = 1f;
        switch (name) {
            case "flip" -> e = SoundEvents.BOOK_PAGE_TURN;
            case "open" -> e = SoundEvents.BOOK_PUT;
            case "done" -> { e = SoundEvents.EXPERIENCE_ORB_PICKUP; pitch = 1.6f; volume *= 0.5f; }
            default -> { e = SoundEvents.WOODEN_BUTTON_CLICK_ON; pitch = 1.5f; }
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    private static Item item(String id) {
        Identifier rl = Identifier.tryParse(id);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return null;
        Item it = BuiltInRegistries.ITEM.getValue(rl);
        return it == Items.AIR ? null : it;
    }

    @Override public int count(String itemId) {
        Minecraft mc = Minecraft.getInstance();
        Item it = item(itemId);
        if (mc.player == null || it == null) return -1;
        Inventory inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(it)) n += s.getCount();
        }
        return n;
    }

    @Override public String itemName(String itemId) {
        Item it = item(itemId);
        return it == null ? null : new ItemStack(it).getHoverName().getString();
    }

    @Override public String heldItem() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getMainHandItem().isEmpty()) return null;
        return BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()).toString();
    }

    @Override public String resolveItem(String text) {
        String id = text.toLowerCase(Locale.ROOT);
        if (!id.contains(":")) id = "minecraft:" + id;
        return item(id) == null ? null : id;
    }

    @Override public void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.gui.hud.setOverlayMessage(Component.literal(text), false);
    }

    @Override public String clipboard() { return Minecraft.getInstance().keyboardHandler.getClipboard(); }
    @Override public void clipboard(String s) { Minecraft.getInstance().keyboardHandler.setClipboard(s); }

    // ---------- журнал мира: найденные структуры (только одиночная игра, на сервере данных нет) ----------

    private final java.util.List<String[]> found = new java.util.ArrayList<>();

    private synchronized java.util.List<String[]> drain() {
        java.util.List<String[]> r = new java.util.ArrayList<>(found);
        found.clear();
        return r;
    }

    private synchronized void add(String[] d) { found.add(d); }

    @Override public java.util.List<String[]> discoveries() {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.server.MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null || mc.level == null) return drain();
        BlockPos p = mc.player.blockPosition();
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim = mc.level.dimension();
        // структуры читаем в потоке сервера, а результат забираем в следующий раз
        server.execute(() -> scan(server, dim, p));
        return drain();
    }

    private void scan(net.minecraft.server.MinecraftServer server, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, BlockPos p) {
        try {
            net.minecraft.server.level.ServerLevel level = server.getLevel(dim);
            if (level == null) return;
            net.minecraft.world.level.StructureManager sm = level.structureManager();
            net.minecraft.core.Registry<net.minecraft.world.level.levelgen.structure.Structure> reg =
                    level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            for (net.minecraft.world.level.levelgen.structure.Structure s : sm.getAllStructuresAt(p).keySet()) {
                net.minecraft.world.level.levelgen.structure.StructureStart start = sm.getStructureAt(p, s);
                Identifier id = reg.getKey(s);
                if (id == null || !start.isValid()) continue;
                BlockPos c = start.getBoundingBox().getCenter();
                String key = dim.identifier() + ":" + id + ":" + start.getChunkPos().x() + "," + start.getChunkPos().z();
                String pos = "XYZ " + c.getX() + " " + c.getY() + " " + c.getZ() + " (" + dim.identifier().getPath() + ")";
                add(new String[]{key, structName(id.getPath()), pos});
            }
        } catch (Exception e) {
            System.err.println("[Dogear] structure scan failed: " + e);
        }
    }

    private static String structName(String path) {
        for (String pre : new String[]{"village", "ruined_portal", "mineshaft", "shipwreck", "ocean_ruin"}) {
            if (path.startsWith(pre)) { path = pre; break; }
        }
        if (path.startsWith("bastion")) path = "bastion_remnant";
        String key = "dogear.s." + path;
        String tr = I18n.get(key);
        if (!tr.equals(key)) return tr;
        String pretty = path.replace('_', ' ');
        return Character.toUpperCase(pretty.charAt(0)) + pretty.substring(1);
    }
}
