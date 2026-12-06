package dev.taskbleep;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.resource.PathPackResources;

/**
 * Custom alert sounds. The player drops .ogg files into  &lt;game dir&gt;/taskbleep/ .
 * Minecraft can only play sounds that live in a resource pack, so on every resource reload
 * (startup, F3+T) the files are mirrored into a generated pack (taskbleep/_generated) that is
 * always enabled and contains a sounds.json entry per file.
 */
public final class CustomSounds {
    private static final String PACK_ID = "taskbleep_custom_sounds";
    private static final Gson GSON = new Gson();

    private static volatile List<String> names = Collections.emptyList();

    private CustomSounds() {}

    public static Path dir() {
        return FMLPaths.GAMEDIR.get().resolve(Taskbleep.MOD_ID);
    }

    private static Path packRoot() {
        return dir().resolve("_generated");
    }

    /** Sanitized names (without .ogg) of the files found at the last sync. */
    public static List<String> names() {
        return names;
    }

    /** Creates the folder (so it exists as soon as the game starts). */
    public static void ensureFolder() {
        try {
            Files.createDirectories(dir());
            Path readme = dir().resolve("README.txt");
            if (!Files.exists(readme)) {
                Files.writeString(readme,
                        "Taskbleep custom sounds\n"
                                + "-----------------------\n"
                                + "Put your .ogg (Ogg Vorbis) files in this folder.\n"
                                + "Then press F3+T in game (or use the \"Reload sounds\" button in the Taskbleep settings)\n"
                                + "and pick  Sound = Custom file  in  Mods -> Taskbleep -> Config -> Sound.\n"
                                + "File names are lowercased; spaces and odd characters become '_'.\n"
                                + "Only .ogg works - convert mp3/wav to ogg first.\n",
                        StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {
            // not fatal
        }
    }

    public static void onAddPackFinders(AddPackFindersEvent e) {
        if (e.getPackType() != PackType.CLIENT_RESOURCES) return;
        e.addRepositorySource(consumer -> {
            sync();
            Pack pack = Pack.readMetaAndCreate(PACK_ID, Component.literal("Taskbleep custom sounds"), true,
                    id -> new PathPackResources(id, true, packRoot()),
                    PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack != null) consumer.accept(pack);
        });
    }

    /** Mirrors taskbleep/*.ogg into the generated pack and rewrites sounds.json. */
    private static synchronized void sync() {
        ensureFolder();
        try {
            Path root = packRoot();
            Path soundDir = root.resolve("assets").resolve(Taskbleep.MOD_ID).resolve("sounds").resolve("custom");
            Files.createDirectories(soundDir);

            List<String> found = new ArrayList<>();
            try (Stream<Path> files = Files.list(dir())) {
                for (Path f : (Iterable<Path>) files::iterator) {
                    String fn = f.getFileName().toString();
                    if (!Files.isRegularFile(f) || !fn.toLowerCase(Locale.ROOT).endsWith(".ogg")) continue;
                    String name = sanitize(fn.substring(0, fn.length() - 4));
                    if (name.isEmpty() || found.contains(name)) continue;
                    found.add(name);
                    Path target = soundDir.resolve(name + ".ogg");
                    if (!Files.exists(target) || Files.size(target) != Files.size(f)
                            || Files.getLastModifiedTime(f).compareTo(Files.getLastModifiedTime(target)) > 0) {
                        Files.copy(f, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            Collections.sort(found);

            // remove files that were deleted from the source folder
            try (Stream<Path> old = Files.list(soundDir)) {
                for (Path f : (Iterable<Path>) old::iterator) {
                    String fn = f.getFileName().toString();
                    if (!found.contains(fn.endsWith(".ogg") ? fn.substring(0, fn.length() - 4) : fn)) {
                        Files.deleteIfExists(f);
                    }
                }
            }

            JsonObject json = new JsonObject();
            for (String n : found) {
                JsonObject ev = new JsonObject();
                JsonArray arr = new JsonArray();
                JsonObject snd = new JsonObject();
                snd.addProperty("name", Taskbleep.MOD_ID + ":custom/" + n);
                snd.addProperty("stream", false);
                arr.add(snd);
                ev.add("sounds", arr);
                json.add("custom/" + n, ev);
            }
            Files.writeString(root.resolve("assets").resolve(Taskbleep.MOD_ID).resolve("sounds.json"),
                    GSON.toJson(json), StandardCharsets.UTF_8);

            Files.writeString(root.resolve("pack.mcmeta"),
                    "{\"pack\":{\"pack_format\":15,\"description\":\"Taskbleep custom sounds\"}}",
                    StandardCharsets.UTF_8);

            names = Collections.unmodifiableList(found);
        } catch (IOException ex) {
            names = Collections.emptyList();
        }
    }

    private static String sanitize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
    }

    /** The sound event for a custom file, or null when no file is selected / known. */
    public static SoundEvent event(String name) {
        if (name == null || name.isEmpty() || !names.contains(name)) return null;
        return SoundEvent.createVariableRangeEvent(new ResourceLocation(Taskbleep.MOD_ID, "custom/" + name));
    }
}
