package dev.lumen.core;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/** Общая работа с папкой config/lumen. */
public final class Files2 {
    private Files2() {}
    public static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("lumen");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static void write(Path file, Object data) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(data));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { dev.lumen.Lumen.LOG.error("Не удалось сохранить {}", file.getFileName(), e); }
    }

    public static <T> T read(Path file, Class<T> type, T def) {
        if (!Files.exists(file)) return def;
        try { T t = GSON.fromJson(Files.readString(file), type); return t == null ? def : t; }
        catch (Exception e) { dev.lumen.Lumen.LOG.error("Файл {} повреждён", file.getFileName(), e); return def; }
    }

    public static List<String> list(Path dir, String... ext) {
        try {
            Files.createDirectories(dir);
            try (Stream<Path> s = Files.list(dir)) {
                return s.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).filter(n -> has(n, ext)).sorted(String.CASE_INSENSITIVE_ORDER).toList();
            }
        } catch (IOException e) { return List.of(); }
    }

    public static boolean has(String name, String... ext) {
        String n = name.toLowerCase(Locale.ROOT);
        return Arrays.stream(ext).anyMatch(n::endsWith);
    }

    public static String copyInto(Path src, Path dir, long max) throws IOException {
        if (Files.size(src) > max) throw new IOException("файл больше " + (max >> 20) + " МБ");
        Files.createDirectories(dir);
        Path to = dir.resolve(src.getFileName().toString());
        if (!src.toAbsolutePath().normalize().equals(to.toAbsolutePath().normalize())) Files.copy(src, to, StandardCopyOption.REPLACE_EXISTING);
        return to.getFileName().toString();
    }

    public static void open(Path dir) {
        try { Files.createDirectories(dir); } catch (IOException ignored) {}
        net.minecraft.util.Util.getOperatingSystem().open(dir);
    }
}
