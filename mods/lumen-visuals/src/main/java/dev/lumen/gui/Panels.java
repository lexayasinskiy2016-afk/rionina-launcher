package dev.lumen.gui;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.modules.Modules;
import java.util.*;
import net.minecraft.client.MinecraftClient;

/** Списки с полями ввода над карточками: метки, таймеры, друзья, профили. */
public abstract class Panels {
    public record Btn(String label, boolean accent, Runnable run) {}
    public record Row(int color, String title, String sub, Runnable click, List<Btn> buttons) {}

    public final String[] hints, values;
    public final String empty;
    public String error = "";

    Panels(String empty, String... hints) { this.empty = empty; this.hints = hints; values = new String[hints.length]; clear(); }
    /** Сколько букв помещается в поле. */
    public int max = 32;
    public void opened() {}
    void clear() { Arrays.fill(values, ""); error = ""; }

    public abstract List<Btn> buttons();
    public abstract List<Row> rows();
    /** Enter в последнем поле. */
    public abstract void submit();

    private static final MinecraftClient mc = MinecraftClient.getInstance();

    public static Panels of(Module.Category c) {
        return switch (c) { case POINTS -> mc.world == null ? null : POINTS; case TIMERS -> TIMERS; case FRIENDS -> FRIENDS; case CLIENT -> PROFILES; case CHESTS -> mc.world == null ? null : CHESTS; case NOTES -> NOTES; case PACKS -> PACKS; default -> null; };
    }

    public static final Panels POINTS = new Panels("Меток пока нет. Впиши координаты и нажми «Добавить»", "Название: босс, дом…", "Координаты: X Y Z") {
        @Override public void submit() {
            double[] v = Waypoints.parse(values[1]);
            if (v == null) { error = "Нужны координаты: X Z или X Y Z"; return; }
            Waypoints.active = Waypoints.add(values[0], v[0], v[1], v[2]);
            clear();
        }
        @Override public List<Btn> buttons() {
            return List.of(new Btn("Я здесь", false, () -> { var p = mc.player.getBlockPos(); values[1] = p.getX() + " " + p.getY() + " " + p.getZ(); error = ""; }), new Btn("Добавить", true, this::submit));
        }
        @Override public List<Row> rows() {
            List<Row> l = new ArrayList<>();
            for (var p : Waypoints.list()) {
                double d = Waypoints.distance(p);
                String at = Math.round(p.x) + " " + (p.y == null ? "" : Math.round(p.y) + " ") + Math.round(p.z), sub = at + (d < 0 ? "  " + Waypoints.dimName(p.dim) : "  •  " + Math.round(d) + " м");
                boolean go = Waypoints.active == p;
                l.add(new Row(p.shown ? Waypoints.color(p) : 0xFF3A4056, p.name, sub, () -> { p.shown = !p.shown; Waypoints.save(); }, List.of(
                    new Btn(go ? "Стоп" : "Идти", go, () -> Waypoints.active = Waypoints.active == p ? null : p),
                    new Btn("В чат", false, () -> { mc.getNetworkHandler().sendChatMessage(p.name + ": " + Math.round(p.x) + " " + Math.round(p.y == null ? 64 : p.y) + " " + Math.round(p.z)); error = "Отправлено в чат, это увидят все"; }),
                    new Btn("x", false, () -> Waypoints.remove(p)))));
            }
            return l;
        }
    };

    public static final Panels TIMERS = new Panels("Таймеров нет. Например: «Босс» и «10м»", "Название: босс…", "Время: 10м, 90с, 1ч 30м") {
        @Override public void submit() {
            long s = Timers.parse(values[1]);
            if (s < 0) { error = "Не понял время. Примеры: 10м, 90с, 1:30"; return; }
            Timers.add(values[0], s);
            clear();
        }
        private Btn quick(int min) { return new Btn(min + "м", false, () -> { Timers.add(values[0], min * 60L); clear(); }); }
        @Override public List<Btn> buttons() { return List.of(quick(5), quick(10), quick(30), new Btn("Запустить", true, this::submit)); }
        @Override public List<Row> rows() {
            List<Row> l = new ArrayList<>();
            for (var t : Timers.list()) {
                long s = (t.left() + 999) / 1000;
                l.add(new Row(Theme.at(0), t.name, "осталось " + (s >= 3600 ? s / 3600 + " ч " : "") + s / 60 % 60 + " мин " + s % 60 + " с", null, List.of(new Btn("x", false, () -> Timers.remove(t)))));
            }
            return l;
        }
    };

    public static final Panels FRIENDS = new Panels("Друзей в списке нет", "Ник друга") {
        @Override public void submit() {
            String n = values[0].trim();
            if (!n.matches("[\\p{L}\\p{N}_.*-]{2,32}")) { error = "Впиши ник без пробелов"; return; }
            Friends.add(n);
            clear();
        }
        @Override public List<Btn> buttons() {
            return List.of(new Btn("Кто передо мной", false, () -> { var p = mc.player == null ? null : Modules.CARD.who(); if (p == null) error = "Рядом никого не видно"; else values[0] = p.getGameProfile().getName(); }), new Btn("Добавить", true, this::submit));
        }
        @Override public List<Row> rows() {
            List<Row> l = new ArrayList<>();
            for (String n : Friends.list()) {
                boolean on = mc.getNetworkHandler() != null && mc.getNetworkHandler().getPlayerList().stream().anyMatch(e -> e.getProfile().getName().equalsIgnoreCase(n));
                l.add(new Row(on ? Friends.COLOR : 0xFF3A4056, n, on ? "на сервере" : "", null, List.of(new Btn("x", false, () -> Friends.remove(n)))));
            }
            return l;
        }
    };

    public static final Panels CHESTS = new Panels("Напиши предмет. Мод ищет только в сундуках, которые уже открывались", "Что найти: алмаз, тотем…") {
        @Override public void submit() { if (ChestMemory.find(values[0]).isEmpty()) error = "В открытых сундуках этого нет"; else error = ""; }
        @Override public List<Btn> buttons() { return List.of(new Btn("Забыть всё", false, () -> {
            if (!error.startsWith("Точно")) { error = "Точно забыть все сундуки? Нажми ещё раз"; return; }
            ChestMemory.list().clear(); ChestMemory.forget(null); error = "Память очищена";
        }), new Btn("Найти", true, this::submit)); }
        @Override public List<Row> rows() {
            List<Row> l = new ArrayList<>();
            if (values[0].trim().length() < 2) { if (!ChestMemory.list().isEmpty()) l.add(new Row(Theme.at(0), "Помню сундуков: " + ChestMemory.list().size(), "", null, List.of())); return l; }
            for (var h : ChestMemory.find(values[0])) if (l.size() < 40) l.add(new Row(0xFFFFC14D, h.name() + " x" + h.count(), ChestMemory.where(h.chest()), null, List.of(
                new Btn("Идти", false, () -> { ChestMemory.go(h); error = "Стрелка ведёт к сундуку"; }), new Btn("x", false, () -> ChestMemory.forget(h.chest())))));
            return l;
        }
    };

    public static final Panels NOTES = new Panels("Пусто", "Текст заметки или фразы") {
        { max = 100; }
        private void add(boolean phrase) {
            String t = values[0].trim();
            if (t.isEmpty()) { error = "Сначала напиши текст"; return; }
            if (phrase) { Notes.phrases().add(t); Notes.save(); } else Notes.add(t);
            clear();
        }
        @Override public void submit() { add(false); }
        @Override public List<Btn> buttons() { return List.of(new Btn("Фраза для чата", false, () -> add(true)), new Btn("Заметка", true, this::submit)); }
        @Override public List<Row> rows() {
            List<Row> l = new ArrayList<>();
            for (var n : Notes.notes()) l.add(new Row(n.done ? 0xFF3A4056 : Friends.COLOR, n.text, n.done ? "готово" : "", () -> { n.done = !n.done; Notes.save(); }, List.of(new Btn("x", false, () -> { Notes.notes().remove(n); Notes.save(); }))));
            for (String p : Notes.phrases()) l.add(new Row(0xFF5CB8FF, p, "фраза", null, List.of(new Btn("Сказать", false, () -> Notes.say(p)), new Btn("x", false, () -> { Notes.phrases().remove(p); Notes.save(); }))));
            return l;
        }
    };

    public static final Panels PACKS = new Panels("Паков пока нет. Перетащи ZIP в это окно или найди в интернете", "Поиск на Modrinth: pvp, medieval…") {
        @Override public void opened() { Packs.rescan(); Packs.status = Packs.iris() ? "" : "Чтобы работали шейдеры, нужны моды Iris и Sodium"; }
        @Override public void submit() { Packs.search(values[0].trim(), false); }
        @Override public List<Btn> buttons() {
            if (!Packs.busy || !Packs.status.isEmpty()) error = Packs.status;
            List<Btn> l = new ArrayList<>();
            if (!Packs.found.isEmpty()) l.add(new Btn("Мои паки", false, () -> { Packs.found = List.of(); Packs.status = ""; }));
            if (!Packs.iris()) l.add(new Btn("Скачать Iris", false, () -> Packs.site("mod/iris")));
            l.add(new Btn("Папка", false, () -> { Packs.rescan(); Files2.open(mc.getResourcePackDir()); }));
            l.add(new Btn("Шейдеры", true, () -> Packs.search(values[0].trim(), true)));
            l.add(new Btn("Ресурс-паки", true, this::submit));
            return l;
        }
        @Override public List<Row> rows() {
            List<Row> l = new ArrayList<>();
            for (var f : Packs.found) l.add(new Row(f.color(), f.title(), f.downloads() >= 1000000 ? f.downloads() / 1000000 + " млн" : f.downloads() / 1000 + " тыс.", null, List.of(
                new Btn("Картинки", false, () -> Packs.site((f.shader() ? "shader/" : "resourcepack/") + f.slug() + "/gallery")), new Btn("Скачать", true, () -> Packs.download(f)))));
            if (!l.isEmpty()) return l;
            for (var p : Packs.installed()) {
                boolean on = Packs.on(p);
                l.add(new Row(on ? Friends.COLOR : 0xFF3A4056, p.title(), p.shader() ? "шейдер" : "ресурс-пак", null, List.of(
                    new Btn(on ? "Выключить" : "Включить", on, () -> Packs.status = Packs.set(p, !on)), new Btn("x", false, () -> Packs.status = Packs.delete(p)))));
            }
            return l;
        }
    };

    public static final Panels PROFILES = new Panels("Своих профилей нет. Файл от друга можно перетащить в это окно", "Название нового профиля") {
        @Override public void submit() { String e = Profiles.save(values[0]); if (e.isEmpty()) clear(); error = e; }
        private Btn preset(String n, int i) { return new Btn(n, false, () -> { Profiles.preset(i); error = "Включён «" + n + "». Старое в «" + Profiles.BACKUP + "»"; }); }
        @Override public List<Btn> buttons() {
            return List.of(preset("PvP", 0), preset("Красота", 1), preset("Макс. FPS", 2), new Btn("Папка", false, () -> { Profiles.rescan(); Files2.open(Profiles.DIR); }), new Btn("Сохранить", true, this::submit));
        }
        @Override public List<Row> rows() {
            List<Row> l = new ArrayList<>();
            for (String n : Profiles.names()) l.add(new Row(Theme.at(0), n, "", null, List.of(
                new Btn("Включить", false, () -> { String e = Profiles.load(n); error = e.isEmpty() ? "Включён «" + n + "»" : e; }), new Btn("x", false, () -> Profiles.delete(n)))));
            return l;
        }
    };
}
