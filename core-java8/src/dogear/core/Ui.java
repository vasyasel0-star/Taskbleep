package dogear.core;

import java.util.ArrayList;
import java.util.List;

/** Кликабельные области и общие куски отрисовки. Области пересобираются каждый кадр. */
class Ui {
    interface Click { void run(int mx, int my, int button); }

    private static class Area {
        final int x1, y1, x2, y2; final Click click; final String hint;
        Area(int x1, int y1, int x2, int y2, String hint, Click c) {
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2; this.hint = hint; this.click = c;
        }
        boolean has(double x, double y) { return x >= x1 && x < x2 && y >= y1 && y < y2; }
    }

    private final List<Area> areas = new ArrayList<>();
    int mx, my;

    private int ox, oy;
    private float sc = 1;

    void clear() { areas.clear(); reset(); }

    void transform(int x, int y, float scale) { ox = x; oy = y; sc = scale; }
    void reset() { transform(0, 0, 1); }
    int localX(int x) { return Math.round((x - ox) / sc); }
    int localY(int y) { return Math.round((y - oy) / sc); }
    boolean over(int x, int y, int w, int h) {
        int lx = localX(mx), ly = localY(my);
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    void area(int x, int y, int w, int h, String hint, Click c) {
        areas.add(new Area(ox + Math.round(x * sc), oy + Math.round(y * sc),
                ox + Math.round((x + w) * sc), oy + Math.round((y + h) * sc), hint, c));
    }

    boolean click(int x, int y, int button) {
        for (int i = areas.size() - 1; i >= 0; i--) {
            Area a = areas.get(i);
            if (a.has(x, y)) { a.click.run(x, y, button); return true; }
        }
        return false;
    }

    String hint() {
        for (int i = areas.size() - 1; i >= 0; i--) {
            if (areas.get(i).has(mx, my)) return areas.get(i).hint;
        }
        return null;
    }

    static String fit(Gfx g, String s, int max) {
        if (g.width(s) <= max) return s;
        int n = s.length();
        while (n > 0 && g.width(s.substring(0, n) + "..") > max) n--;
        return s.substring(0, n) + "..";
    }

    /** Перенос по словам. Возвращает начала строк, чтобы правильно ставить курсор. */
    static List<int[]> wrap(Gfx g, String s, int max) {
        String key = max + "|" + g.width("WWW") + "|" + s;
        List<int[]> cached = WRAPS.get(key);
        if (cached == null) {
            if (WRAPS.size() > 2000) WRAPS.clear();
            cached = split(g, s, max);
            WRAPS.put(key, cached);
        }
        return cached;
    }

    private static final java.util.Map<String, List<int[]>> WRAPS = new java.util.HashMap<>();

    private static List<int[]> split(Gfx g, String s, int max) {
        List<int[]> out = new ArrayList<>();
        int start = 0;
        while (true) {
            int end = start;
            while (end < s.length() && g.width(s.substring(start, end + 1)) <= max) end++;
            if (end >= s.length()) { out.add(new int[]{start, s.length()}); return out; }
            if (end == start) end++;
            int space = s.lastIndexOf(' ', end - 1);
            if (space > start) end = space + 1;
            out.add(new int[]{start, end});
            start = end;
            if (start >= s.length()) return out;
        }
    }

    /** Сглаженный прямоугольник со скруглёнными углами: рисуется с точностью в полпикселя. */
    static void round(Gfx g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        g.push(x, y, 0.5f);
        int W = w * 2, H = h * 2;
        float[] inset = insets(r * 2);
        int R = inset.length;
        int alpha = color >>> 24, rgb = color & 0xFFFFFF;
        for (int i = 0; i < R; ) {
            int k = (int) inset[i], end = i + 1;
            while (end < R && inset[end] == inset[i]) end++;
            int edge = (int) (alpha * (1 - (inset[i] - k))) << 24 | rgb;
            for (int top : new int[]{i, H - end}) {
                int bottom = top + end - i;
                g.fill(k + 1, top, W - k - 1, bottom, color);
                g.fill(k, top, k + 1, bottom, edge);
                g.fill(W - k - 1, top, W - k, bottom, edge);
            }
            i = end;
        }
        g.fill(0, R, W, H - R, color);
        g.pop();
    }

    private static final java.util.Map<Integer, float[]> INSETS = new java.util.HashMap<>();

    private static float[] insets(int r) {
        return INSETS.computeIfAbsent(r, n -> {
            float[] a = new float[n];
            for (int i = 0; i < n; i++) {
                double dy = n - i - 0.5;
                a[i] = (float) (n - Math.sqrt(n * (double) n - dy * dy));
            }
            return a;
        });
    }

    static void box(Gfx g, int x, int y, int w, int h, int color) { round(g, x, y, w, h, 3, color); }

    /** Пунктирная строчка по краю обложки. */
    static void stitches(Gfx g, int x1, int y1, int x2, int y2, int color) {
        for (int x = x1 + 5; x < x2 - 7; x += 7) { g.fill(x, y1, x + 4, y1 + 1, color); g.fill(x, y2, x + 4, y2 + 1, color); }
        for (int y = y1 + 5; y < y2 - 7; y += 7) { g.fill(x1, y, x1 + 1, y + 4, color); g.fill(x2, y, x2 + 1, y + 4, color); }
    }

    /** Ленточка-закладка с раздвоенным концом. */
    static void ribbon(Gfx g, int x, int y, int len, int color) {
        g.fill(x, y, x + 9, y + len, color);
        for (int i = 0; i < 5; i++) {
            g.fill(x, y + len + i, x + 4 - i, y + len + i + 1, color);
            g.fill(x + 5 + i, y + len + i, x + 9, y + len + i + 1, color);
        }
        g.fill(x + 2, y, x + 3, y + len, 0x40FFFFFF);
    }

    static void check(Gfx g, int x, int y, boolean done, int accent) {
        round(g, x, y, 8, 8, 2, done ? accent : 0xFF9A7B52);
        if (!done) round(g, x + 1, y + 1, 6, 6, 1, 0xFFFFF8E6);
        else {
            int c = 0xFFFFFFFF;
            g.fill(x + 1, y + 4, x + 3, y + 6, c);
            g.fill(x + 3, y + 5, x + 4, y + 7, c);
            g.fill(x + 4, y + 3, x + 5, y + 6, c);
            g.fill(x + 5, y + 2, x + 7, y + 4, c);
        }
    }

    /** Загнутый уголок страницы: за него меняется размер. */
    static void grip(Gfx g, int right, int bottom, int under) {
        for (int i = 0; i < 10; i++) {
            g.fill(right - i - 1, bottom - 10 + i, right, bottom - 9 + i, under);
            g.fill(right - 10, bottom - 10 + i, right - i - 1, bottom - 9 + i, Theme.PAPER_EDGE);
        }
    }

    /** Лупа 11x11: круглое стекло, внутри просвет, наискосок ручка. */
    static void magnifier(Gfx g, int x, int y, int c, int glass) {
        round(g, x, y, 8, 8, 4, c);
        round(g, x + 1, y + 1, 6, 6, 3, glass);
        g.fill(x + 2, y + 2, x + 4, y + 3, 0x80FFFFFF);
        for (int i = 0; i < 4; i++) g.fill(x + 6 + i, y + 6 + i, x + 8 + i, y + 8 + i, c);
    }

    /** Три ползунка: значок настроек. */
    static void sliders(Gfx g, int x, int y, int c, int glass) {
        int[] knob = {6, 1, 4};
        for (int i = 0; i < 3; i++) {
            g.fill(x, y + i * 4 + 1, x + 10, y + i * 4 + 2, c);
            round(g, x + knob[i], y + i * 4, 4, 4, 2, c);
        }
    }

    /** Значок книжки с закладкой (для кнопки в меню паузы). */
    static void icon(Gfx g, int x, int y) {
        round(g, x, y, 12, 14, 3, Theme.leather());
        round(g, x + 3, y + 2, 8, 10, 1, Theme.PAPER);
        g.fill(x + 7, y + 2, x + 9, y + 8, Theme.ACCENT);
        g.fill(x + 1, y + 2, x + 2, y + 12, Theme.GOLD);
    }

    /** Значок «копировать»: два листка. */
    static void copyIcon(Gfx g, int x, int y, int c) {
        frame(g, x + 3, y, x + 9, y + 6, c);
        g.fill(x, y + 3, x + 6, y + 9, Theme.PAPER);
        frame(g, x, y + 3, x + 6, y + 9, c);
    }

    private static void frame(Gfx g, int x1, int y1, int x2, int y2, int c) {
        g.fill(x1, y1, x2, y1 + 1, c);
        g.fill(x1, y2 - 1, x2, y2, c);
        g.fill(x1, y1, x1 + 1, y2, c);
        g.fill(x2 - 1, y1, x2, y2, c);
    }
}
