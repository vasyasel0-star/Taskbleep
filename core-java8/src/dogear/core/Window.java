package dogear.core;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Положение и размер книжки, общие для всех миров. */
class Window {
    int x = 10000, y = 20, w = 230, h = 160;
    float scale = 0.85f;
    boolean hideList;
    private transient Path file;
    private transient boolean dirty;

    static Window load(Path file) {
        Window win = null;
        try {
            if (Files.exists(file)) win = new Gson().fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), Window.class);
        } catch (Exception ignored) { }
        if (win == null) win = new Window();
        win.file = file;
        return win;
    }

    /** Не даёт окну уехать за экран. */
    void fit(int sw, int sh) {
        scale = Math.max(0.5f, Math.min(1.5f, scale));
        w = Math.max(170, Math.min(w, Math.max(170, (int) (sw / scale) - 18)));
        h = Math.max(90, Math.min(h, Math.max(90, (int) (sh / scale) - 28)));
        int m = Math.round(8 * scale), tail = Math.round(18 * scale);
        x = Math.max(m, Math.min(x, sw - Math.round(w * scale) - m));
        y = Math.max(m, Math.min(y, sh - Math.round(h * scale) - tail));
    }

    void touch() { dirty = true; }

    void save() {
        if (!dirty) return;
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, new Gson().toJson(this).getBytes(StandardCharsets.UTF_8));
            dirty = false;
        } catch (IOException e) {
            System.err.println("[Dogear] cannot save window: " + e);
        }
    }
}
