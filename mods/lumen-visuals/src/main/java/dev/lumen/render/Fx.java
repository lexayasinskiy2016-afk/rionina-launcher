package dev.lumen.render;

import dev.lumen.core.Col;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

/** Собственная лёгкая система частиц. */
public final class Fx {
    private Fx() {}
    public static final String[] TEX = {"glow", "spark", "star", "heart", "snow", "petal"};
    public static final String[] NAMES = {"Свечение", "Искры", "Звёзды", "Сердца", "Снежинки", "Лепестки"};
    private static final int MAX = 1500;
    private static final List<P> LIST = new ArrayList<>();
    private static final Random RND = new Random();

    public static class P {
        public int tex, age, life, color;
        public double x, y, z, px, py, pz, vx, vy, vz;
        public float size, spin, angle, gravity, drag = 0.96f;
        public boolean collide, sway;
    }

    public static float rnd(float a, float b) { return a + RND.nextFloat() * (b - a); }

    public static P spawn(int tex, double x, double y, double z, double vx, double vy, double vz, float size, int life, int color) {
        P p = new P();
        p.tex = tex; p.x = p.px = x; p.y = p.py = y; p.z = p.pz = z;
        p.vx = vx; p.vy = vy; p.vz = vz; p.size = size; p.life = Math.max(1, life); p.color = color;
        p.angle = tex < 2 ? 0 : rnd(-0.5f, 0.5f);
        p.spin = tex < 2 ? 0 : rnd(-0.08f, 0.08f);
        // облегчённый режим: вдвое меньше частиц и низкий потолок
        boolean eco = dev.lumen.modules.Modules.MOBILE.eco();
        if (LIST.size() < (eco ? 250 : MAX) && !(eco && RND.nextBoolean())) LIST.add(p);
        return p;
    }

    public static void clear() { LIST.clear(); }

    public static void tick() {
        var world = MinecraftClient.getInstance().world;
        LIST.removeIf(p -> ++p.age >= p.life);
        for (P p : LIST) {
            p.px = p.x; p.py = p.y; p.pz = p.z;
            p.vy -= p.gravity;
            p.vx *= p.drag; p.vy *= p.drag; p.vz *= p.drag;
            if (p.sway) { p.vx += Math.sin((p.age + p.life) * 0.13) * 0.002; p.vz += Math.cos((p.age + p.life) * 0.11) * 0.002; }
            p.angle += p.spin;
            if (p.collide && world != null) {
                BlockPos to = BlockPos.ofFloored(p.x + p.vx, p.y + p.vy, p.z + p.vz);
                if (!world.getBlockState(to).getCollisionShape(world, to).isEmpty()) {
                    BlockPos down = BlockPos.ofFloored(p.x, p.y + p.vy, p.z);
                    if (!world.getBlockState(down).getCollisionShape(world, down).isEmpty()) p.vy *= -0.55;
                    else { p.vx *= -0.55; p.vz *= -0.55; }
                    continue;
                }
            }
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
        }
    }

    public static void render(R3 r, float delta) {
        if (LIST.isEmpty()) return;
        for (int t = 0; t < TEX.length; t++) {
            final int tex = t;
            r.sprites(R3.tex(TEX[t]), t < 2, b -> {
                for (P p : LIST) {
                    if (p.tex != tex) continue;
                    float k = (p.age + delta) / p.life;
                    float a = Math.min(1, Math.min(k * 6, (1 - k) * 2.5f));
                    if (a <= 0) continue;
                    double x = p.px + (p.x - p.px) * delta, y = p.py + (p.y - p.py) * delta, z = p.pz + (p.z - p.pz) * delta;
                    r.sprite(b, x, y, z, p.size, p.angle + p.spin * delta, Col.alpha(p.color, a));
                }
            });
        }
    }
}
