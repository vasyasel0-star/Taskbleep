package dogear.mc;

import dogear.core.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class McGfx implements Gfx {
    private final GuiGraphicsExtractor g;
    public McGfx(GuiGraphicsExtractor g) { this.g = g; }

    @Override public void fill(int x1, int y1, int x2, int y2, int argb) { g.fill(x1, y1, x2, y2, argb); }
    @Override public void text(String s, int x, int y, int argb) { g.text(Minecraft.getInstance().font, s, x, y, argb, false); }
    @Override public int width(String s) { return Minecraft.getInstance().font.width(s); }
    @Override public void push(int x, int y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
    }
    @Override public void pop() { g.pose().popMatrix(); }
}
