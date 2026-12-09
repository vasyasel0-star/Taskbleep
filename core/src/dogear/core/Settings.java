package dogear.core;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.*;

/** Настройки мода, общие для всех миров. */
class Settings {
    int cover;
    int theme;            // 0..Theme.COUNT-1
    boolean autoLog = true;   // автозапись мест и смертей
    int font = 100;       // процент, 80..120
    int opacity = 100;    // множитель прозрачности виджетов, 30..100
    boolean sounds = true;
    int volume = 70;      // 0..100
    boolean anim = true;
    boolean tourDone;
    private transient Path file;
    private transient boolean dirty;

    static Settings load(Path file) {
        Settings s = null;
        try {
            if (Files.exists(file)) s = new Gson().fromJson(Files.readString(file), Settings.class);
        } catch (Exception ignored) { }
        if (s == null) s = new Settings();
        s.file = file;
        s.cover = Math.floorMod(s.cover, Theme.COVERS.length);
        s.theme = Math.floorMod(s.theme, Theme.COUNT);
        s.font = Math.max(80, Math.min(120, s.font));
        s.opacity = Math.max(30, Math.min(100, s.opacity));
        s.volume = Math.max(0, Math.min(100, s.volume));
        return s;
    }

    void touch() { dirty = true; }

    void save() {
        if (!dirty) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new Gson().toJson(this));
            dirty = false;
        } catch (IOException e) {
            System.err.println("[Dogear] cannot save settings: " + e);
        }
    }
}
