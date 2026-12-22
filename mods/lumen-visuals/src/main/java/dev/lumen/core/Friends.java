package dev.lumen.core;

import java.nio.file.Path;
import java.util.*;

public final class Friends {
    private Friends() {}
    private static final Path FILE = Files2.ROOT.resolve("friends.json");
    public static final int COLOR = 0xFF5CF29A;
    private static final List<String> LIST = new ArrayList<>();

    public static void load() {
        LIST.clear();
        for (String s : Files2.read(FILE, String[].class, new String[0])) if (s != null) LIST.add(s);
    }
    public static List<String> list() { return LIST; }
    public static boolean is(String name) { return LIST.stream().anyMatch(name::equalsIgnoreCase); }
    public static boolean is(net.minecraft.entity.Entity e) { return e instanceof net.minecraft.entity.player.PlayerEntity p && is(p.getGameProfile().getName()); }
    public static void add(String n) { if (!is(n)) { LIST.add(0, n); save(); if (LIST.size() >= 3) Achievements.unlock("friends"); } }
    public static void remove(String n) { LIST.remove(n); save(); }
    private static void save() { Files2.write(FILE, LIST); }
}
