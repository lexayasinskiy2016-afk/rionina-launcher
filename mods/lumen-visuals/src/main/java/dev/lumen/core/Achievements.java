package dev.lumen.core;

import java.nio.file.Path;
import java.util.*;

public final class Achievements {
    private Achievements() {}
    private static final Path FILE = Files2.ROOT.resolve("achievements.json");
    public record A(String id, String title, String desc) {}
    public static final List<A> ALL = List.of(new A("win1", "Первая победа", "Выиграй бой"), new A("win10", "Боец", "10 побед"), new A("win100", "Легенда", "100 побед"), new A("combo5", "Серия", "Комбо x5"), new A("combo10", "Мастер комбо", "Комбо x10"),
        new A("totem", "Второй шанс", "Твой тотем спас тебя"), new A("waypoint", "Путешественник", "Дойди до метки"), new A("friends", "Компания", "Добавь 3 друзей"), new A("photo", "Фотограф", "Сделай красивое фото"),
        new A("emote", "Артист", "Покажи эмоцию"), new A("pack", "Дизайнер", "Включи пак через Lumen"), new A("chests", "Кладовщик", "Запомни 10 сундуков"));
    private static final Set<String> DONE = new LinkedHashSet<>();
    public static final Deque<A> QUEUE = new ArrayDeque<>();

    public static void load() { DONE.clear(); for (String s : Files2.read(FILE, String[].class, new String[0])) if (s != null) DONE.add(s); }
    public static boolean has(A a) { return DONE.contains(a.id); }
    public static int count() { return (int) ALL.stream().filter(Achievements::has).count(); }
    public static void unlock(String id) {
        if (!DONE.add(id)) return;
        Files2.write(FILE, DONE);
        for (A a : ALL) if (a.id.equals(id)) QUEUE.add(a);
    }
}
