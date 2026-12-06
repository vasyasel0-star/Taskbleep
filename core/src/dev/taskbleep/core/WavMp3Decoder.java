package dev.taskbleep.core;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

/** Pure-Java MP3/WAV decoder + PCM channel/length normalization (Java 8 compatible). */
public final class WavMp3Decoder {
    public static final int MAX_SECONDS = 60;

    public static final class Pcm {
        public final short[] data;
        public final int channels;
        public final int rate;

        public Pcm(short[] data, int channels, int rate) {
            this.data = data;
            this.channels = channels;
            this.rate = rate;
        }
    }

    private WavMp3Decoder() {}

    public static Pcm limit(Pcm p) {
        if (p == null) return null;
        long max = (long) MAX_SECONDS * p.rate * p.channels;
        if (p.data.length <= max) return p;
        return new Pcm(Arrays.copyOf(p.data, (int) max), p.channels, p.rate);
    }

    public static Pcm decodeMp3(byte[] raw) throws Exception {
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

    public static Pcm decodeWav(byte[] raw) {
        ByteBuffer b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        if (raw.length < 12 || b.getInt(0) != 0x46464952 || b.getInt(8) != 0x45564157) return null;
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
                if (fmt == 0xFFFE && size >= 26) fmt = b.getShort(body + 24) & 0xFFFF;
            } else if (id == 0x61746164) { // "data"
                int end = (size < 0 || body + (long) size > raw.length) ? raw.length : body + size;
                if (channels < 1 || (fmt != 1 && fmt != 3) || bits < 8) return null;
                int bytes = bits / 8;
                if (bytes <= 0) return null;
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

    public static Pcm fixChannels(short[] data, int channels, int rate) {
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
