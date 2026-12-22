package dev.lumen.core;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Метки игрока, отдельный список на каждый сервер и мир. */
public final class Waypoints {
    private Waypoints() {}
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("lumen").resolve("waypoints.json");
    private static final Pattern NUM = Pattern.compile("[-−–]?\\d+(?:\\.\\d+)?");
    private static final String OVER = "minecraft:overworld", NETHER = "minecraft:the_nether";
    private static final int LIMIT = 30_000_000;

    public static class Point {
        public String name, dim;
        public double x, z;
        /** null = высота не указана. */
        public Double y;
        public float hue;
        public boolean shown = true, death;
    }

    private static Map<String, List<Point>> all = new HashMap<>();
    /** Метка, к которой ведёт стрелка. */
    public static Point active;

    public static String world() {
        var mc = MinecraftClient.getInstance();
        if (mc.getServer() != null) return "local:" + mc.getServer().getSaveProperties().getLevelName(); // список на мир
        var s = mc.getCurrentServerEntry();
        return s == null ? "unknown" : "server:" + s.address.toLowerCase(Locale.ROOT);
    }

    public static String dim() { return MinecraftClient.getInstance().world.getRegistryKey().getValue().toString(); }
    public static List<Point> list() { return all.computeIfAbsent(world(), k -> new ArrayList<>()); }

    /** Понимает «100 64 -200», «100, -200», «X: 100 Y: 64 Z: -200». Возвращает {x, y или NaN, z} либо null. */
    public static double[] parse(String s) {
        List<Double> n = new ArrayList<>();
        for (Matcher m = NUM.matcher(s); m.find(); ) n.add(Double.parseDouble(m.group().replaceAll("[−–]", "-")));
        double[] r = n.size() == 2 ? new double[]{n.get(0), Double.NaN, n.get(1)} : n.size() == 3 ? new double[]{n.get(0), n.get(1), n.get(2)} : null;
        return r == null || Math.abs(r[0]) > LIMIT || Math.abs(r[2]) > LIMIT ? null : r;
    }

    public static Point add(String name, double x, double y, double z) {
        Point p = new Point();
        List<Point> l = list();
        p.name = name.isBlank() ? "Метка " + (l.size() + 1) : name.trim();
        p.dim = dim();
        p.x = x; p.z = z; p.y = Double.isNaN(y) ? null : y;
        p.hue = (l.size() * .381966f + .55f) % 1;
        l.add(0, p);
        save();
        return p;
    }

    public static void remove(Point p) {
        list().remove(p);
        if (active == p) active = null;
        save();
    }

    /** Позиция в текущем измерении: Незер и обычный мир пересчитываются 1 к 8, иначе null. */
    public static Vec3d pos(Point p) {
        String d = dim();
        double k = p.dim.equals(d) ? 1 : p.dim.equals(OVER) && d.equals(NETHER) ? .125 : p.dim.equals(NETHER) && d.equals(OVER) ? 8 : 0;
        if (k == 0) return null;
        return new Vec3d(p.x * k, p.y == null || k != 1 ? MinecraftClient.getInstance().player.getEyeY() : p.y + 1, p.z * k);
    }

    public static double distance(Point p) {
        Vec3d v = pos(p);
        return v == null ? -1 : Math.hypot(v.x - MinecraftClient.getInstance().player.getX(), v.z - MinecraftClient.getInstance().player.getZ());
    }

    public static String dimName(String d) { return switch (d) { case OVER -> "Обычный мир"; case NETHER -> "Незер"; case "minecraft:the_end" -> "Край"; default -> d; }; }
    public static int color(Point p) { return Col.hsb(p.hue, .6f, 1); }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Path tmp = FILE.resolveSibling("waypoints.json.tmp");
            Files.writeString(tmp, new GsonBuilder().setPrettyPrinting().create().toJson(all));
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { dev.lumen.Lumen.LOG.error("Не удалось сохранить метки", e); }
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Map<String, List<Point>> m = new Gson().fromJson(Files.readString(FILE), new TypeToken<HashMap<String, ArrayList<Point>>>() {}.getType());
            if (m == null) return;
            m.values().removeIf(Objects::isNull);
            for (var l : m.values()) l.removeIf(p -> p == null || p.name == null || p.dim == null);
            all = m;
        } catch (Exception e) {
            dev.lumen.Lumen.LOG.error("Файл меток повреждён, сохраняю копию", e);
            try { Files.copy(FILE, FILE.resolveSibling("waypoints.broken.json"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
        }
    }
}
