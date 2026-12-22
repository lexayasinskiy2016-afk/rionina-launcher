package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import java.util.*;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;

/** Косметика своего персонажа. Видна только тебе. */
public final class Players {
    private Players() {}

    public abstract static class Cosmetic extends Module {
        Cosmetic(String n, String d) { super(n, Category.PLAYER, d); }
        boolean first() { return mc.options.getPerspective().isFirstPerson(); }
        boolean shown() { return !first() && !mc.player.isInvisible() && !mc.player.isSpectator(); }
        /** Точка над головой с учётом приседания и плавания. */
        Vec3d head(float d) {
            Vec3d p = mc.player.getLerpedPos(d);
            return p.add(0, mc.player.getHeight() * (Modules.SIZE.enabled ? Modules.SIZE.size.value : 1), 0);
        }
        boolean lying() { return mc.player.isInSwimmingPose() || mc.player.isGliding() || mc.player.isSleeping(); }
    }

    public static class ChinaHat extends Cosmetic {
        final Setting.Num radius = num("Радиус", 0.6, 0.3, 1.2, 0.05);
        final Setting.Num height = num("Высота", 0.28, 0.1, 0.7, 0.02);
        final Setting.Color color = color("Цвет", 0xB0FFFFFF, true);
        ChinaHat() { super("Китайская шляпа", "Конус с переливом на голове"); on(); }
        @Override public void render3D(R3 r, float d) {
            if (!shown() || lying()) return;
            Vec3d p = head(d);
            r.shape(VertexFormat.DrawMode.TRIANGLES, false, b -> {
                for (int i = 0; i < 64; i++) {
                    r.v(b, p.x, p.y + height.value, p.z, color.get(i / 64f));
                    rim(r, b, p, i, .65f); rim(r, b, p, i + 1, .65f);
                }
            });
            r.shape(VertexFormat.DrawMode.DEBUG_LINE_STRIP, false, b -> { for (int i = 0; i <= 64; i++) rim(r, b, p, i, 3); });
        }
        private void rim(R3 r, net.minecraft.client.render.BufferBuilder b, Vec3d p, int i, float a) {
            double an = i / 64.0 * Math.PI * 2;
            int c = color.get(i / 64f);
            r.v(b, p.x + Math.cos(an) * radius.value, p.y, p.z + Math.sin(an) * radius.value, a > 1 ? c | 0xFF000000 : Col.alpha(c, a));
        }
    }

    public static class Halo extends Cosmetic {
        final Setting.Num radius = num("Радиус", 0.32, 0.15, 0.8, 0.01);
        final Setting.Num height = num("Высота", 0.25, 0, 0.8, 0.05);
        final Setting.Color color = color("Цвет", 0xFFFFE08A, false);
        Halo() { super("Нимб", "Светящийся обруч над головой"); }
        @Override public void render3D(R3 r, float d) {
            if (!shown() || lying()) return;
            Vec3d p = head(d);
            double y = p.y + height.value + Math.sin(System.nanoTime() / 6e8) * .03;
            r.sprites(R3.tex("glow"), true, b -> {
                for (int i = 0; i < 70; i++) {
                    double a = i / 70.0 * Math.PI * 2;
                    r.sprite(b, p.x + Math.cos(a) * radius.value, y, p.z + Math.sin(a) * radius.value, .075f, 0, Col.alpha(color.get(i / 70f), .75f));
                }
            });
        }
    }

    public static class Trail extends Cosmetic {
        record Point(Vec3d pos, long time) {}
        private final ArrayDeque<Point> pts = new ArrayDeque<>();
        final Setting.Num length = num("Длина, с", 0.6, 0.1, 3, 0.1);
        final Setting.Num height = num("Высота", 1, 0.1, 1, 0.05);
        final Setting.Color color = color("Цвет", 0x90FFFFFF, true);
        Trail() { super("След", "Лента, которая тянется за тобой"); on(); }
        @Override public void onDisable() { pts.clear(); }
        @Override public void render3D(R3 r, float d) {
            long now = System.nanoTime();
            Vec3d p = mc.player.getLerpedPos(d);
            if (!pts.isEmpty() && pts.peekLast().pos.squaredDistanceTo(p) > 64) pts.clear();
            if (pts.isEmpty() || pts.peekLast().pos.squaredDistanceTo(p) > 1e-4) pts.add(new Point(p, now));
            while (!pts.isEmpty() && (now - pts.peek().time) / 1e9 > length.value) pts.poll();
            if (!shown() || pts.size() < 2) return;
            float h = mc.player.getHeight() * height.f();
            r.shape(VertexFormat.DrawMode.TRIANGLE_STRIP, false, b -> {
                for (Point q : pts) {
                    float k = 1 - (float) ((now - q.time) / 1e9 / length.value);
                    int c = Col.alpha(color.get(k * .6f), k);
                    r.v(b, q.pos.x, q.pos.y + .02, q.pos.z, c);
                    r.v(b, q.pos.x, q.pos.y + h, q.pos.z, c);
                }
            });
        }
    }

    public static class JumpCircles extends Cosmetic {
        record Circle(Vec3d pos, long time) {}
        private final List<Circle> list = new ArrayList<>();
        private boolean ground;
        final Setting.Num size = num("Размер", 1.4, 0.5, 4, 0.1);
        final Setting.Num time = num("Длительность, с", 1.2, 0.3, 4, 0.1);
        final Setting.Bool land = bool("При приземлении", false);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        JumpCircles() { super("Круги прыжка", "Кольцо на земле при прыжке"); on(); }
        @Override public void tick() {
            boolean g = mc.player.isOnGround();
            if (ground && !g && mc.player.getVelocity().y > 0 || land.value && !ground && g)
                list.add(new Circle(new Vec3d(mc.player.getX(), (ground ? mc.player.prevY : mc.player.getY()) + .03, mc.player.getZ()), System.nanoTime()));
            ground = g;
        }
        @Override public void render3D(R3 r, float d) {
            long now = System.nanoTime();
            list.removeIf(c -> (now - c.time) / 1e9 > time.value);
            for (Circle q : list) {
                float k = (float) ((now - q.time) / 1e9 / time.value), out = size.f() * (1 - (float) Math.pow(1 - k, 4)), a = (1 - k) * (1 - k);
                for (int side = 0; side < 2; side++) {
                    float in = out * (side == 0 ? .55f : 1.12f);
                    r.shape(VertexFormat.DrawMode.TRIANGLE_STRIP, true, b -> {
                        for (int i = 0; i <= 72; i++) {
                            double an = i / 72.0 * Math.PI * 2 + k * 2;
                            int c = color.get(i / 72f);
                            r.v(b, q.pos.x + Math.cos(an) * out, q.pos.y, q.pos.z + Math.sin(an) * out, Col.alpha(c, a));
                            r.v(b, q.pos.x + Math.cos(an) * in, q.pos.y, q.pos.z + Math.sin(an) * in, Col.alpha(c, 0));
                        }
                    });
                }
            }
        }
    }

    public static class Wings extends Cosmetic {
        private static final float[][] SHAPE = {{.05f, .1f}, {.35f, .5f}, {.8f, .72f}, {1.25f, .62f}, {1.1f, .3f}, {.95f, .05f}, {.75f, -.2f}, {.5f, -.4f}, {.3f, -.55f}, {.12f, -.35f}};
        final Setting.Num size = num("Размер", 1, 0.4, 2, 0.1);
        final Setting.Num speed = num("Скорость взмаха", 1, 0.2, 4, 0.1);
        final Setting.Color color = color("Цвет", 0xA0FFFFFF, true);
        final Setting.Mode type = mode("Вид", "Светящиеся", "Из картинки");
        final Setting.Image image = add(new Setting.Image("Картинка правого крыла").when(() -> type.is(1)));
        @Override public void onFile() { type.index = 1; enabled = true; }
        Wings() { super("Крылья", "Светящиеся крылья за спиной"); }
        @Override public void render3D(R3 r, float d) {
            if (!shown() || lying()) return;
            PlayerEntity pl = mc.player;
            double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(d, pl.prevBodyYaw, pl.bodyYaw));
            Vec3d back = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw)), side = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3d o = pl.getLerpedPos(d).add(back.multiply(.17)).add(0, pl.getHeight() * .68, 0);
            double flap = .55 + .35 * Math.sin(System.nanoTime() / 1e9 * speed.value * (pl.isOnGround() ? 2.5 : 7));
            for (int s = -1; s <= 1; s += 2) {
                Vec3d dir = side.multiply(s * Math.cos(flap)).add(back.multiply(Math.sin(flap)));
                var img = type.is(1) ? CustomImages.get(image.value) : null;
                if (img != null) {
                    double ww = 1.3 * size.value, hh = ww * img.h() / img.w();
                    Vec3d far = o.add(dir.multiply(ww));
                    int c = color.theme ? -1 : color.own() | 0xFF000000;
                    r.sprites(img.id(), false, b -> {
                        r.vt(b, o.x, o.y + hh * .55, o.z, 0, 0, c); r.vt(b, o.x, o.y - hh * .45, o.z, 0, 1, c);
                        r.vt(b, far.x, far.y - hh * .45, far.z, 1, 1, c); r.vt(b, far.x, far.y + hh * .55, far.z, 1, 0, c);
                    });
                    continue;
                }
                r.shape(VertexFormat.DrawMode.TRIANGLES, true, b -> {
                    for (int i = 0; i < SHAPE.length; i++) {
                        r.v(b, o.x, o.y, o.z, Col.alpha(color.get(), .35f));
                        wing(r, b, o, dir, i, .9f); wing(r, b, o, dir, (i + 1) % SHAPE.length, .9f);
                    }
                });
                r.shape(VertexFormat.DrawMode.DEBUG_LINES, true, b -> {
                    for (int i = 0; i < SHAPE.length; i++) {
                        wing(r, b, o, dir, i, 1); wing(r, b, o, dir, (i + 1) % SHAPE.length, 1);
                        if (i > 1) { r.v(b, o.x, o.y, o.z, Col.alpha(color.get(), .2f)); wing(r, b, o, dir, i, .8f); }
                    }
                });
            }
        }
        private void wing(R3 r, net.minecraft.client.render.BufferBuilder b, Vec3d o, Vec3d dir, int i, float a) {
            Vec3d p = o.add(dir.multiply(SHAPE[i][0] * size.value)).add(0, SHAPE[i][1] * size.value, 0);
            r.v(b, p.x, p.y, p.z, Col.alpha(color.get(SHAPE[i][0] * .5f), a));
        }
    }

    public static class Orbit extends Cosmetic {
        final Setting.Num count = num("Количество", 3, 1, 8, 1);
        final Setting.Num radius = num("Радиус", 0.9, 0.4, 2, 0.1);
        final Setting.Num speed = num("Скорость", 1, 0.1, 4, 0.1);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        Orbit() { super("Орбита", "Огоньки с хвостами летают вокруг тебя"); }
        @Override public void render3D(R3 r, float d) {
            if (!shown()) return;
            Vec3d p = mc.player.getLerpedPos(d).add(0, mc.player.getHeight() * .55, 0);
            double t = System.nanoTime() / 1e9 * speed.value * 2;
            r.sprites(R3.tex("glow"), true, b -> {
                for (int n = 0; n < count.i(); n++) for (int i = 0; i < 22; i++) {
                    double ph = n * Math.PI * 2 / count.i(), a = t - i * .05 + ph;
                    float k = 1 - i / 22f;
                    r.sprite(b, p.x + Math.cos(a) * radius.value, p.y + Math.sin(a * 2 + ph) * .45, p.z + Math.sin(a) * radius.value, .04f + .12f * k, 0, Col.alpha(color.get((float) n / count.i()), k));
                }
            });
        }
    }

    public static class Aura extends Cosmetic {
        final Setting.Num radius = num("Радиус", 1.2, 0.5, 3, 0.1);
        final Setting.Num sides = num("Лучей", 6, 3, 10, 1);
        final Setting.Color color = color("Цвет", 0xC0FFFFFF, true);
        Aura() { super("Магический круг", "Вращающаяся печать под ногами"); }
        @Override public void render3D(R3 r, float d) {
            if (!shown()) return;
            Vec3d p = mc.player.getLerpedPos(d).add(0, .03, 0);
            double t = System.nanoTime() / 1e9;
            int n = sides.i();
            r.shape(VertexFormat.DrawMode.DEBUG_LINES, true, b -> {
                for (double k : new double[]{1, .92, .5}) for (int i = 0; i < 72; i++) { at(r, b, p, i / 72.0, k, 0); at(r, b, p, (i + 1) / 72.0, k, 0); }
                for (int i = 0; i < n; i++) for (int s = -1; s <= 1; s += 2) {
                    int step = n > 4 ? 2 : 1;
                    at(r, b, p, (double) i / n, .92, t * .5 * s); at(r, b, p, (double) (i + step) / n, .92, t * .5 * s);
                }
            });
            r.shape(VertexFormat.DrawMode.TRIANGLE_FAN, true, b -> {
                r.v(b, p.x, p.y, p.z, 0);
                for (int i = 0; i <= 48; i++) { double a = i / 48.0 * Math.PI * 2; r.v(b, p.x + Math.cos(a) * radius.value, p.y, p.z + Math.sin(a) * radius.value, Col.alpha(color.get(i / 48f), .35f)); }
            });
        }
        private void at(R3 r, net.minecraft.client.render.BufferBuilder b, Vec3d p, double f, double k, double rot) {
            double a = f * Math.PI * 2 + rot;
            r.v(b, p.x + Math.cos(a) * radius.value * k, p.y, p.z + Math.sin(a) * radius.value * k, color.get((float) f));
        }
    }

    public static class StepParticles extends Cosmetic {
        final Setting.Mode type = mode("Вид", Fx.NAMES);
        final Setting.Num count = num("Количество", 2, 1, 8, 1);
        final Setting.Num size = num("Размер", 0.09, 0.03, 0.3, 0.01);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        StepParticles() { super("Частицы шагов", "Частицы вылетают из-под ног на бегу"); }
        @Override public void tick() {
            double dx = mc.player.getX() - mc.player.prevX, dz = mc.player.getZ() - mc.player.prevZ;
            if (dx * dx + dz * dz < .01 || mc.player.isInvisible()) return;
            for (int i = 0; i < count.i(); i++)
                Fx.spawn(type.index, mc.player.getX() + Fx.rnd(-.3f, .3f), mc.player.getY() + Fx.rnd(.05f, .3f), mc.player.getZ() + Fx.rnd(-.3f, .3f),
                    -dx * .2, Fx.rnd(.01f, .05f), -dz * .2, size.f(), (int) Fx.rnd(15, 35), color.get((float) Math.random()));
        }
    }

    public static class Size extends Module {
        public final Setting.Num size = num("Размер", 0.6, 0.3, 2, 0.05);
        Size() { super("Размер модели", Category.PLAYER, "Меняет рост твоей модели, хитбокс прежний"); }
    }
}
