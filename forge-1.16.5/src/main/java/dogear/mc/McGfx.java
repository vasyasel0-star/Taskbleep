package dogear.mc;

import com.mojang.blaze3d.matrix.MatrixStack;
import dogear.core.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;

public final class McGfx implements Gfx {
    private final MatrixStack pose;
    public McGfx(MatrixStack pose) { this.pose = pose; }

    @Override public void fill(int x1, int y1, int x2, int y2, int argb) { AbstractGui.fill(pose, x1, y1, x2, y2, argb); }
    @Override public void text(String s, int x, int y, int argb) { Minecraft.getInstance().font.draw(pose, s, x, y, argb); }
    @Override public int width(String s) { return Minecraft.getInstance().font.width(s); }
    @Override public void push(int x, int y, float scale) {
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1);
    }
    @Override public void pop() { pose.popPose(); }
}
