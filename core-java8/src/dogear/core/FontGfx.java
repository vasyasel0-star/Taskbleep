package dogear.core;

/** Обёртка, которая масштабирует только текст: так работает настройка размера шрифта. */
final class FontGfx implements Gfx {
    private final Gfx g;
    private final float f;
    FontGfx(Gfx g, float f) { this.g = g; this.f = f; }

    @Override public void fill(int x1, int y1, int x2, int y2, int argb) { g.fill(x1, y1, x2, y2, argb); }
    @Override public void text(String s, int x, int y, int argb) {
        if (f == 1f) { g.text(s, x, y, argb); return; }
        g.push(x, y, f);
        g.text(s, 0, 0, argb);
        g.pop();
    }
    @Override public int width(String s) { return f == 1f ? g.width(s) : Math.round(g.width(s) * f); }
    @Override public void push(int x, int y, float scale) { g.push(x, y, scale); }
    @Override public void pop() { g.pop(); }
}
