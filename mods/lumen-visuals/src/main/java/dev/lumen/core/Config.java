package dev.lumen.core;

import com.google.gson.*;
import dev.lumen.modules.Modules;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    private Config() {}
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("lumen.json");

    public static JsonObject toJson() {
        JsonObject root = new JsonObject();
        for (Module m : Modules.ALL) {
            JsonObject o = new JsonObject(), s = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("key", m.key);
            if (m instanceof HudModule h) { o.addProperty("x", h.fx); o.addProperty("y", h.fy); }
            for (Setting x : m.settings) s.add(x.name, x.save());
            o.add("settings", s);
            root.add(m.name, o);
        }
        return root;
    }

    public static void save() {
        JsonObject root = toJson();
        try {
            Path tmp = FILE.resolveSibling("lumen.json.tmp");
            Files.writeString(tmp, new GsonBuilder().setPrettyPrinting().create().toJson(root));
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { dev.lumen.Lumen.LOG.error("Не удалось сохранить настройки", e); }
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        JsonObject root;
        try { root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject(); }
        catch (Exception e) { dev.lumen.Lumen.LOG.error("Файл настроек повреждён, беру стандартные", e); return; }
        apply(root);
    }

    public static void apply(JsonObject root) {
        for (Module m : Modules.ALL) {
            try {
                if (!root.has(m.name)) continue;
                JsonObject o = root.getAsJsonObject(m.name), s = o.getAsJsonObject("settings");
                m.set(o.get("enabled").getAsBoolean());
                m.key = o.get("key").getAsInt();
                if (m instanceof HudModule h) { h.fx = o.get("x").getAsFloat(); h.fy = o.get("y").getAsFloat(); }
                for (Setting x : m.settings) if (s.has(x.name)) x.load(s.get(x.name));
            } catch (Exception e) { dev.lumen.Lumen.LOG.warn("Настройки модуля {} пропущены", m.name, e); }
        }
    }
}
