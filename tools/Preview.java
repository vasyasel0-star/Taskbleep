import dogear.core.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Прогон ядра без игры: проверки и картинка интерфейса. */
public class Preview {
    static class G implements Gfx {
        final Graphics2D g; int fills, widths; final Deque<AffineTransform> st = new ArrayDeque<>();
        G(Graphics2D g) { this.g = g; g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9)); }
        public void fill(int a, int b, int c, int d, int col) { fills++; g.setColor(new Color(col, true)); g.fillRect(a, b, c - a, d - b); }
        public void text(String s, int x, int y, int col) { g.setColor(new Color(col, true)); g.drawString(s, x, y + 8); }
        public int width(String s) { widths++; return g.getFontMetrics().stringWidth(s); }
        public void push(int x, int y, float s) { st.push(g.getTransform()); g.translate(x, y); g.scale(s, s); }
        public void pop() { g.setTransform(st.pop()); }
    }
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); System.out.println("ok " + what); }

    public static void main(String[] a) throws Exception {
        Map<String, String> lang = new HashMap<>();
        com.google.gson.Gson gson = new com.google.gson.Gson();
        com.google.gson.JsonObject o = gson.fromJson(Files.readString(Path.of(a[0])), com.google.gson.JsonObject.class);
        o.entrySet().forEach(e -> lang.put(e.getKey(), e.getValue().getAsString()));
        Host host = new Host() {
            public String tr(String k) { return lang.getOrDefault("dogear." + k, k); }
            public String position() { return "XYZ 120 64 -380 (overworld)"; }
            public String clipboard() { return "раз\nдва"; }
            public void clipboard(String s) { }
            public String key(String a) { return a.substring(0, 1).toUpperCase(); }
            public void sound(String n, float v) { }
            public void message(String t) { }
            public int count(String id) { return 5; }
            public String itemName(String id) { return id; }
            public String heldItem() { return "minecraft:iron_ingot"; }
            public String resolveItem(String t) { return t.contains(":") ? t : "minecraft:" + t; }
        };
        Path dir = Files.createTempDirectory("dogear");
        Path wf = dir.resolve("w/notes.json");
        Dogear d = new Dogear(host, dir.resolve("cfg"));
        d.enterWorld(wf);
        ok(d.markPosition(), "coords into new note");
        d.leaveWorld(); d.enterWorld(wf);
        ok(Files.readString(wf).contains("XYZ 120"), "world note saved");

        Shelf s = new Shelf(wf);
        Note n = s.notes.get(0);
        n.title = "База у озера"; n.numbered = true; n.pinned = true; n.bookmark = true; n.x = 8; n.y = 40; n.w = 130; n.h = 90;
        n.lines.clear();
        String[] t = {"Построить дом", "Добыть 64 дуба", "Стекло для окон", "Найти алмазы на глубине и не упасть в лаву", "Деревня: XYZ 120 64 -380"};
        for (String x : t) n.lines.add(new Line(x));
        n.lines.get(0).priority = 3; n.lines.get(1).indent = 1; n.lines.get(1).done = true; n.lines.get(2).indent = 1; n.lines.get(3).priority = 2;
        Note m = new Note(); m.title = "Идеи фермы"; m.draft = true; m.color = 2; s.notes.add(m);
        s.touch(); s.save();
        Note so = new Note(); Line l1 = new Line("a"), l2 = new Line("b"), l3 = new Line("b1"); l2.priority = 3; l3.indent = 1;
        so.lines.addAll(java.util.List.of(l1, l2, l3)); so.sort();
        ok(so.lines.get(0) == l2 && so.lines.get(1) == l3, "sort keeps subitems");

        d.enterWorld(wf);
        d.open(); Thread.sleep(350);
        int W = 480, H = 270, Z = 3;
        BufferedImage img = new BufferedImage(W * Z, H * Z, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics(); g.scale(Z, Z);
        G gfx = new G(g);
        Runnable draw = () -> { g.setPaint(new GradientPaint(0, 0, new Color(0x6f9fd8), 0, H, new Color(0x3f6b34))); g.fillRect(0, 0, W, H); d.renderScreen(gfx, W, H, 0, 0); };
        draw.run();
        ImageIO.write(img, "png", new File(a[1]));
        d.click(375, 43, 1); draw.run(); ImageIO.write(img, "png", new File(a[1] + ".menu.png")); d.closeMenu();

        draw.run(); gfx.fills = 0; gfx.widths = 0; d.renderScreen(gfx, W, H, 0, 0);
        System.out.println("per frame: fills=" + gfx.fills + " widthCalls=" + gfx.widths);
        // случайные клики и клавиши: ничего не должно падать
        Random r = new Random(1);
        for (int i = 0; i < 6000; i++) {
            g.setClip(0, 0, 1, 1); d.renderScreen(gfx, W, H, r.nextInt(W), r.nextInt(H));
            int x = r.nextInt(W), y = r.nextInt(H);
            switch (r.nextInt(6)) {
                case 0, 1 -> d.click(x, y, r.nextInt(2));
                case 2 -> d.key(Key.values()[r.nextInt(Key.values().length)], r.nextBoolean());
                case 3 -> d.type((char) ('a' + r.nextInt(26)));
                case 4 -> { d.drag(x, y); if (r.nextBoolean()) d.release(); }
                default -> d.scroll(x, y, r.nextBoolean() ? 1 : -1, r.nextBoolean());
            }
            if (i % 1000 == 999) { d.leaveWorld(); d.enterWorld(wf); d.open(); }
        }
        d.close();
        ok(true, "fuzz 6000 actions");
    }
}
