package dev.lumen.core;

import java.nio.file.Path;
import java.util.*;
import java.util.regex.*;

/** Таймеры по реальным часам: продолжают идти после выхода из игры. */
public final class Timers {
    private Timers() {}
    private static final Path FILE = Files2.ROOT.resolve("timers.json");
    private static final Pattern PART = Pattern.compile("(\\d+)\\s*([а-яa-z]*)\\.?\\s*", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public static class Timer {
        public String name;
        public long end, length;
        public long left() { return Math.max(0, end - System.currentTimeMillis()); }
    }

    private static final List<Timer> LIST = new ArrayList<>();
    public static List<Timer> list() { return LIST; }

    public static void load() {
        LIST.clear();
        for (Timer t : Files2.read(FILE, Timer[].class, new Timer[0])) if (t != null && t.name != null) LIST.add(t);
    }

    /** «10» и «10м» это минуты, ещё «90с», «1ч 30м», «1:30». Возвращает секунды или -1. */
    public static long parse(String s) {
        s = s.trim().toLowerCase(Locale.ROOT);
        if (s.matches("\\d{1,3}:\\d{2}(:\\d{2})?")) {
            long v = 0;
            for (String p : s.split(":")) v = v * 60 + Long.parseLong(p);
            return ok(v);
        }
        Matcher m = PART.matcher(s);
        long v = 0;
        int at = 0;
        while (m.find() && m.start() == at) {
            if (m.group(1).length() > 6) return -1;
            String u = m.group(2);
            long k = u.isEmpty() || u.startsWith("м") || u.startsWith("m") ? 60 : u.startsWith("с") || u.startsWith("s") ? 1 : u.startsWith("ч") || u.startsWith("h") ? 3600 : -1;
            if (k < 0) return -1;
            v += Long.parseLong(m.group(1)) * k;
            at = m.end();
        }
        return at == s.length() ? ok(v) : -1;
    }
    private static long ok(long v) { return v > 0 && v <= 7 * 86400 ? v : -1; }

    public static void add(String name, long sec) {
        Timer t = new Timer();
        t.name = name.isBlank() ? "Таймер" : name.trim();
        t.length = sec * 1000;
        t.end = System.currentTimeMillis() + t.length;
        LIST.add(t);
        LIST.sort(Comparator.comparingLong(x -> x.end));
        save();
    }
    public static void remove(Timer t) { LIST.remove(t); save(); }

    /** Снимает и возвращает истёкший таймер, если есть. */
    public static Timer poll() {
        if (LIST.isEmpty() || LIST.get(0).left() > 0) return null;
        Timer t = LIST.remove(0);
        save();
        return t;
    }
    private static void save() { Files2.write(FILE, LIST); }
}
