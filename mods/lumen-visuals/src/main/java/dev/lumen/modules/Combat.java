package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.entity.*;
import net.minecraft.sound.*;
import net.minecraft.util.math.*;

public final class Combat {
    private Combat() {}

    public static class TargetMark extends Module {
        final Setting.Mode type = mode("Вид", "Кольцо", "Призраки", "Маркер");
        final Setting.Num speed = num("Скорость", 1, 0.2, 3, 0.1);
        final Setting.Num size = num("Размер", 1, 0.5, 2, 0.05);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        private LivingEntity shown;
        private boolean friend;
        private int col(float o) { return friend ? Friends.COLOR : color.get(o); }
        private float fade;
        private long last;
        TargetMark() { super("Метка цели", Category.COMBAT, "Эффект вокруг того, кого ты ударил"); on(); }
        @Override public void onDisable() { shown = null; fade = 0; }
        @Override public void render3D(R3 r, float delta) {
            long now = System.nanoTime();
            float dt = Math.min(.1f, (now - last) / 1e9f);
            last = now;
            boolean act = Target.active();
            if (act) shown = Target.entity;
            fade = Col.approach(fade, act ? 1 : 0, 9, dt);
            if (shown == null || fade < 0.02f || shown.isRemoved()) { shown = null; return; }
            friend = Modules.FRIENDS.enabled && Friends.is(shown);
            Vec3d p = shown.getLerpedPos(delta);
            double t = now / 1e9 * speed.value;
            float w = shown.getWidth() * 0.75f * size.f(), h = shown.getHeight();
            if (type.is(0)) ring(r, p, t, w, h);
            else if (type.is(1)) ghosts(r, p, t, w, h);
            else r.sprites(R3.tex("marker"), true, b -> r.sprite(b, p.x, p.y + h / 2, p.z, w * (1.25f + .12f * (float) Math.sin(t * 4)), (float) (Math.sin(t) * Math.PI), Col.alpha(col(0), fade)));
        }
        private void ring(R3 r, Vec3d p, double t, float w, float h) {
            double y = p.y + (Math.sin(t * 2.4) * .5 + .5) * h, tail = -Math.cos(t * 2.4) * h * .35;
            r.shape(VertexFormat.DrawMode.TRIANGLE_STRIP, true, b -> {
                for (int i = 0; i <= 72; i++) {
                    double a = i / 72.0 * Math.PI * 2, x = p.x + Math.cos(a) * w, z = p.z + Math.sin(a) * w;
                    int c = col(i / 72f);
                    r.v(b, x, y, z, Col.alpha(c, .75f * fade));
                    r.v(b, x, y + tail, z, Col.alpha(c, 0));
                }
            });
            r.shape(VertexFormat.DrawMode.DEBUG_LINE_STRIP, true, b -> {
                for (int i = 0; i <= 72; i++) {
                    double a = i / 72.0 * Math.PI * 2;
                    r.v(b, p.x + Math.cos(a) * w, y, p.z + Math.sin(a) * w, Col.alpha(col(i / 72f), fade));
                }
            });
        }
        private void ghosts(R3 r, Vec3d p, double t, float w, float h) {
            r.sprites(R3.tex("glow"), true, b -> {
                for (int g = 0; g < 3; g++) for (int i = 0; i < 26; i++) {
                    double a = t * 4 - i * .075 + g * Math.PI * 2 / 3;
                    double y = p.y + h * (.5 + .38 * Math.sin(t * 2 - i * .05 + g * 2.1));
                    float k = 1 - i / 26f;
                    r.sprite(b, p.x + Math.cos(a) * w, y, p.z + Math.sin(a) * w, (.08f + .2f * k) * size.f(), 0, Col.alpha(col(g / 3f), k * fade * .8f));
                }
            });
        }
    }

    public static class HitParticles extends Module {
        final Setting.Mode type = mode("Вид", Fx.NAMES);
        final Setting.Num count = num("Количество", 14, 2, 60, 1);
        final Setting.Num size = num("Размер", 0.14, 0.04, 0.5, 0.01);
        final Setting.Num power = num("Разлёт", 0.22, 0.05, 0.8, 0.01);
        final Setting.Bool physics = bool("Отскок от блоков", true);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        HitParticles() { super("Частицы удара", Category.COMBAT, "Вспышка частиц при ударе"); type.def(2); on(); }
        @Override public void onAttack(Entity e) { burst(e, type.index, count.i(), size.f(), power.f(), physics.value, color); }
    }

    static void burst(Entity e, int tex, int n, float size, float power, boolean physics, Setting.Color color) {
        for (int i = 0; i < n; i++) {
            double yaw = Fx.rnd(0, 6.283f), up = Fx.rnd(-1, 1), hz = Math.sqrt(1 - up * up);
            float s = power * Fx.rnd(.4f, 1);
            Fx.P p = Fx.spawn(tex, e.getX(), e.getY() + e.getHeight() * .6, e.getZ(), Math.cos(yaw) * hz * s, up * s + .04, Math.sin(yaw) * hz * s,
                size * Fx.rnd(.7f, 1.3f), (int) Fx.rnd(25, 55), color.get((float) i / n));
            p.gravity = .007f;
            p.collide = physics;
        }
    }

    public static class HitBubble extends Module {
        record Bubble(Vec3d pos, Vec3d right, Vec3d up, long time) {}
        private final List<Bubble> list = new ArrayList<>();
        final Setting.Num size = num("Размер", 0.9, 0.3, 2.5, 0.1);
        final Setting.Num time = num("Длительность, с", 0.7, 0.2, 2, 0.1);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        HitBubble() { super("Волна удара", Category.COMBAT, "Расходящееся кольцо в точке удара"); }
        @Override public void onAttack(Entity e) {
            var cam = mc.gameRenderer.getCamera().getRotation();
            var a = new org.joml.Vector3f(1, 0, 0).rotate(cam);
            var b = new org.joml.Vector3f(0, 1, 0).rotate(cam);
            Vec3d from = mc.player.getEyePos(), c = e.getBoundingBox().getCenter();
            Vec3d hit = e.getBoundingBox().raycast(from, from.add(mc.player.getRotationVec(1).multiply(6))).orElse(c);
            list.add(new Bubble(hit, new Vec3d(a), new Vec3d(b), System.nanoTime()));
        }
        @Override public void render3D(R3 r, float delta) {
            long now = System.nanoTime();
            list.removeIf(b -> (now - b.time) / 1e9 > time.value);
            for (Bubble q : list) {
                float k = (float) ((now - q.time) / 1e9 / time.value), out = size.f() * (1 - (float) Math.pow(1 - k, 3)), in = out * (.5f + .5f * k);
                r.shape(VertexFormat.DrawMode.TRIANGLE_STRIP, true, b -> {
                    for (int i = 0; i <= 60; i++) {
                        double a = i / 60.0 * Math.PI * 2;
                        Vec3d d = q.right.multiply(Math.cos(a)).add(q.up.multiply(Math.sin(a))), o = q.pos.add(d.multiply(out)), n = q.pos.add(d.multiply(in));
                        int c = color.get(i / 60f);
                        r.v(b, o.x, o.y, o.z, Col.alpha(c, 1 - k));
                        r.v(b, n.x, n.y, n.z, Col.alpha(c, 0));
                    }
                });
            }
        }
    }

    public static class DamageNumbers extends Module {
        record Num(Vec3d pos, String text, boolean heal, long time) {}
        private final List<Num> list = new ArrayList<>();
        final Setting.Num size = num("Размер", 1, 0.5, 2.5, 0.1);
        final Setting.Bool heal = bool("Показывать лечение", true);
        final Setting.Color color = color("Цвет", 0xFFFF6B7D, false);
        private LivingEntity watched;
        private float health;
        DamageNumbers() { super("Числа урона", Category.COMBAT, "Всплывающий урон по цели"); on(); }
        @Override public void tick() {
            LivingEntity e = Target.active() ? Target.entity : null;
            if (e == null) { watched = null; return; }
            float now = e.getHealth() + e.getAbsorptionAmount();
            if (e == watched) check(e, now);
            watched = e; health = now;
        }
        private void check(LivingEntity e, float now) {
            float d = now - health;
            if (Math.abs(d) < .1f || d > 0 && !heal.value) return;
            // сдвиг к игроку, чтобы модель цели не закрывала число
            Vec3d at = new Vec3d(e.getX(), e.getY() + e.getHeight() * Fx.rnd(.7f, 1), e.getZ());
            Vec3d to = mc.player.getEyePos().subtract(at).normalize().multiply(e.getWidth() * .9);
            list.add(new Num(at.add(to).add(Fx.rnd(-.35f, .35f), 0, Fx.rnd(-.35f, .35f)),
                (d > 0 ? "+" : "-") + String.format(Locale.ROOT, "%.1f", Math.abs(d)), d > 0, System.nanoTime()));
        }
        @Override public void onKill(Entity e) { if (e == watched) check((LivingEntity) e, 0); watched = null; }
        @Override public void render3D(R3 r, float delta) {
            long now = System.nanoTime();
            list.removeIf(n -> now - n.time > 1.2e9);
            for (Num n : list) {
                float k = (now - n.time) / 1.2e9f, pop = k < .12f ? k / .12f : 1;
                r.text(n.text, n.pos.x, n.pos.y + k * .8, n.pos.z, .035f * size.f() * pop, Col.alpha(n.heal ? 0xFF5CF29A : color.get(), Math.min(1, (1 - k) * 2)));
            }
        }
    }

    public static class KillEffect extends Module {
        final Setting.Mode type = mode("Вид", "Молния", "Взрыв", "Душа", "Всё сразу", "Сердца", "Фейерверк");
        final Setting.Mode tex = mode("Частицы", Fx.NAMES);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        KillEffect() { super("Эффект убийства", Category.COMBAT, "Молния или взрыв частиц после победы"); on(); }
        @Override public void onKill(Entity e) {
            boolean all = type.is(3);
            if (all || type.is(0)) {
                var bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, mc.world);
                bolt.setCosmetic(true);
                bolt.setId(-1_000_000 - mc.world.random.nextInt(1_000_000));
                bolt.refreshPositionAfterTeleport(e.getX(), e.getY(), e.getZ());
                mc.world.addEntity(bolt);
            }
            if (type.is(4)) for (int i = 0; i < 60; i++) {
                double a = i * .105, k = .16 * Math.pow(Math.sin(a), 3), v = (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a)) / 100, yaw = Math.toRadians(mc.player.getYaw());
                Fx.spawn(3, e.getX(), e.getY() + 1.6, e.getZ(), k * Math.cos(yaw), v, k * Math.sin(yaw), .12f, 45, 0xFFFF5F8F).drag = .93f;
            }
            if (type.is(5)) for (int s = 0; s < 3; s++) {
                double x = e.getX() + Fx.rnd(-1.5f, 1.5f), y = e.getY() + 3 + s * .8, z = e.getZ() + Fx.rnd(-1.5f, 1.5f);
                int col = Col.hsb(s / 3f + Fx.rnd(0, .2f), .65f, 1);
                for (int i = 0; i < 45; i++) {
                    double u = 1 - 2 * (i + .5) / 45, q = Math.sqrt(1 - u * u), a = i * 2.4;
                    Fx.P p = Fx.spawn(1, x, y, z, Math.cos(a) * q * .22, u * .22, Math.sin(a) * q * .22, .12f, 30 + i % 12, col);
                    p.gravity = .006f; p.drag = .92f;
                }
            }
            if (all || type.is(1)) burst(e, tex.index, 70, .18f, .5f, true, color);
            if (all || type.is(2)) for (int i = 0; i < 60; i++) {
                double a = i * .5, w = .7 * (1 - i / 60.0);
                Fx.spawn(tex.index, e.getX() + Math.cos(a) * w, e.getY() + i * .035, e.getZ() + Math.sin(a) * w, 0, .05 + i * .0012, 0, .13f, 40 + i / 3, color.get(i / 60f)).drag = .99f;
            }
        }
    }

    /** Меняет цвет текстуры, которой игра подсвечивает получивших урон. */
    public static class HitColor extends Module {
        final Setting.Color color = color("Цвет", 0xB2FF3D6E, true);
        private static final int VANILLA = 0xB2FF0000;
        private int applied = VANILLA;
        HitColor() { super("Цвет урона", Category.COMBAT, "Перекрашивает красную вспышку мобов и игроков"); }
        /** Вызывается каждый кадр: возвращает стандартный цвет после выключения. */
        public void update() {
            int c = enabled ? color.get() : VANILLA;
            if (c == applied) return;
            applied = c;
            var tex = ((dev.lumen.mixin.OverlayTextureAccessor) mc.gameRenderer.getOverlayTexture()).lumen$texture();
            NativeImage img = tex.getImage();
            if (img == null) return;
            // в текстуре альфа обратная: 0xB2 = 30% окраски
            int argb = c & 0xFFFFFF | (enabled ? 255 - Math.round((c >>> 24) * .7f) : 0xB2) << 24;
            for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setColorArgb(x, y, argb);
            com.mojang.blaze3d.systems.RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE1);
            tex.upload();
            com.mojang.blaze3d.systems.RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
        }
    }

    public static class Crosshair extends Module {
        final Setting.Mode style = mode("Вид", "Обычный", "Нарисованный");
        final Setting.Grid grid = add(new Setting.Grid("Рисуй мышкой по клеточкам", "..###..", ".#...#.", "#.....#", "#..#..#", "#.....#", ".#...#.", "..###..").when(() -> style.is(1)));
        final Setting.Num cell = add(new Setting.Num("Размер клетки", 1, .5, 3, .25).when(() -> style.is(1)));
        final Setting.Num gap = num("Отступ", 3, 0, 12, 0.5);
        final Setting.Num length = num("Длина", 4, 1, 15, 0.5);
        final Setting.Num thick = num("Толщина", 1, 0.5, 4, 0.5);
        final Setting.Bool dot = bool("Точка", true);
        final Setting.Bool dynamic = bool("Расширять при перезарядке", true);
        final Setting.Bool outline = bool("Обводка", true);
        final Setting.Bool hit = bool("Отметка попадания", true);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        final Setting.Color aim = color("Цвет при наведении", 0xFFFF5F6E, false);
        private float spread;
        private long hitAt;
        Crosshair() { super("Прицел", Category.COMBAT, "Свой прицел вместо стандартного"); }
        public boolean active() { return enabled && mc.options.getPerspective().isFirstPerson(); }
        @Override public void onAttack(Entity e) { hitAt = System.currentTimeMillis(); }
        @Override public void render2D(DrawContext c, float delta) {
            if (!active() || mc.player.isSpectator()) return;
            float want = dynamic.value ? (1 - mc.player.getAttackCooldownProgress(delta)) * 6 : 0;
            spread += (want - spread) * .35f;
            float cx = c.getScaledWindowWidth() / 2f, cy = c.getScaledWindowHeight() / 2f, g = gap.f() + spread, l = length.f(), t = thick.f();
            boolean on = mc.targetedEntity instanceof LivingEntity le && !le.isInvisibleTo(mc.player);
            int col = on ? aim.get() : color.get();
            if (style.is(1)) {
                float q = cell.f(), o = q * Setting.Grid.N / 2;
                for (int pass = 0; pass < 2; pass++) for (int i = 0; i < grid.cells.length; i++) if (grid.cells[i]) {
                    float px = cx - o + i % Setting.Grid.N * q, py = cy - o + i / Setting.Grid.N * q;
                    if (pass == 1) R2.rect(c, px, py, q, q, col); else if (outline.value) R2.rect(c, px - .5f, py - .5f, q + 1, q + 1, 0xB0000000);
                }
            } else {
            part(c, cx - g - l, cy - t / 2, l, t, col);
            part(c, cx + g, cy - t / 2, l, t, col);
            part(c, cx - t / 2, cy - g - l, t, l, col);
            part(c, cx - t / 2, cy + g, t, l, col);
            if (dot.value) part(c, cx - t / 2, cy - t / 2, t, t, col);
            }
            float k = (System.currentTimeMillis() - hitAt) / 250f;
            if (hit.value && k < 1) {
                c.getMatrices().push();
                c.getMatrices().translate(cx, cy, 0);
                c.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45));
                int hc = Col.alpha(0xFFFFFFFF, 1 - k);
                float o = 4 + k * 3;
                R2.rect(c, o, -.5f, 4, 1, hc); R2.rect(c, -o - 4, -.5f, 4, 1, hc);
                R2.rect(c, -.5f, o, 1, 4, hc); R2.rect(c, -.5f, -o - 4, 1, 4, hc);
                c.getMatrices().pop();
            }
        }
        private void part(DrawContext c, float x, float y, float w, float h, int col) {
            if (outline.value) R2.rect(c, x - .5f, y - .5f, w + 1, h + 1, Col.alpha(0xB0000000, (col >>> 24) / 255f));
            R2.rect(c, x, y, w, h, col);
        }
    }
}
