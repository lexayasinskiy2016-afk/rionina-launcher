package dev.lumen.core;

/** Двухцветная тема с плавным переливом. */
public final class Theme {
    private Theme() {}

    private static final int[][] PRESETS = {
        {0xFF7C5CFF, 0xFF40DCFF}, {0xFFFF5F8F, 0xFFFFB26B}, {0xFF38F0A0, 0xFF1FA2FF},
        {0xFFFF8AD4, 0xFFB08CFF}, {0xFFFF3D3D, 0xFFFFA51F}, {0xFFFFFFFF, 0xFF8A93A8}
    };
    public static final String[] NAMES = {"Аврора", "Закат", "Океан", "Сакура", "Пламя", "Моно", "Радуга", "Своя"};

    public static int at(float offset) {
        var t = dev.lumen.modules.Modules.THEME;
        double time = System.nanoTime() / 1e9 * t.speed.value;
        int m = t.preset.index;
        if (m == 6) return Col.hsb((float) ((time * 0.15 + offset) % 1.0), 0.65f, 1f) | 0xFF000000;
        int a = m == 7 ? t.first.own() | 0xFF000000 : PRESETS[m][0];
        int b = m == 7 ? t.second.own() | 0xFF000000 : PRESETS[m][1];
        return Col.lerp(a, b, (float) (Math.sin(time * 1.6 + offset * Math.PI * 2) * 0.5 + 0.5));
    }

    /** Основа меню: своя, но всегда тёмная, чтобы белый текст читался. */
    public static int base() {
        float[] h = dev.lumen.modules.Modules.THEME.base.hsba;
        return Col.hsb(h[0], h[1], Math.min(.35f, h[2]));
    }
    public static int bg() { return Col.alpha(Col.lerp(base(), 0xFF000000, .1f), dev.lumen.modules.Modules.THEME.opacity.f()); }
}
