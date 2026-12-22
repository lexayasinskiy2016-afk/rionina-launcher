package dev.lumen.core;

import com.google.gson.*;
import dev.lumen.modules.Modules;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Наборы настроек: готовые и свои. Один профиль = один файл, его можно отправить другу. */
public final class Profiles {
    private Profiles() {}
    public static final Path DIR = Files2.ROOT.resolve("profiles");
    public static final String BACKUP = "Прошлые настройки";
    private static List<String> names = List.of();

    private static final Set<String> PVP = Set.of("Строка статуса", "Панель цели", "Клавиши", "Броня", "Зелья", "Комбо", "Перезарядка", "Яркость", "Кто передо мной", "Маленькие предметы", "Расходники",
        "Мало здоровья", "Баннер убийства", "Метка цели", "Частицы удара", "Числа урона", "Звук удара", "Звук убийства", "Цвет урона", "Прицел", "Статистика боя", "Тотемы", "Анимация удара", "Зум", "Убрать лишнее", "Улучшенный чат", "Повтор победы", "Память сундуков", "Поиск в сундуке", "Просмотр шалкера", "Калькулятор");
    private static final Set<String> BEAUTY = Set.of("Строка статуса", "Панель цели", "Клавиши", "Броня", "Зелья", "Координаты", "Частицы мира", "Обводка блока", "Метка цели", "Частицы удара", "Волна удара", "Числа урона",
        "Эффект убийства", "Баннер убийства", "Прицел", "Цвет урона", "Тотемы", "Китайская шляпа", "След", "Круги прыжка", "Крылья", "Орбита", "Магический круг", "Частицы шагов", "Анимация удара", "Зум", "Третье лицо",
        "Убрать лишнее", "Предметы на земле", "Плавные меню", "Фон главного меню", "Улучшенный чат", "Главное меню Lumen", "Экран загрузки", "Красивое небо", "Красивая погода", "Разрушение блоков", "Праздник", "Питомец", "Следы на земле", "Радужная броня", "Цвет зачарования", "Эмоции", "Карта");
    private static final Set<String> FPS = Set.of("Строка статуса", "Координаты", "Броня", "Зелья", "Яркость", "Зум", "Убрать лишнее", "Обводка блока", "Улучшенный чат");

    public static List<String> names() { return names; }
    public static void rescan() { names = Files2.list(DIR, ".json").stream().map(n -> n.substring(0, n.length() - 5)).toList(); }

    public static void preset(int i) {
        backup();
        Set<String> on = i == 0 ? PVP : i == 1 ? BEAUTY : FPS;
        for (Module m : Modules.ALL) switch (m.category) {
            case HUD, WORLD, COMBAT, PLAYER, CAMERA -> m.set(on.contains(m.name));
            default -> {}
        }
        Modules.THEME.eco.value = i == 2;
        Config.save();
    }

    private static void backup() { write(BACKUP); }

    private static void write(String name) {
        JsonObject o = new JsonObject();
        o.addProperty("lumen_profile", 1);
        JsonObject m = Config.toJson();
        m.remove(Modules.MOBILE.name); // у каждого устройства своё
        o.add("modules", m);
        Files2.write(DIR.resolve(name + ".json"), o);
        rescan();
    }

    /** Возвращает ошибку или пустую строку. */
    public static String save(String name) {
        name = name.replaceAll("[\\\\/:*?\"<>|.\\p{Cntrl}]", "").trim();
        if (name.isEmpty()) return "Впиши название профиля";
        write(name);
        return "";
    }

    private static JsonObject read(Path p) throws IOException {
        try {
            if (Files.size(p) > 2 << 20) throw new IOException("файл слишком большой");
            JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
            if (!o.has("lumen_profile")) throw new IOException("это не профиль Lumen");
            JsonObject m = o.getAsJsonObject("modules");
            m.remove(Modules.MOBILE.name);
            return m;
        } catch (RuntimeException e) { throw new IOException("это не профиль Lumen"); }
    }

    public static String load(String name) {
        try {
            JsonObject o = read(DIR.resolve(name + ".json"));
            if (!name.equals(BACKUP)) backup();
            Config.apply(o);
            Config.save();
            return "";
        } catch (IOException e) { return "Не загрузился: " + e.getMessage(); }
    }

    public static void delete(String name) {
        try { Files.deleteIfExists(DIR.resolve(name + ".json")); } catch (IOException ignored) {}
        rescan();
    }

    public static String add(Path src) throws IOException {
        read(src);
        String n = Files2.copyInto(src, DIR, 2 << 20);
        rescan();
        return n.substring(0, n.length() - 5);
    }
}
