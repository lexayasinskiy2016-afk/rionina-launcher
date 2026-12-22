package dev.lumen.core;

import java.nio.file.Path;
import java.util.*;

/** Заметки и быстрые фразы для чата. */
public final class Notes {
    private Notes() {}
    private static final Path FILE = Files2.ROOT.resolve("notes.json");
    public static class Note { public String text; public boolean done; }
    static class Store { List<Note> notes = new ArrayList<>(); List<String> phrases = new ArrayList<>(List.of("гг", "привет!", "помогите!", "спасибо")); }
    private static Store s = new Store();

    public static void load() {
        s = Files2.read(FILE, Store.class, new Store());
        if (s.notes == null) s.notes = new ArrayList<>();
        if (s.phrases == null) s.phrases = new ArrayList<>();
        s.notes.removeIf(n -> n == null || n.text == null);
        s.phrases.removeIf(Objects::isNull);
    }
    public static List<Note> notes() { return s.notes; }
    public static List<String> phrases() { return s.phrases; }
    public static void add(String t) { Note n = new Note(); n.text = t; s.notes.add(0, n); save(); }
    public static void save() { Files2.write(FILE, s); }
    public static void say(String t) {
        var h = net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler();
        if (h == null) return;
        if (t.startsWith("/") && t.length() > 1) h.sendChatCommand(t.substring(1)); else h.sendChatMessage(t);
    }
}
