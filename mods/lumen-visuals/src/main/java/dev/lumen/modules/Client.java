package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;

public final class Client {
    private Client() {}

    public static class ThemeModule extends Module {
        public final Setting.Mode preset = mode("Палитра", Theme.NAMES);
        public final Setting.Color first = color("Первый цвет", 0xFF7C5CFF, false).when(() -> preset.is(7));
        public final Setting.Color second = color("Второй цвет", 0xFF40DCFF, false).when(() -> preset.is(7));
        public final Setting.Num speed = num("Скорость перелива", 1, 0, 4, 0.1);
        public final Setting.Num opacity = num("Плотность фона", 0.78, 0.2, 1, 0.01);
        public final Setting.Num radius = num("Скругление", 5, 0, 9, 1);
        public final Setting.Color base = color("Фон меню", 0xFF10121B, false);
        public final Setting.Mode font = mode("Шрифт", "Lumen", "Майнкрафт");
        public final Setting.Bool glow = bool("Свечение панелей", true);
        public final Setting.Bool eco = bool("Облегчённая графика", false);
        ThemeModule() { super("Тема", Category.CLIENT, "Цвета и вид всех элементов"); enabled = true; }
        @Override public boolean canToggle() { return false; }
    }

    /** Режим для Java-лаунчеров на Android. На телефоне включается сам. */
    public static class Mobile extends Module {
        public static final boolean ANDROID = System.getProperty("os.version", "").startsWith("Android")
            || System.getenv("POJAV_NATIVEDIR") != null || System.getenv("POJAV_RENDERER") != null;
        public final Setting.Bool button = bool("Кнопка в меню паузы и чате", true);
        final Setting.Bool touch = bool("Управление пальцем", true);
        final Setting.Bool eco = bool("Облегчённая графика", true);
        Mobile() { super("Телефон", Category.CLIENT, "Крупное меню, жесты и экономия FPS"); enabled = ANDROID; }
        public boolean touch() { return enabled && touch.value; }
        public boolean eco() { return enabled && eco.value || Modules.THEME.eco.value; }
    }

    public static class Sounds extends Module {
        final Setting.Num volume = num("Громкость", 0.4, 0.05, 1, 0.05);
        Sounds() { super("Звуки меню", Category.CLIENT, "Звук при включении функций"); enabled = true; }
        public void toggle(boolean on) {
            if (enabled) play(net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, on ? 1.6f : 1.0f, volume.f());
        }
    }

    public static class ServerStats extends Module {
        private long last;
        public float tps = 20;
        ServerStats() { super("Оценка TPS", Category.CLIENT, "Считает TPS сервера для строки статуса"); enabled = true; }
        public void onTimePacket() {
            long now = System.currentTimeMillis();
            if (last != 0) tps += (Math.min(20f, 20000f / Math.max(1, now - last)) - tps) * 0.3f;
            last = now;
        }
        public void reset() { last = 0; tps = 20; }
    }

    public static void play(SoundEvent s, float pitch, float volume) {
        net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(s, pitch, volume));
    }
}
