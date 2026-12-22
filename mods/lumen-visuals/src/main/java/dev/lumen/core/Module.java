package dev.lumen.core;

import java.util.*;
import dev.lumen.render.R3;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;

public abstract class Module {
    public enum Category {
        HUD("Интерфейс"), WORLD("Мир"), COMBAT("PvP"), PLAYER("Игрок"), CAMERA("Камера"), POINTS("Метки"), TIMERS("Таймеры"), FRIENDS("Друзья"), CHESTS("Сундуки"), NOTES("Заметки"), PACKS("Паки"), CLIENT("Настройки");
        public final String title;
        Category(String t) { title = t; }
    }

    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    public final String name, desc;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;
    public int key = -1;
    public float anim, hover;
    boolean keyDown;

    protected Module(String name, Category category, String desc) {
        this.name = name; this.category = category; this.desc = desc;
    }

    protected <T extends Setting> T add(T s) { settings.add(s); return s; }
    protected Setting.Bool bool(String n, boolean d) { return add(new Setting.Bool(n, d)); }
    protected Setting.Num num(String n, double d, double min, double max, double step) { return add(new Setting.Num(n, d, min, max, step)); }
    protected Setting.Mode mode(String n, String... m) { return add(new Setting.Mode(n, m)); }
    protected Setting.Color color(String n, int c, boolean theme) { return add(new Setting.Color(n, c, theme)); }

    public Module on() { enabled = true; return this; }
    public boolean canToggle() { return true; }

    /** Включает или выключает с вызовом onEnable/onDisable, если состояние меняется. */
    public void set(boolean v) { if (enabled != v) toggle(); }

    public void toggle() {
        if (!canToggle()) return;
        enabled = !enabled;
        if (enabled) onEnable(); else onDisable();
    }

    public void onEnable() {}
    public void onDisable() {}
    /** Вызывается каждый тик, когда игрок в мире. */
    public void tick() {}
    public void onAttack(Entity target) {}
    public void onDeath() {}
    /** Игрок выбрал или перетащил файл для настройки. */
    public void onFile() {}
    public void onKill(Entity target) {}
    public void render3D(R3 r, float delta) {}
    public void render2D(DrawContext c, float delta) {}
}
