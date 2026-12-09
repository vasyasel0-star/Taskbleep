package dogear.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/** Набор блокнотов в одном json-файле. */
public class Shelf {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Data { List<Note> notes = new ArrayList<>(); }

    private final Path file;
    public final List<Note> notes = new ArrayList<>();
    private boolean dirty;

    public Shelf(Path file) {
        this.file = file;
        if (!Files.exists(file)) return;
        try {
            Data d = GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), Data.class);
            if (d != null && d.notes != null) {
                for (Note n : d.notes) if (n != null) { n.fix(); notes.add(n); }
            }
        } catch (Exception e) {
            // битый файл не затираем, а откладываем в сторону
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis()));
            } catch (IOException ignored) { }
            System.err.println("[Dogear] cannot read " + file + ": " + e);
        }
    }

    public void touch() { dirty = true; }

    public void save() {
        if (!dirty) return;
        try {
            Files.createDirectories(file.getParent());
            Data d = new Data();
            d.notes = notes;
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, GSON.toJson(d).getBytes(StandardCharsets.UTF_8));
            if (Files.exists(file)) {
                Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            System.err.println("[Dogear] cannot save " + file + ": " + e);
        }
    }
}
