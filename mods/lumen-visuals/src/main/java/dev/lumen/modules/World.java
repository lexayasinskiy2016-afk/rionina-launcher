package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.*;
import net.minecraft.util.math.*;

public final class World {
    private World() {}

    public static class Ambient extends Module {
        final Setting.Mode type = mode("Вид", "Светлячки", "Искры", "Звёзды", "Сердца", "Снег", "Лепестки");
        final Setting.Num count = num("Количество", 3, 1, 15, 1);
        final Setting.Num radius = num("Радиус", 18, 5, 40, 1);
        final Setting.Num size = num("Размер", 0.12, 0.03, 0.5, 0.01);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        Ambient() { super("Частицы мира", Category.WORLD, "Светлячки, снег, лепестки вокруг тебя"); on(); }
        @Override public void tick() {
            for (int i = 0; i < count.i(); i++) {
                float a = Fx.rnd(0, 6.283f), d = (float) Math.sqrt(Math.random()) * radius.f();
                boolean falls = type.index >= 4;
                double x = mc.player.getX() + Math.cos(a) * d, z = mc.player.getZ() + Math.sin(a) * d;
                double y = mc.player.getY() + (falls ? Fx.rnd(4, 14) : Fx.rnd(-1, 8));
                if (!mc.world.getBlockState(BlockPos.ofFloored(x, y, z)).isAir()) continue;
                Fx.P p = Fx.spawn(type.index, x, y, z, Fx.rnd(-.03f, .03f), falls ? -0.05 : Fx.rnd(-.01f, .03f), Fx.rnd(-.03f, .03f),
                    size.f() * Fx.rnd(.7f, 1.3f), (int) Fx.rnd(60, 130), color.get((float) Math.random()));
                p.sway = true;
                p.drag = 0.99f;
                if (falls) p.gravity = 0.0006f;
            }
        }
    }

    public static class BlockOutline extends Module {
        final Setting.Color line = color("Линии", 0xFFFFFFFF, true);
        final Setting.Color fill = color("Заливка", 0x40FFFFFF, true);
        final Setting.Bool smooth = bool("Плавный переход", true);
        private Box cur;
        private long last;
        BlockOutline() { super("Обводка блока", Category.WORLD, "Цветная рамка блока под прицелом"); on(); }
        @Override public void render3D(R3 r, float delta) {
            if (!(mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult h) || h.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK || mc.options.hudHidden) { cur = null; return; }
            BlockPos pos = h.getBlockPos();
            BlockState st = mc.world.getBlockState(pos);
            var shape = st.getOutlineShape(mc.world, pos, ShapeContext());
            if (shape.isEmpty()) { cur = null; return; }
            Box to = shape.getBoundingBox().offset(pos).expand(0.003);
            long now = System.nanoTime();
            float dt = Math.min(.1f, (now - last) / 1e9f);
            last = now;
            if (cur == null || !smooth.value || cur.getCenter().squaredDistanceTo(to.getCenter()) > 36) cur = to;
            else {
                float k = 1 - (float) Math.exp(-22 * dt);
                cur = new Box(MathHelper.lerp(k, cur.minX, to.minX), MathHelper.lerp(k, cur.minY, to.minY), MathHelper.lerp(k, cur.minZ, to.minZ),
                    MathHelper.lerp(k, cur.maxX, to.maxX), MathHelper.lerp(k, cur.maxY, to.maxY), MathHelper.lerp(k, cur.maxZ, to.maxZ));
            }
            box(r, cur, line, fill);
        }
        private static net.minecraft.block.ShapeContext ShapeContext() { return net.minecraft.block.ShapeContext.of(mc.player); }
    }

    static void box(R3 r, Box b, Setting.Color line, Setting.Color fill) {
        double[] X = {b.minX, b.maxX}, Y = {b.minY, b.maxY}, Z = {b.minZ, b.maxZ};
        int[][] faces = {{0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 5, 7, 6}};
        r.shape(VertexFormat.DrawMode.QUADS, false, v -> {
            for (int[] f : faces) for (int i : f) r.v(v, X[i & 1], Y[i >> 1 & 1], Z[i >> 2], fill.get((i & 1) * .3f + (i >> 1 & 1) * .4f));
        });
        r.shape(VertexFormat.DrawMode.DEBUG_LINES, false, v -> {
            for (int i = 0; i < 8; i++) for (int bit = 1; bit < 8; bit <<= 1) {
                if ((i & bit) != 0) continue;
                for (int j : new int[]{i, i | bit}) r.v(v, X[j & 1], Y[j >> 1 & 1], Z[j >> 2], line.get((j & 1) * .3f + (j >> 1 & 1) * .4f));
            }
        });
    }

    public static class Time extends Module {
        final Setting.Num time = num("Время", 18000, 0, 24000, 100);
        final Setting.Bool cycle = bool("Быстрая смена суток", false);
        final Setting.Num speed = num("Скорость", 20, 1, 200, 1).when(() -> cycle.value);
        Time() { super("Время суток", Category.WORLD, "Своё время, видно только тебе"); }
        public long get() {
            return cycle.value ? (long) (System.currentTimeMillis() / 50.0 * speed.value) % 24000 : (long) time.value;
        }
    }

    public static class Weather extends Module {
        public final Setting.Mode type = mode("Погода", "Ясно", "Дождь", "Гроза");
        Weather() { super("Погода", Category.WORLD, "Своя погода, видна только тебе"); }
    }

    public static class CustomFog extends Module {
        final Setting.Num start = num("Начало", 10, 0, 200, 1);
        final Setting.Num end = num("Конец", 70, 5, 400, 1);
        public final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        CustomFog() { super("Туман", Category.WORLD, "Цветной туман"); }
        public Fog apply(Fog f) {
            int c = color.get();
            return new Fog((float) Math.min(start.value, end.value - 1), end.f(), f.shape(), (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
        }
    }

    public static class SkyColor extends Module {
        public final Setting.Color color = color("Цвет", 0xFF7C5CFF, true);
        SkyColor() { super("Цвет неба", Category.WORLD, "Перекрашивает небо"); }
    }

    public static class Fullbright extends Module {
        public final Setting.Num power = num("Яркость", 12, 1, 15, 0.5);
        Fullbright() { super("Яркость", Category.WORLD, "Светло даже в темноте"); }
    }
}
