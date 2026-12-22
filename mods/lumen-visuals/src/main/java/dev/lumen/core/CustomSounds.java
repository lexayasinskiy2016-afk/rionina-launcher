package dev.lumen.core;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.*;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;

/** Звуки игрока из config/lumen/sounds: ogg, mp3, wav. Декодируются один раз в фоне. */
public final class CustomSounds {
    private CustomSounds() {}
    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("lumen").resolve("sounds");
    private static final int MAX_SECONDS = 10, MAX_VOICES = 4;
    private static final long MAX_FILE = 30L << 20;

    public record Pcm(byte[] data, AudioFormat format) {}

    private static final Map<String, CompletableFuture<Pcm>> CACHE = new ConcurrentHashMap<>();
    private static final Deque<SoundInstance> PLAYING = new ArrayDeque<>();
    private static List<String> files = List.of();

    public static boolean supported(String n) {
        n = n.toLowerCase(Locale.ROOT);
        return n.endsWith(".ogg") || n.endsWith(".mp3") || n.endsWith(".wav");
    }

    /** Перечитывает папку; изменённые файлы загрузятся заново. */
    public static List<String> rescan() {
        try {
            Files.createDirectories(DIR);
            try (Stream<Path> s = Files.list(DIR)) {
                files = s.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).filter(CustomSounds::supported).sorted(String.CASE_INSENSITIVE_ORDER).toList();
            }
        } catch (IOException e) { dev.lumen.Lumen.LOG.warn("Папка звуков недоступна", e); }
        CACHE.clear();
        return files;
    }

    public static List<String> files() { return files; }

    /** Копирует перетащенный файл в папку звуков, возвращает имя. */
    public static String add(Path src) throws IOException {
        String n = src.getFileName().toString();
        if (!supported(n)) throw new IOException("нужен файл .mp3, .ogg или .wav");
        if (Files.size(src) > MAX_FILE) throw new IOException("файл больше 30 МБ");
        Files.createDirectories(DIR);
        Path to = DIR.resolve(n);
        if (!src.toAbsolutePath().normalize().equals(to.toAbsolutePath().normalize())) Files.copy(src, to, StandardCopyOption.REPLACE_EXISTING);
        rescan();
        return n;
    }

    public static CompletableFuture<Pcm> get(String name) {
        return CACHE.computeIfAbsent(name, n -> CompletableFuture.supplyAsync(() -> {
            try {
                Path p = DIR.resolve(n).normalize();
                if (!p.startsWith(DIR)) throw new IOException("неверное имя файла");
                return decode(p);
            } catch (Throwable e) { throw new CompletionException(e); }
        }));
    }

    /** Состояние файла для меню. */
    public static String status(String name) {
        if (name.isEmpty()) return "";
        var f = get(name);
        return f.isCompletedExceptionally() ? "не читается" : f.isDone() ? "" : "загрузка…";
    }

    public static void play(String name, float pitch, float volume) {
        if (name.isEmpty()) return;
        get(name).thenAccept(pcm -> MinecraftClient.getInstance().execute(() -> {
            var sm = MinecraftClient.getInstance().getSoundManager();
            PLAYING.removeIf(s -> !sm.isPlaying(s));
            while (PLAYING.size() >= MAX_VOICES) sm.stop(PLAYING.poll());
            SoundInstance s = new Instance(pcm, pitch, volume);
            PLAYING.add(s);
            sm.play(s);
        })).exceptionally(e -> null); // причина уже показана в меню через status()
    }

    public static Pcm decode(Path p) throws Exception { return decode(p, MAX_SECONDS); }
    public static Pcm decode(Path p, int sec) throws Exception {
        if (Files.size(p) > MAX_FILE) throw new IOException("файл больше 30 МБ");
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        Pcm r = n.endsWith(".mp3") ? mp3(p, sec) : n.endsWith(".wav") ? wav(Files.readAllBytes(p), sec) : ogg(p, sec);
        if (r.data.length == 0) throw new IOException("пустой звук");
        return r;
    }

    private static int limit(AudioFormat f, int sec) { return (int) f.getSampleRate() * f.getChannels() * 2 * sec; }
    private static AudioFormat format(int rate, int ch) throws IOException {
        if (ch < 1 || ch > 2 || rate < 4000 || rate > 192000) throw new IOException("неподдерживаемый формат");
        return new AudioFormat(rate, 16, ch, true, false);
    }

    private static Pcm ogg(Path p, int sec) throws IOException {
        try (OggAudioStream s = new OggAudioStream(new BufferedInputStream(Files.newInputStream(p)))) {
            AudioFormat f = s.getFormat();
            var out = new ByteArrayOutputStream();
            boolean more = true;
            while (more && out.size() < limit(f, sec)) more = s.read(v -> sample(out, v));
            return new Pcm(out.toByteArray(), format((int) f.getSampleRate(), f.getChannels()));
        }
    }

    private static Pcm mp3(Path p, int sec) throws Exception {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(p))) {
            var bits = new javazoom.jl.decoder.Bitstream(in);
            var dec = new javazoom.jl.decoder.Decoder();
            var out = new ByteArrayOutputStream();
            AudioFormat f = null;
            for (javazoom.jl.decoder.Header h; (f == null || out.size() < limit(f, sec)) && (h = bits.readFrame()) != null; bits.closeFrame()) {
                var b = (javazoom.jl.decoder.SampleBuffer) dec.decodeFrame(h, bits);
                if (f == null) f = format(b.getSampleFrequency(), b.getChannelCount());
                short[] d = b.getBuffer();
                for (int i = 0; i < b.getBufferLength(); i++) { out.write(d[i]); out.write(d[i] >> 8); }
            }
            if (f == null) throw new IOException("в файле нет звука");
            return new Pcm(out.toByteArray(), f);
        }
    }

    private static Pcm wav(byte[] a, int sec) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);
        if (a.length < 44 || b.getInt(0) != 0x46464952 || b.getInt(8) != 0x45564157) throw new IOException("это не WAV");
        int type = 0, ch = 0, rate = 0, depth = 0;
        for (int at = 12; at + 8 <= a.length; ) {
            int id = b.getInt(at), len = b.getInt(at + 4), body = at + 8;
            if (len < 0 || len > a.length - body) len = a.length - body;
            if (id == 0x20746d66 && len >= 16) {
                type = b.getShort(body) & 0xFFFF; ch = b.getShort(body + 2); rate = b.getInt(body + 4); depth = b.getShort(body + 14);
                if (type == 0xFFFE && len >= 26) type = b.getShort(body + 24) & 0xFFFF;
            } else if (id == 0x61746164) {
                AudioFormat f = format(rate, ch);
                int sz = depth / 8;
                if (!(type == 1 && sz >= 1 && sz <= 4 || type == 3 && sz == 4)) throw new IOException("неподдерживаемый WAV");
                var out = new ByteArrayOutputStream();
                for (int i = body; i + sz <= body + len && out.size() < limit(f, sec); i += sz) {
                    if (type == 3) sample(out, b.getFloat(i));
                    else {
                        int v = sz == 1 ? (a[i] & 255) - 128 << 8 : b.getShort(i + sz - 2);
                        out.write(v); out.write(v >> 8);
                    }
                }
                return new Pcm(out.toByteArray(), f);
            }
            at = body + len + (len & 1);
        }
        throw new IOException("в файле нет звука");
    }

    private static void sample(ByteArrayOutputStream out, float v) {
        int s = Math.round(Math.max(-1, Math.min(1, v)) * 32767);
        out.write(s); out.write(s >> 8);
    }

    private static class Instance extends AbstractSoundInstance {
        private final Pcm pcm;
        Instance(Pcm pcm, float pitch, float volume) {
            super(Identifier.of("lumen", "custom"), SoundCategory.MASTER, SoundInstance.createRandom());
            this.pcm = pcm; this.pitch = pitch; this.volume = volume;
            relative = true;
            attenuationType = AttenuationType.NONE;
        }
        @Override public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader, Identifier id, boolean repeat) {
            return CompletableFuture.completedFuture(new AudioStream() {
                private int at;
                @Override public AudioFormat getFormat() { return pcm.format; }
                @Override public ByteBuffer read(int size) {
                    int n = Math.min(size - size % pcm.format.getFrameSize(), pcm.data.length - at);
                    if (n <= 0) return null;
                    ByteBuffer b = BufferUtils.createByteBuffer(n).put(pcm.data, at, n).flip();
                    at += n;
                    return b;
                }
                @Override public void close() {}
            });
        }
    }
}
