package dogear.forge;

import dogear.core.Host;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;

final class ForgeHost implements Host {
    @Override public String tr(String key) { return I18n.get("dogear." + key); }

    @Override public String position() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        BlockPos p = mc.player.blockPosition();
        return "XYZ " + p.getX() + " " + p.getY() + " " + p.getZ() + " (" + mc.level.dimension().location().getPath() + ")";
    }

    @Override public String clipboard() { return Minecraft.getInstance().keyboardHandler.getClipboard(); }
    @Override public void clipboard(String s) { Minecraft.getInstance().keyboardHandler.setClipboard(s); }
}
