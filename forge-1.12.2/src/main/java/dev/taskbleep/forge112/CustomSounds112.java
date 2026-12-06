package dev.taskbleep.forge112;

import dev.taskbleep.core.SoundChoice;
import dev.taskbleep.core.SoundFolder;
import dev.taskbleep.core.WavMp3Decoder;
import dev.taskbleep.core.WavMp3Decoder.Pcm;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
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
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.util.SoundCategory;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import paulscode.sound.SoundBuffer;
import paulscode.sound.codecs.CodecJOrbis;

public final class CustomSounds112 {
    private static final List<Integer> activeSources = new ArrayList<Integer>();
    private static final Map<String, Boolean> loading = new HashMap<String, Boolean>();
    private static final Map<String, Cached> cache = new HashMap<String, Cached>();

    private static final class Cached {
        final Pcm pcm;
        final long stamp;
        int buffer;

        Cached(Pcm pcm, long stamp) {
            this.pcm = pcm;
            this.stamp = stamp;
        }
    }

    private CustomSounds112() {}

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
                Minecraft.getMinecraft().addScheduledTask(() -> {
                    loading.remove(name);
                    if (err != null || pcm == null) {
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
            if (c.buffer == 0) c.buffer = upload(c.pcm);
            if (c.buffer == 0) return false;
            return start(c.buffer, vol);
        } catch (Throwable t) {
            if (c != null) c.buffer = 0;
            return false;
        }
    }

    private static int upload(Pcm pcm) {
        AL10.alGetError();
        int buf = AL10.alGenBuffers();
        ByteBuffer bytes = BufferUtils.createByteBuffer(pcm.data.length * 2);
        bytes.asShortBuffer().put(pcm.data);
        bytes.rewind();
        int format = pcm.channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
        AL10.alBufferData(buf, format, bytes, pcm.rate);
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            AL10.alDeleteBuffers(buf);
            return 0;
        }
        return buf;
    }

    private static boolean start(int buffer, float vol) {
        Minecraft mc = Minecraft.getMinecraft();
        float master = mc.gameSettings.getSoundLevel(SoundCategory.MASTER);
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
            String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
            Pcm pcm;
            if (n.endsWith(".mp3")) pcm = WavMp3Decoder.decodeMp3(Files.readAllBytes(file));
            else if (n.endsWith(".wav")) pcm = WavMp3Decoder.decodeWav(Files.readAllBytes(file));
            else pcm = decodeOgg(file);
            if (pcm == null || pcm.data.length == 0) return null;
            return WavMp3Decoder.limit(pcm);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Pcm decodeOgg(Path file) throws Exception {
        CodecJOrbis codec = new CodecJOrbis();
        codec.initialize(file.toUri().toURL());
        if (!codec.initialized()) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        AudioFormat fmt = null;
        while (!codec.endOfStream()) {
            SoundBuffer sb = codec.read();
            if (sb == null || sb.audioData == null) break;
            if (fmt == null) fmt = sb.audioFormat;
            out.write(sb.audioData);
            if (fmt != null && out.size() > (long) WavMp3Decoder.MAX_SECONDS * (int) fmt.getSampleRate() * fmt.getChannels() * 2) {
                break;
            }
        }
        codec.cleanup();
        if (fmt == null || out.size() == 0) return null;
        byte[] bytes = out.toByteArray();
        short[] shorts = new short[bytes.length / 2];
        ByteBuffer.wrap(bytes).order(fmt.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer().get(shorts);
        return WavMp3Decoder.fixChannels(shorts, fmt.getChannels(), (int) fmt.getSampleRate());
    }
}
