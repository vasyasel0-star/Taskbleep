package dogear.core;

/** Рисование. Единственное, что нужно реализовать для новой версии игры. */
public interface Gfx {
    void fill(int x1, int y1, int x2, int y2, int argb);
    void text(String s, int x, int y, int argb);
    int width(String s);
    void push(int x, int y, float scale);
    void pop();
}
