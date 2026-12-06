package dev.taskbleep.mc;

import dev.taskbleep.core.AlertConfig;
import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.core.SoundFolder;
import dev.taskbleep.core.WavMp3Decoder;
import dev.taskbleep.core.WavMp3Decoder.Pcm;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Custom alert sounds from &lt;game dir&gt;/taskbleep/ (ogg, mp3, wav) via LWJGL3 OpenAL.
 * Shared across MC 1.16.5 .. 26.3.
 */
public final class CustomSounds {
    private static final List<Integer> activeSources = new ArrayList<Integer>();
    private static final Map<String, Boolean> loading = new HashMap<String, Boolean>();
    private static final Map<String, Cached> cache = new HashMap<String, Cached>();
    private static long lastContext;

    private static final class Cached {
        final Pcm pcm;
        final long stamp;
        int buffer;

        Cached(Pcm pcm, long stamp) {
            this.pcm = pcm;
            this.stamp = stamp;
        }
    }

    private CustomSounds() {}

    public static void preload(String requested, Consumer<String> onError, Consumer<SoundChoice> fallbackPlay) {
        String name = SoundFolder.resolve(requested);
        if (name == null) return;
        Path file = SoundFolder.dir().resolve(name);
        long stamp = stampOf(file);
        Cached c = cache.get(name);
        if ((c != null && c.stamp == stamp) || loading.containsKey(name)) return;
        decodeAsync(name, file, stamp, null, onError, fallbackPlay);
    }

    public static boolean play(String requested, int volumePercent, Consumer<String> onError, Consumer<SoundChoice> fallbackPlay) {
        String name = SoundFolder.resolve(requested);
        if (name == null) return false;
        final float vol = volumePercent / 100f;
        if (vol <= 0f) return true;

        Path file = SoundFolder.dir().resolve(name);
        long stamp = stampOf(file);
        if (stamp < 0) return false;

        Cached c = cache.get(name);
        if (c == null || c.stamp != stamp) {
            if (!loading.containsKey(name)) {
                decodeAsync(name, file, stamp, () -> {
                    if (!playCached(name, vol)) fallbackPlay.accept(SoundChoice.BELL);
                }, onError, fallbackPlay);
            }
            return true;
        }
        return playCached(name, vol);
    }

    private static long stampOf(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return -1L;
        }
    }

    private static void decodeAsync(
            final String name,
            final Path file,
            final long stamp,
            final Runnable then,
            final Consumer<String> onError,
            final Consumer<SoundChoice> fallbackPlay) {
        loading.put(name, Boolean.TRUE);
        CompletableFuture.supplyAsync(() -> decode(file)).whenComplete((pcm, err) ->
                Minecraft.getInstance().execute(() -> {
                    loading.remove(name);
                    if (err != null || pcm == null) {
                        System.err.println("[Taskbleep] Could not decode " + name + (err != null ? ": " + err : ""));
                        if (onError != null) onError.accept(name);
                        if (then != null && fallbackPlay != null) fallbackPlay.accept(SoundChoice.BELL);
                        return;
                    }
                    Cached old = cache.put(name, new Cached(pcm, stamp));
                    freeBuffer(old);
                    if (then != null) then.run();
                }));
    }

    private static void freeBuffer(Cached c) {
        if (c != null && c.buffer != 0) {
            try {
                AL10.alDeleteBuffers(c.buffer);
            } catch (Throwable ignored) {
            }
            c.buffer = 0;
        }
    }

    private static boolean playCached(String name, float vol) {
        Cached c = cache.get(name);
        if (c == null) return false;
        try {
            long ctx = ALC10.alcGetCurrentContext();
            if (ctx != lastContext) {
                lastContext = ctx;
                activeSources.clear();
                for (Cached x : cache.values()) x.buffer = 0;
            }
            if (c.buffer == 0) c.buffer = upload(c.pcm);
            if (c.buffer == 0) return false;
            return start(c.buffer, vol);
        } catch (Throwable t) {
            System.err.println("[Taskbleep] OpenAL playback failed for " + name + ": " + t);
            return false;
        }
    }

    private static int upload(Pcm pcm) {
        AL10.alGetError();
        int buf = AL10.alGenBuffers();
        ByteBuffer bytes = BufferUtils.createByteBuffer(pcm.data.length * 2).order(ByteOrder.nativeOrder());
        bytes.asShortBuffer().put(pcm.data);
        int format = pcm.channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
        AL10.alBufferData(buf, format, bytes, pcm.rate);
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            AL10.alDeleteBuffers(buf);
            return 0;
        }
        return buf;
    }

    private static boolean start(int buffer, float vol) {
        Minecraft mc = Minecraft.getInstance();
        float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
        float gain = Math.min(1f, vol * master);
        if (gain <= 0f) return true;
        AL10.alGetError();
        int src = AL10.alGenSources();
        if (AL10.alGetError() != AL10.AL_NO_ERROR) return false;
        AL10.alSourcei(src, AL10.AL_BUFFER, buffer);
        AL10.alSourcef(src, AL10.AL_GAIN, gain);
        AL10.alSourcei(src, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSource3f(src, AL10.AL_POSITION, 0f, 0f, 0f);
        AL10.alSourcePlay(src);
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            AL10.alDeleteSources(src);
            return false;
        }
        activeSources.add(src);
        return true;
    }

    public static void tick() {
        if (activeSources.isEmpty()) return;
        try {
            Iterator<Integer> it = activeSources.iterator();
            while (it.hasNext()) {
                int src = it.next();
                if (AL10.alGetSourcei(src, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                    AL10.alDeleteSources(src);
                    it.remove();
                }
            }
        } catch (Throwable t) {
            activeSources.clear();
        }
    }

    private static Pcm decode(Path file) {
        try {
            byte[] raw = Files.readAllBytes(file);
            String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
            Pcm pcm;
            if (n.endsWith(".mp3")) pcm = WavMp3Decoder.decodeMp3(raw);
            else if (n.endsWith(".wav")) pcm = WavMp3Decoder.decodeWav(raw);
            else pcm = decodeOgg(raw);
            if (pcm == null || pcm.data.length == 0) return null;
            return WavMp3Decoder.limit(pcm);
        } catch (Throwable t) {
            System.err.println("[Taskbleep] decode error: " + t);
            return null;
        }
    }

    private static Pcm decodeOgg(byte[] raw) {
        ByteBuffer mem = MemoryUtil.memAlloc(raw.length);
        try {
            mem.put(raw).flip();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer ch = stack.mallocInt(1);
                IntBuffer rate = stack.mallocInt(1);
                ShortBuffer out = STBVorbis.stb_vorbis_decode_memory(mem, ch, rate);
                if (out == null) return null;
                try {
                    short[] data = new short[out.remaining()];
                    out.get(data);
                    return WavMp3Decoder.fixChannels(data, ch.get(0), rate.get(0));
                } finally {
                    MemoryUtil.memFree(out);
                }
            }
        } finally {
            MemoryUtil.memFree(mem);
        }
    }
}
