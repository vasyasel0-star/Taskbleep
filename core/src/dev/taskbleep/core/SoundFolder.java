package dev.taskbleep.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class SoundFolder {
    private static volatile Path dirPath;
    private static volatile List<String> names = Collections.emptyList();

    private SoundFolder() {}

    public static void init(Path gameDir) {
        dirPath = gameDir.resolve(TaskbleepCore.MOD_ID);
        ensureFolder();
    }

    public static Path dir() {
        return dirPath;
    }

    public static List<String> names() {
        return names;
    }

    public static void ensureFolder() {
        if (dirPath == null) return;
        try {
            Files.createDirectories(dirPath);
            String readme = "Taskbleep custom sounds\n"
                    + "=======================\n\n"
                    + "Put your sound files into this folder.\n"
                    + "Supported formats: .ogg, .mp3, .wav\n"
                    + "(others, e.g. .flac or .m4a, are not supported - convert them first).\n\n"
                    + "Then, in game:\n"
                    + "  Mods -> Taskbleep -> Config -> Sound tab (or /taskbleep config)\n"
                    + "  1. press \"Rescan folder\" (no game restart needed)\n"
                    + "  2. set  Sound type = Custom file\n"
                    + "  3. pick your file in the \"File\" button\n\n"
                    + "Notes:\n"
                    + "  - files longer than 60 seconds are cut to 60 seconds\n"
                    + "  - volume follows the Taskbleep volume slider and the game's master volume\n"
                    + "  - if a file is broken, the bell sound plays instead and a chat message is shown\n";
            Files.write(dirPath.resolve("README.txt"), readme.getBytes(StandardCharsets.UTF_8));
            deleteRecursive(dirPath.resolve("_generated"));
        } catch (IOException ignored) {
        }
        rescan();
    }

    private static void deleteRecursive(Path p) throws IOException {
        if (!Files.exists(p)) return;
        try (Stream<Path> s = Files.walk(p)) {
            List<Path> list = new ArrayList<Path>();
            s.sorted(Comparator.reverseOrder()).forEach(list::add);
            for (Path x : list) {
                Files.deleteIfExists(x);
            }
        }
    }

    private static boolean supported(String fn) {
        String l = fn.toLowerCase(Locale.ROOT);
        return l.endsWith(".ogg") || l.endsWith(".mp3") || l.endsWith(".wav");
    }

    public static void rescan() {
        if (dirPath == null) return;
        List<String> found = new ArrayList<String>();
        try (Stream<Path> files = Files.list(dirPath)) {
            files.forEach(f -> {
                String fn = f.getFileName().toString();
                if (Files.isRegularFile(f) && supported(fn)) found.add(fn);
            });
        } catch (IOException ignored) {
        }
        Collections.sort(found, String.CASE_INSENSITIVE_ORDER);
        names = Collections.unmodifiableList(found);
    }

    public static String resolve(String requested) {
        if (requested != null && !requested.isEmpty() && names.contains(requested)) return requested;
        rescan();
        if (requested != null && !requested.isEmpty() && names.contains(requested)) return requested;
        return names.isEmpty() ? null : names.get(0);
    }
}
