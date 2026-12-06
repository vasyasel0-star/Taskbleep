package dev.taskbleep;

import com.mojang.logging.LogUtils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

/**
 * Custom alert sounds from  &lt;game dir&gt;/taskbleep/  (ogg, mp3, wav).
 * The files are decoded by the mod itself and played straight through OpenAL, so no resource pack,
 * no sounds.json and no resource reload is needed.
 */
public final class CustomSounds {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_SECONDS = 60;

    private static volatile List<String> names = Collections.emptyList();

    /** Decoded + uploaded buffers by file name. Touched only on the client thread. */
    private static final Map<String, Loaded> loaded = new HashMap<>();
    private static final List<Integer> activeSources = new ArrayList<>();
    private static final Map<String, Boolean> loading = new HashMap<>();

    private record Loaded(int buffer, long stamp) {}

    private record Pcm(short[] data, int channels, int rate) {}

    private CustomSounds() {}

    public static Path dir() {
        return FMLPaths.GAMEDIR.get().resolve(Taskbleep.MOD_ID);
    }

    public static List<String> names() {
        return names;
    }

    /** Creates the folder, writes a README, removes the old generated pack folder, rescans. */
    public static void ensureFolder() {
        try {
            Files.createDirectories(dir());
            Path readme = dir().resolve("README.txt");
            if (!Files.exists(readme)) {
                Files.writeString(readme,
                        "Taskbleep custom sounds\n"
                                + "-----------------------\n"
                                + "Put your sound files here: .ogg, .mp3 or .wav\n"
                                + "Then open Mods -> Taskbleep -> Config -> Sound, press \"Rescan folder\",\n"
                                + "set Sound = Custom file and pick the file.\n",
                        StandardCharsets.UTF_8);
            }
            deleteRecursive(dir().resolve("_generated")); // leftover from version 1.1.0 test builds
        } catch (IOException ignored) {
            // not fatal
        }
        rescan();
    }

    private static void deleteRecursive(Path p) throws IOException {
        if (!Files.exists(p)) return;
        try (Stream<Path> s = Files.walk(p)) {
            for (Path x : (Iterable<Path>) s.sorted(Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(x);
            }
        }
    }

    private static boolean supported(String fn) {
        String l = fn.toLowerCase(Locale.ROOT);
        return l.endsWith(".ogg") || l.endsWith(".mp3") || l.endsWith(".wav");
    }

    /** Re-reads the folder. Cheap, safe to call from the GUI. */
    public static void rescan() {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir())) {
            for (Path f : (Iterable<Path>) files::iterator) {
                String fn = f.getFileName().toString();
                if (Files.isRegularFile(f) && supported(fn)) found.add(fn);
            }
        } catch (IOException ignored) {
            // folder missing
        }
        Collections.sort(found, String.CASE_INSENSITIVE_ORDER);
        names = Collections.unmodifiableList(found);
    }

    // ------------------------------------------------------------------ playback

    /** Plays the file. Returns false when it is not available (caller falls back to a vanilla sound). */
    public static boolean play(String name, int volumePercent) {
        if (name == null || name.isEmpty() || !names.contains(name)) return false;
        float vol = volumePercent / 100f;
        if (vol <= 0f) return true;
        Path file = dir().resolve(name);
        long stamp;
        try {
            stamp = Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return false;
        }

        Loaded l = loaded.get(name);
        if (l != null && l.stamp() == stamp) {
            start(l.buffer(), vol);
            return true;
        }
        if (l != null) {
            AL10.alDeleteBuffers(l.buffer());
            loaded.remove(name);
        }
        if (loading.containsKey(name)) return true;
        loading.put(name, Boolean.TRUE);
        final long st = stamp;
        // Decode off-thread (mp3 can take a moment), upload + play on the client thread.
        CompletableFuture.supplyAsync(() -> decode(file)).whenComplete((pcm, err) ->
                Minecraft.getInstance().execute(() -> {
                    loading.remove(name);
                    if (err != null || pcm == null) {
                        LOGGER.warn("[Taskbleep] Could not decode {}", name, err);
                        AlertHandler.INSTANCE.chat(net.minecraft.network.chat.Component
                                .translatable("msg.taskbleep.decode_failed", name));
                        AlertHandler.playSound(SoundChoice.BELL, volumePercent);
                        return;
                    }
                    try {
                        int buf = upload(pcm);
                        loaded.put(name, new Loaded(buf, st));
                        start(buf, vol);
                    } catch (Throwable t) {
                        LOGGER.warn("[Taskbleep] OpenAL playback failed for {}", name, t);
                    }
                }));
        return true;
    }

    private static int upload(Pcm pcm) {
        int buf = AL10.alGenBuffers();
        ByteBuffer bytes = BufferUtils.createByteBuffer(pcm.data().length * 2).order(ByteOrder.nativeOrder());
        bytes.asShortBuffer().put(pcm.data());
        int format = pcm.channels() == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
        AL10.alBufferData(buf, format, bytes, pcm.rate());
        return buf;
    }

    private static void start(int buffer, float vol) {
        Minecraft mc = Minecraft.getInstance();
        float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
        float gain = Math.min(1f, vol * master);
        if (gain <= 0f) return;
        int src = AL10.alGenSources();
        if (AL10.alGetError() != AL10.AL_NO_ERROR) return;
        AL10.alSourcei(src, AL10.AL_BUFFER, buffer);
        AL10.alSourcef(src, AL10.AL_GAIN, gain);
        AL10.alSourcei(src, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSource3f(src, AL10.AL_POSITION, 0f, 0f, 0f);
        AL10.alSourcePlay(src);
        activeSources.add(src);
    }

    /** Called every client tick: frees finished sources. */
    public static void tick() {
        if (activeSources.isEmpty()) return;
        Iterator<Integer> it = activeSources.iterator();
        while (it.hasNext()) {
            int src = it.next();
            if (AL10.alGetSourcei(src, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                AL10.alDeleteSources(src);
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------ decoding (any thread)

    private static Pcm decode(Path file) {
        try {
            byte[] raw = Files.readAllBytes(file);
            String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
            Pcm pcm;
            if (n.endsWith(".mp3")) pcm = decodeMp3(raw);
            else if (n.endsWith(".wav")) pcm = decodeWav(raw);
            else pcm = decodeOgg(raw);
            if (pcm == null || pcm.data().length == 0) return null;
            return limit(pcm);
        } catch (Throwable t) {
            LOGGER.warn("[Taskbleep] decode error", t);
            return null;
        }
    }

    private static Pcm limit(Pcm p) {
        long max = (long) MAX_SECONDS * p.rate() * p.channels();
        if (p.data().length <= max) return p;
        return new Pcm(Arrays.copyOf(p.data(), (int) max), p.channels(), p.rate());
    }

    private static Pcm decodeOgg(byte[] raw) {
        ByteBuffer mem = MemoryUtil.memAlloc(raw.length);
        try {
            mem.put(raw).flip();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                java.nio.IntBuffer ch = stack.mallocInt(1);
                java.nio.IntBuffer rate = stack.mallocInt(1);
                java.nio.ShortBuffer out = STBVorbis.stb_vorbis_decode_memory(mem, ch, rate);
                if (out == null) return null;
                try {
                    short[] data = new short[out.remaining()];
                    out.get(data);
                    return fixChannels(data, ch.get(0), rate.get(0));
                } finally {
                    MemoryUtil.memFree(out);
                }
            }
        } finally {
            MemoryUtil.memFree(mem);
        }
    }

    private static Pcm decodeMp3(byte[] raw) throws Exception {
        Bitstream bs = new Bitstream(new ByteArrayInputStream(raw));
        Decoder dec = new Decoder();
        short[] all = new short[1 << 16];
        int len = 0;
        int channels = 2;
        int rate = 44100;
        try {
            Header h;
            while ((h = bs.readFrame()) != null) {
                SampleBuffer sb = (SampleBuffer) dec.decodeFrame(h, bs);
                channels = sb.getChannelCount();
                rate = sb.getSampleFrequency();
                int n = sb.getBufferLength();
                if (len + n > all.length) all = Arrays.copyOf(all, Math.max(all.length * 2, len + n));
                System.arraycopy(sb.getBuffer(), 0, all, len, n);
                len += n;
                bs.closeFrame();
                if (len > (long) MAX_SECONDS * rate * channels) break;
            }
        } finally {
            bs.close();
        }
        return fixChannels(Arrays.copyOf(all, len), channels, rate);
    }

    /** Minimal RIFF/WAVE reader: PCM 8/16/24/32-bit and 32-bit float. */
    private static Pcm decodeWav(byte[] raw) {
        ByteBuffer b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        if (raw.length < 12 || b.getInt(0) != 0x46464952 || b.getInt(8) != 0x45564157) return null; // RIFF....WAVE
        int pos = 12;
        int fmt = 0, channels = 0, rate = 0, bits = 0;
        while (pos + 8 <= raw.length) {
            int id = b.getInt(pos);
            int size = b.getInt(pos + 4);
            int body = pos + 8;
            if (id == 0x20746d66) { // "fmt "
                fmt = b.getShort(body) & 0xFFFF;
                channels = b.getShort(body + 2);
                rate = b.getInt(body + 4);
                bits = b.getShort(body + 14);
                if (fmt == 0xFFFE && size >= 26) fmt = b.getShort(body + 24) & 0xFFFF; // extensible sub-format
            } else if (id == 0x61746164) { // "data"
                int end = (size < 0 || body + (long) size > raw.length) ? raw.length : body + size;
                if (channels < 1 || (fmt != 1 && fmt != 3)) return null;
                int bytes = bits / 8;
                int count = (end - body) / bytes;
                short[] out = new short[count];
                for (int i = 0; i < count; i++) {
                    int o = body + i * bytes;
                    int v;
                    if (fmt == 3 && bits == 32) v = clamp(Math.round(b.getFloat(o) * 32767f));
                    else if (bits == 8) v = ((raw[o] & 0xFF) - 128) << 8;
                    else if (bits == 16) v = b.getShort(o);
                    else if (bits == 24) v = ((raw[o + 2] << 16) | ((raw[o + 1] & 0xFF) << 8) | (raw[o] & 0xFF)) >> 8;
                    else if (bits == 32) v = b.getInt(o) >> 16;
                    else return null;
                    out[i] = (short) v;
                }
                return fixChannels(out, channels, rate);
            }
            pos = body + size + (size & 1);
            if (size < 0) break;
        }
        return null;
    }

    private static int clamp(int v) {
        return Math.max(-32768, Math.min(32767, v));
    }

    /** OpenAL buffers here are mono or stereo: keep the first two channels of anything wider. */
    private static Pcm fixChannels(short[] data, int channels, int rate) {
        if (channels <= 2) return new Pcm(data, Math.max(1, channels), rate);
        int frames = data.length / channels;
        short[] out = new short[frames * 2];
        for (int i = 0; i < frames; i++) {
            out[i * 2] = data[i * channels];
            out[i * 2 + 1] = data[i * channels + 1];
        }
        return new Pcm(out, 2, rate);
    }
}
