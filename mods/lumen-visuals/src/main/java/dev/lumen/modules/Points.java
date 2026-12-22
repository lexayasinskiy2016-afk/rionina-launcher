package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.util.math.*;

/** Метки: столб света, подпись и стрелка направления. */
public final class Points {
    private Points() {}

    public static class Marks extends Module {
        final Setting.Bool beam = bool("Столб света", true);
        final Setting.Bool label = bool("Подпись с расстоянием", true);
        final Setting.Num scale = num("Размер подписи", 1, 0.6, 2, 0.1);
        final Setting.Num max = num("Не показывать дальше", 0, 0, 10000, 100);
        final Setting.Num arrive = num("Считать, что дошёл, за", 4, 1, 30, 1);
        private Waypoints.Point left;
        Marks() { super("Метки в мире", Category.POINTS, "Столб света и подпись на месте метки"); on(); }

        private boolean visible(Waypoints.Point p) {
            double d = Waypoints.distance(p);
            return p.shown && d >= 0 && (p == Waypoints.active || max.value == 0 || d <= max.value);
        }

        @Override public void tick() {
            var p = Waypoints.active;
            if (p == null || !Waypoints.dim().equals(p.dim)) return;
            double d = Waypoints.distance(p);
            // засчитываем приход, только если сначала был дальше: иначе точка смерти исчезла бы сразу
            if (left != p) { if (d > arrive.value + 2 && mc.player.isAlive()) left = p; return; }
            if (d > arrive.value || p.y != null && Math.abs(p.y - mc.player.getY()) > arrive.value + 6) return;
            Waypoints.active = left = null;
            Achievements.unlock("waypoint");
            Pvp.BANNER.show("Ты на месте", p.name, Waypoints.color(p));
            Client.play(net.minecraft.sound.SoundEvents.ENTITY_PLAYER_LEVELUP, 1.4f, .5f);
        }

        @Override public void render3D(R3 r, float delta) {
            if (!beam.value) return;
            for (var p : Waypoints.list()) {
                Vec3d v = Waypoints.pos(p);
                if (v == null || !visible(p)) continue;
                double dx = v.x - r.cam.x, dz = v.z - r.cam.z, d = Math.hypot(dx, dz);
                if (d < 1.5) continue;
                // далёкий столб рисуем ближе, чтобы его не отрезала дальность прорисовки
                double k = Math.min(1, mc.options.getClampedViewDistance() * 14 / d), x = r.cam.x + dx * k, z = r.cam.z + dz * k;
                double sx = -dz / d, sz = dx / d;
                int c = Waypoints.color(p);
                float a = (float) Math.min(1, (d - 1.5) / 6);
                for (double w : new double[]{.12, .45}) r.shape(VertexFormat.DrawMode.TRIANGLE_STRIP, true, b -> {
                    for (int i = -1; i <= 1; i++) {
                        int col = Col.alpha(c, i == 0 ? a * (w < .2 ? .8f : .35f) : 0);
                        r.v(b, x + sx * w * i, r.cam.y - 120, z + sz * w * i, col);
                        r.v(b, x + sx * w * i, r.cam.y + 200, z + sz * w * i, col);
                    }
                });
            }
        }

        @Override public void render2D(DrawContext c, float delta) {
            if (!label.value) return;
            var placed = new java.util.ArrayList<float[]>();
            for (var p : Waypoints.list()) {
                Vec3d v = Waypoints.pos(p);
                if (v == null || !visible(p)) continue;
                float[] s = R3.project(v, c.getScaledWindowWidth(), c.getScaledWindowHeight());
                if (s == null) continue;
                String d = dist(Waypoints.distance(p));
                float k = scale.f(), w = 20 + R2.width(p.name) + R2.width(d);
                // близкие подписи ставим столбиком
                for (int i = 0; i < placed.size(); i++) {
                    float[] o = placed.get(i);
                    if (Math.abs(o[0] - s[0]) < (o[2] + w * k) / 2 + 2 && Math.abs(o[1] - s[1]) < 15 * k) { s[1] = o[1] - 15.5f * k; i = -1; }
                }
                placed.add(new float[]{s[0], s[1], w * k});
                c.getMatrices().push();
                c.getMatrices().translate(s[0], s[1], 0);
                c.getMatrices().scale(k, k, 1);
                R2.round(c, -w / 2, -7, w, 14, 5, Theme.bg());
                R2.round(c, -w / 2 + 4, -2.5f, 5, 5, 2.5f, Waypoints.color(p));
                R2.text(c, p.name, -w / 2 + 12, -4, 0xFFF1F3FA);
                R2.text(c, d, w / 2 - 4 - R2.width(d), -4, 0xFF949BB0);
                c.getMatrices().pop();
            }
        }
    }

    static String dist(double d) { return d < 1000 ? Math.round(d) + " м" : String.format(java.util.Locale.ROOT, "%.1f км", d / 1000); }

    public static class Navigator extends HudModule {
        public Navigator() { super("Указатель пути", "Стрелка к выбранной метке: куда идти и сколько осталось", 0.5f, 0.12f, Category.POINTS); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            var p = Waypoints.active;
            if (p == null && !edit) return;
            Vec3d v = p == null ? null : Waypoints.pos(p);
            String name = p == null ? "Босс" : p.name, info, hint = "";
            float turn = 0;
            if (p == null) { info = "120 м"; hint = "прямо"; }
            else if (v == null) info = "другое измерение: " + Waypoints.dimName(p.dim);
            else {
                double dx = v.x - mc.player.getX(), dz = v.z - mc.player.getZ();
                turn = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYaw());
                info = dist(Math.hypot(dx, dz));
                hint = Math.abs(turn) < 20 ? "прямо" : Math.abs(turn) > 140 ? "сзади" : turn > 0 ? "направо" : "налево";
                if (p.y != null && p.dim.equals(Waypoints.dim()) && Math.hypot(dx, dz) < 60) {
                    long dy = Math.round(p.y - mc.player.getY());
                    if (Math.abs(dy) > 3) hint += dy > 0 ? ", выше на " + dy : ", ниже на " + -dy;
                }
            }
            String sub = hint.isEmpty() ? info : info + "  •  " + hint;
            w = 38 + Math.max(R2.width(name), R2.width(sub)); h = 28;
            R2.panel(c, x, y, w, h);
            int col = p == null ? Theme.at(0) : Waypoints.color(p);
            if (v != null || p == null) R2.arrow(c, x + 15, y + 14, 8, turn, col); else R2.round(c, x + 11, y + 10, 8, 8, 4, col);
            R2.text(c, name, x + 30, y + 5, Hud.W);
            R2.text(c, sub, x + 30, y + 15.5f, Hud.G);
        }
    }

    public static class Death extends Module {
        final Setting.Bool lead = bool("Сразу вести к месту", true);
        private boolean dead;
        Death() { super("Точка смерти", Category.POINTS, "Сама ставит метку там, где ты умер"); on(); }
        @Override public void tick() {
            boolean now = mc.player.isDead();
            if (now && !dead) {
                Waypoints.list().removeIf(p -> { boolean old = p.death; if (old && Waypoints.active == p) Waypoints.active = null; return old; });
                var p = Waypoints.add("Моя смерть", mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
                p.death = true; p.hue = 0;
                Waypoints.save();
                if (lead.value) Waypoints.active = p;
            }
            dead = now;
        }
    }
}
