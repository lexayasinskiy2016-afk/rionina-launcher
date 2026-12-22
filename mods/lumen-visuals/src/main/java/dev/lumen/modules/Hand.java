package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.*;

/** Рука и камера. */
public final class Hand {
    private Hand() {}

    public static class ViewModel extends Module {
        final Setting.Num x = num("Сдвиг X", 0, -1, 1, 0.02), y = num("Сдвиг Y", 0, -1, 1, 0.02), z = num("Сдвиг Z", 0, -1.5, 1, 0.02);
        final Setting.Num rx = num("Поворот X", 0, -180, 180, 1), ry = num("Поворот Y", 0, -180, 180, 1), rz = num("Поворот Z", 0, -180, 180, 1);
        final Setting.Num scale = num("Размер", 0.85, 0.2, 2, 0.05);
        ViewModel() { super("Вид предмета", Category.CAMERA, "Положение, поворот и размер предмета в руке"); }
        public void apply(MatrixStack m, Arm arm) {
            int s = arm == Arm.RIGHT ? 1 : -1;
            m.translate(s * (.56 + x.value), -.52 + y.value, -.72 + z.value);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rx.f()));
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * ry.f()));
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s * rz.f()));
            m.scale(scale.f(), scale.f(), scale.f());
            m.translate(-s * .56, .52, .72);
        }
    }

    public static class Swing extends Module {
        final Setting.Mode type = mode("Анимация", "Плавная", "Взмах вниз", "Поворот", "Толчок", "Круговая");
        final Setting.Num power = num("Сила", 1, 0.2, 2, 0.1);
        public final Setting.Num duration = num("Длительность, тиков", 8, 3, 20, 1);
        Swing() { super("Анимация удара", Category.CAMERA, "Новые движения руки при ударе"); on(); }
        /** Заменяет стандартный поворот предмета. p = 0..1. */
        public void apply(MatrixStack m, Arm arm, float p) {
            int s = arm == Arm.RIGHT ? 1 : -1;
            float a = MathHelper.sin(MathHelper.sqrt(p) * MathHelper.PI) * power.f(), b = MathHelper.sin(p * MathHelper.PI) * power.f();
            switch (type.index) {
                case 0 -> { m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * (45 + b * -15))); m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s * a * -15)); m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(b * -65)); m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * -45)); }
                case 1 -> { m.translate(0, b * .12, b * -.1); m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(b * -95)); }
                case 2 -> { m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * b * 55)); m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s * b * 70)); m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(b * -35)); }
                case 3 -> { m.translate(-s * b * .12, b * .08, b * -.45); m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(b * -28)); }
                default -> { float e = p * p * (3 - 2 * p); m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360 * e)); }
            }
        }
    }

    public static class Zoom extends Module {
        final Setting.Num factor = num("Приближение", 4, 1.5, 12, 0.5);
        final Setting.Num smooth = num("Плавность", 12, 3, 30, 1);
        final Setting.Bool scroll = bool("Менять колесом", true);
        private float cur = 1;
        private double extra = 1;
        private long last;
        private boolean held;
        Zoom() { super("Зум", Category.CAMERA, "Удерживай C (или свой бинд), чтобы приблизить"); on(); }
        /** Клавиша этого модуля удерживается, а не переключает его. */
        public int zoomKey() { return key == -1 ? InputUtil.GLFW_KEY_C : key; }
        public boolean held() { return held; }
        public float apply(float fov) {
            long now = System.nanoTime();
            float dt = Math.min(.1f, (now - last) / 1e9f);
            last = now;
            held = enabled && mc.currentScreen == null && InputUtil.isKeyPressed(mc.getWindow().getHandle(), zoomKey());
            if (!held) extra = 1;
            cur = Col.approach(cur, held ? (float) Math.max(1, factor.value * extra) : 1, smooth.f(), dt);
            return fov / cur;
        }
        public boolean onScroll(double d) {
            if (!held || !scroll.value) return false;
            extra = Math.max(.3, Math.min(5, extra * (d > 0 ? 1.15 : 1 / 1.15)));
            return true;
        }
        public double sensitivity() { return 1 / Math.max(1, cur); }
    }

    public static class Aspect extends Module {
        public final Setting.Num ratio = num("Соотношение", 1.33, 0.6, 3, 0.01);
        Aspect() { super("Растяг экрана", Category.CAMERA, "Растянутая картинка: 1.33 это 4:3, 1.78 это 16:9"); }
    }

    public static class ThirdPerson extends Module {
        final Setting.Num distance = num("Расстояние", 4, 1, 12, 0.5);
        final Setting.Bool animate = bool("Плавный выход", true);
        private float cur;
        private long last;
        ThirdPerson() { super("Третье лицо", Category.CAMERA, "Дистанция и плавность камеры на F5"); on(); }
        public float get() {
            long now = System.nanoTime();
            float dt = (now - last) / 1e9f;
            last = now;
            if (dt > .3f) cur = .5f;
            cur = animate.value ? Col.approach(cur, distance.f(), 9, Math.min(.1f, dt)) : distance.f();
            return cur;
        }
    }

    public static class NoRender extends Module {
        public final Setting.Bool hurt = bool("Тряска от урона", true);
        public final Setting.Bool fire = bool("Огонь на экране", true);
        public final Setting.Bool pumpkin = bool("Тыква на голове", true);
        public final Setting.Bool totem = bool("Анимация тотема", false);
        public final Setting.Bool bossbar = bool("Полоса босса", false);
        public final Setting.Bool scoreboard = bool("Таблица справа", false);
        public final Setting.Bool bob = bool("Покачивание камеры", false);
        NoRender() { super("Убрать лишнее", Category.CAMERA, "Отмеченное не будет показываться"); on(); }
    }
}
