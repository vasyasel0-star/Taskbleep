package dogear.mc;

import dogear.core.Host;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.feature.StructureFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

final class McHost implements Host {
    @Override public String tr(String key) { return I18n.get("dogear." + key); }

    @Override public String position() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        BlockPos p = mc.player.blockPosition();
        return "XYZ " + p.getX() + " " + p.getY() + " " + p.getZ() + " (" + mc.level.dimension().location().getPath() + ")";
    }

    @Override public String key(String action) {
        net.minecraft.client.KeyMapping k;
        switch (action) {
            case "open": k = Common.OPEN; break;
            case "hide": k = Common.HIDE; break;
            case "mark": k = Common.MARK; break;
            case "quick": k = Common.QUICK; break;
            default: k = Common.CHECK; break;
        }
        return k.getTranslatedKeyMessage().getString();
    }

    @Override public void sound(String name, float volume) {
        SoundEvent e;
        float pitch = 1f;
        switch (name) {
            case "flip": e = SoundEvents.BOOK_PAGE_TURN; break;
            case "open": e = SoundEvents.BOOK_PUT; break;
            case "done": e = SoundEvents.EXPERIENCE_ORB_PICKUP; pitch = 1.6f; volume *= 0.5f; break;
            default: e = SoundEvents.WOODEN_BUTTON_CLICK_ON; pitch = 1.5f; break;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !Registry.ITEM.containsKey(rl)) return null;
        Item it = Registry.ITEM.get(rl);
        return it == Items.AIR ? null : it;
    }

    @Override public int count(String itemId) {
        Minecraft mc = Minecraft.getInstance();
        Item it = item(itemId);
        if (mc.player == null || it == null) return -1;
        Inventory inv = mc.player.inventory;
        int n = 0;
        for (ItemStack s : inv.items) if (s.getItem() == it) n += s.getCount();
        for (ItemStack s : inv.offhand) if (s.getItem() == it) n += s.getCount();
        return n;
    }

    @Override public String itemName(String itemId) {
        Item it = item(itemId);
        return it == null ? null : new ItemStack(it).getHoverName().getString();
    }

    @Override public String heldItem() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getMainHandItem().isEmpty()) return null;
        return Registry.ITEM.getKey(mc.player.getMainHandItem().getItem()).toString();
    }

    @Override public String resolveItem(String text) {
        String id = text.toLowerCase(Locale.ROOT);
        if (!id.contains(":")) id = "minecraft:" + id;
        return item(id) == null ? null : id;
    }

    @Override public void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(new TextComponent(text), true);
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
        server.execute(() -> scan(server, dim, p));
        return drain();
    }

    private void scan(net.minecraft.server.MinecraftServer server, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, BlockPos p) {
        try {
            net.minecraft.server.level.ServerLevel level = server.getLevel(dim);
            if (level == null) return;
            for (Map.Entry<StructureFeature<?>, StructureStart<?>> entry : level.getChunkAt(p).getAllStarts().entrySet()) {
                StructureStart<?> start = entry.getValue();
                if (!start.isValid()) continue;
                BoundingBox box = start.getBoundingBox();
                if (!box.isInside(p)) continue;
                ResourceLocation id = Registry.STRUCTURE_FEATURE.getKey(entry.getKey());
                if (id == null) continue;
                int cx = (box.x0 + box.x1) / 2;
                int cy = (box.y0 + box.y1) / 2;
                int cz = (box.z0 + box.z1) / 2;
                String key = dim.location() + ":" + id + ":" + start.getChunkX() + "," + start.getChunkZ();
                String pos = "XYZ " + cx + " " + cy + " " + cz + " (" + dim.location().getPath() + ")";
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
        if (I18n.exists(key)) return I18n.get(key);
        String pretty = path.replace('_', ' ');
        return Character.toUpperCase(pretty.charAt(0)) + pretty.substring(1);
    }
}
