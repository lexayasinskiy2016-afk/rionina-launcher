package dev.lumen.core;

import com.google.gson.reflect.TypeToken;
import dev.lumen.modules.Modules;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.*;
import net.minecraft.util.math.BlockPos;

/** Запоминает содержимое сундуков, которые игрок открыл сам. Ничего не запрашивает у сервера. */
public final class ChestMemory {
    private ChestMemory() {}
    private static final Path FILE = Files2.ROOT.resolve("chests.json");
    private static final int LIMIT = 1000;

    public static class Entry { public String id, name; public int count; }
    public static class Chest {
        public String dim, title;
        public int x, y, z;
        public long time;
        public boolean ender;
        public List<Entry> items = new ArrayList<>();
        BlockPos pos() { return new BlockPos(x, y, z); }
    }
    public record Hit(Chest chest, String name, int count) {}
    static class Store { Map<String, List<Chest>> worlds = new HashMap<>(); }

    private static Store all = new Store();
    private static BlockPos used;
    private static long usedAt;
    private static ScreenHandler handler;
    private static Chest current;

    public static void load() {
        all = Files2.read(FILE, Store.class, new Store());
        if (all.worlds == null) all.worlds = new HashMap<>();
        all.worlds.values().removeIf(Objects::isNull);
        for (var l : all.worlds.values()) { l.removeIf(c -> c == null || c.dim == null || c.items == null); for (Chest c : l) c.items.removeIf(i -> i == null || i.id == null || i.name == null); }
    }
    private static void save() { Files2.write(FILE, all); }
    public static List<Chest> list() { return all.worlds.computeIfAbsent(Waypoints.world(), k -> new ArrayList<>()); }

    private static boolean container(BlockState s) {
        Block b = s.getBlock();
        return b instanceof ChestBlock || b instanceof EnderChestBlock || b instanceof BarrelBlock || b instanceof ShulkerBoxBlock || b instanceof HopperBlock || b instanceof DispenserBlock;
    }

    /** Игрок нажал на блок. */
    public static void use(BlockPos p) {
        var w = MinecraftClient.getInstance().world;
        BlockState s = w.getBlockState(p);
        if (!container(s)) { used = null; return; }
        // у двойного сундука берём одну и ту же половину
        if (s.getBlock() instanceof ChestBlock && s.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
            BlockPos o = p.offset(ChestBlock.getFacing(s));
            if (o.compareTo(p) < 0) p = o;
        }
        used = p.toImmutable();
        usedAt = System.currentTimeMillis();
    }

    public static void tick() {
        var mc = MinecraftClient.getInstance();
        if (!Modules.CHESTS.enabled || !(mc.currentScreen instanceof HandledScreen<?> s)) { finish(); return; }
        ScreenHandler h = s.getScreenHandler();
        if (h != handler) {
            finish();
            boolean type = h instanceof GenericContainerScreenHandler || h instanceof ShulkerBoxScreenHandler || h instanceof HopperScreenHandler || h instanceof Generic3x3ContainerScreenHandler;
            if (!type || used == null || System.currentTimeMillis() - usedAt > 3000) return;
            handler = h;
            BlockPos p = used;
            used = null;
            boolean ender = mc.world.getBlockState(p).getBlock() instanceof EnderChestBlock;
            String dim = Waypoints.dim();
            var l = list();
            current = l.stream().filter(c -> ender ? c.ender : !c.ender && c.dim.equals(dim) && c.pos().equals(p)).findFirst().orElse(null);
            if (current == null) { l.add(0, current = new Chest()); while (l.size() > LIMIT) l.remove(l.size() - 1); }
            current.dim = dim; current.x = p.getX(); current.y = p.getY(); current.z = p.getZ(); current.ender = ender;
            current.title = s.getTitle().getString();
            if (l.size() >= 10) Achievements.unlock("chests");
        }
        if (current == null) return;
        Map<String, Entry> m = new LinkedHashMap<>();
        for (var slot : h.slots) if (!(slot.inventory instanceof PlayerInventory)) put(m, slot.getStack());
        current.items = new ArrayList<>(m.values());
        current.time = System.currentTimeMillis();
    }
    private static void put(Map<String, Entry> m, ItemStack s) {
        if (s.isEmpty()) return;
        String id = Items2.id(s), name = s.getName().getString();
        Entry e = m.computeIfAbsent(id + "|" + name, k -> new Entry());
        e.id = id; e.name = name; e.count += s.getCount();
        var c = s.get(DataComponentTypes.CONTAINER);
        if (c != null) c.streamNonEmpty().forEach(i -> put(m, i));
    }
    private static void finish() { if (current != null) save(); current = null; handler = null; }

    /** Сломанный сундук забываем, если его место сейчас загружено. */
    private static boolean gone(Chest c) {
        var w = MinecraftClient.getInstance().world;
        return !c.ender && c.dim.equals(Waypoints.dim()) && w.isPosLoaded(c.pos()) && !container(w.getBlockState(c.pos()));
    }

    public static List<Hit> find(String q) {
        if (list().removeIf(ChestMemory::gone)) save();
        List<Hit> r = new ArrayList<>();
        for (Chest c : list()) {
            int n = 0;
            String name = "";
            for (Entry e : c.items) if (Items2.matches(q, e.id, e.name)) { n += e.count; if (name.isEmpty()) name = e.name; }
            if (n > 0) r.add(new Hit(c, name, n));
        }
        r.sort(Comparator.comparingDouble(h -> { double d = distance(h.chest); return d < 0 ? 1e9 : d; }));
        return r;
    }
    public static double distance(Chest c) {
        var p = MinecraftClient.getInstance().player;
        return p == null || !c.dim.equals(Waypoints.dim()) ? -1 : Math.sqrt(p.squaredDistanceTo(c.x + .5, c.y + .5, c.z + .5));
    }
    public static void forget(Chest c) { list().remove(c); save(); }

    /** Временная стрелка, в список меток не попадает. */
    public static void go(Hit h) {
        var p = new Waypoints.Point();
        p.name = h.name + " x" + h.count; p.dim = h.chest.dim; p.x = h.chest.x + .5; p.y = (double) h.chest.y; p.z = h.chest.z + .5; p.hue = .13f;
        Waypoints.active = p;
    }
    public static String where(Chest c) {
        double d = distance(c);
        return (c.ender ? "эндер-сундук, " : "") + c.x + " " + c.y + " " + c.z + (d < 0 ? ", " + Waypoints.dimName(c.dim) : "  •  " + Math.round(d) + " м");
    }
}
