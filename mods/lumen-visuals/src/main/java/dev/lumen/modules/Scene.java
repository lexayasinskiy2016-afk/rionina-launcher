package dev.lumen.modules;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import java.util.*;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.*;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.*;

/** Мир и персонаж, версия 1.3. */
public final class Scene {
    private Scene() {}

    public static class NiceSky extends Module {
        final Setting.Bool aurora = bool("Северное сияние ночью", true);
        final Setting.Bool always = add(new Setting.Bool("Сияние и днём", false).when(() -> aurora.value));
        final Setting.Color color = color("Цвет сияния", 0xFF5CF2B0, false);
        public final Setting.Num moon = num("Размер луны", 2.5, 0.5, 6, 0.1);
        public final Setting.Num sun = num("Размер солнца", 1, 0.5, 4, 0.1);
        final Setting.Image image = add(new Setting.Image("Своя картинка неба"));
        final Setting.Bool night = bool("Темнить картинку ночью", true);
        NiceSky() { super("Красивое небо", Category.WORLD, "Сияние, большая луна или твоя картинка вместо неба"); }
        @Override public void onFile() { enabled = true; }

        /** Рисуется сразу после неба: облака, солнце и земля будут поверх. */
        public void render() {
            if (mc.world == null) return;
            float dark = mc.world.getStarBrightness(1) * 2;
            var img = CustomImages.get(image.value);
            if (img == null && !(aurora.value && (always.value || dark > .05f))) return;
            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.disableDepthTest();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (img != null) {
                int v = Math.round(255 * (night.value ? 1 - .7f * Math.min(1, dark) : 1)), c = 0xFF000000 | v * 0x10101;
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
                RenderSystem.setShaderTexture(0, img.id());
                BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
                for (int i = 0; i < 48; i++) for (int j = 0; j < 24; j++) for (int[] k : new int[][]{{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
                    float u = (i + k[0]) / 48f, t = (j + k[1]) / 24f;
                    double yaw = u * Math.PI * 2, p = t * Math.PI;
                    b.vertex((float) (Math.sin(p) * Math.cos(yaw)) * 90, (float) Math.cos(p) * 90, (float) (Math.sin(p) * Math.sin(yaw)) * 90).texture(u, t).color(c);
                }
                BufferRenderer.drawWithGlobalProgram(b.end());
            }
            if (aurora.value && (always.value || dark > .05f)) {
                float a = always.value ? 1 : Math.min(1, dark);
                double time = System.nanoTime() / 1e9 * .25;
                RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE);
                RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
                for (int band = 0; band < 4; band++) {
                    BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
                    int n = Modules.MOBILE.eco() ? 60 : 160;
                    for (int i = 0; i <= n; i++) {
                        double t = i / (double) n, x = (t - .5) * 190, z = -66 + band * 44 + Math.sin(t * 9 + time + band) * 9 + Math.sin(t * 23 - time * 1.7) * 3;
                        double ray = .55 + .45 * Math.sin(t * 60 + time * 3 + band * 2) * Math.sin(t * 17 - time);
                        int col = Col.lerp(color.get(band * .2f), 0xFF9A5CFF, .2f * band);
                        float k = a * (float) (Math.sin(t * Math.PI) * ray) * .55f;
                        b.vertex((float) x, 38 + band * 3, (float) z).color(Col.alpha(col, k));
                        b.vertex((float) x, (float) (38 + band * 3 + 16 + 9 * ray), (float) z - 7).color(Col.lerp(col, 0xFFB45CFF, .6f) & 0xFFFFFF);
                    }
                    BufferRenderer.drawWithGlobalProgram(b.end());
                }
            }
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
        }
    }

    public static class NiceWeather extends Module {
        public final Setting.Bool tint = bool("Цветной дождь и снег", true);
        public final Setting.Color rain = color("Цвет дождя", 0xFFFFFFFF, true);
        final Setting.Bool stars = bool("Падающие звёзды ночью", true);
        final Setting.Bool flies = bool("Светлячки ночью", true);
        private record Star(double x, double y, double z, double dx, double dy, double dz, long at) {}
        private final List<Star> list = new ArrayList<>();
        NiceWeather() { super("Красивая погода", Category.WORLD, "Цветной дождь, звездопад и светлячки"); }
        private boolean night() { return mc.world.getStarBrightness(1) > .15f && !mc.world.isRaining(); }
        @Override public void tick() {
            if (!night()) return;
            Vec3d p = mc.player.getPos();
            if (stars.value && mc.world.random.nextInt(35) == 0) {
                double a = Fx.rnd(0, 6.28f), v = a + Fx.rnd(1, 2);
                list.add(new Star(Math.cos(a) * 70, Fx.rnd(45, 75), Math.sin(a) * 70, Math.cos(v) * 45, -Fx.rnd(14, 26), Math.sin(v) * 45, System.nanoTime()));
            }
            if (flies.value && mc.world.random.nextInt(4) == 0) {
                double x = p.x + Fx.rnd(-14, 14), z = p.z + Fx.rnd(-14, 14);
                int y = mc.world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
                if (Math.abs(y - p.y) > 8) return;
                Fx.P f = Fx.spawn(0, x, y + Fx.rnd(.3f, 2), z, Fx.rnd(-.02f, .02f), Fx.rnd(-.005f, .012f), Fx.rnd(-.02f, .02f), .09f, 110, 0xFFD8FF6B);
                f.sway = true; f.drag = .99f;
            }
        }
        @Override public void render3D(R3 r, float d) {
            long now = System.nanoTime();
            list.removeIf(s -> now - s.at > 900_000_000L);
            if (list.isEmpty()) return;
            r.shape(VertexFormat.DrawMode.TRIANGLES, true, b -> {
                for (Star s : list) {
                    double t = (now - s.at) / 9e8, x = r.cam.x + s.x + s.dx * t, y = r.cam.y + s.y + s.dy * t, z = r.cam.z + s.z + s.dz * t;
                    float a = (float) Math.sin(t * Math.PI);
                    Vec3d dir = new Vec3d(s.dx, s.dy, s.dz).normalize(), side = dir.crossProduct(new Vec3d(x, y, z).subtract(r.cam).normalize()).normalize().multiply(.22);
                    r.v(b, x + side.x, y + side.y, z + side.z, Col.alpha(-1, a)); r.v(b, x - side.x, y - side.y, z - side.z, Col.alpha(-1, a));
                    r.v(b, x - dir.x * 14, y - dir.y * 14, z - dir.z * 14, Theme.at(0) & 0xFFFFFF);
                }
            });
        }
    }

    public static class BreakFx extends Module {
        final Setting.Bool cracks = bool("Светящиеся трещины", true);
        final Setting.Num shards = num("Осколков", 24, 0, 80, 4);
        final Setting.Mode tex = mode("Осколки", Fx.NAMES);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        BreakFx() { super("Разрушение блоков", Category.WORLD, "Светящиеся трещины и цветные осколки"); tex.def(2); }
        public void broke(BlockPos p) {
            for (int i = 0; enabled && i < shards.i(); i++)
                { Fx.P f = Fx.spawn(tex.index, p.getX() + Fx.rnd(.1f, .9f), p.getY() + Fx.rnd(.1f, .9f), p.getZ() + Fx.rnd(.1f, .9f), Fx.rnd(-.1f, .1f), Fx.rnd(.02f, .2f), Fx.rnd(-.1f, .1f), Fx.rnd(.06f, .13f), (int) Fx.rnd(18, 36), color.get(i / shards.f())); f.gravity = .012f; f.collide = true; }
        }
        @Override public void render3D(R3 r, float d) {
            if (!cracks.value || !mc.interactionManager.isBreakingBlock() || !(mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult h) || h.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return;
            float k = Math.max(0, Math.min(1, (mc.interactionManager.getBlockBreakingProgress() + 1) / 10f));
            BlockPos p = h.getBlockPos();
            Direction s = h.getSide();
            Vec3d n = Vec3d.of(s.getVector()), o = Vec3d.ofCenter(p).add(n.multiply(.505));
            Vec3d u = s.getAxis() == Direction.Axis.Y ? new Vec3d(1, 0, 0) : new Vec3d(-n.z, 0, n.x), w = n.crossProduct(u);
            Random rnd = new Random(p.asLong());
            r.shape(VertexFormat.DrawMode.TRIANGLES, true, b -> {
                for (int i = 0; i < 9; i++) {
                    double a = i * .7 + rnd.nextDouble() * .5, x = 0, y = 0;
                    for (int j = 0; j < 4; j++) {
                        double len = .16 * k * (.7 + rnd.nextDouble() * .6), nx = clamp(x + Math.cos(a) * len), ny = clamp(y + Math.sin(a) * len), t = .022 * (1 - j / 5.0);
                        a += (rnd.nextDouble() - .5) * 1.6;
                        Vec3d p0 = o.add(u.multiply(x)).add(w.multiply(y)), p1 = o.add(u.multiply(nx)).add(w.multiply(ny)), q = p1.subtract(p0).normalize().crossProduct(n).multiply(t);
                        int c = Col.alpha(color.get(i / 9f), .9f), e = Col.alpha(color.get(i / 9f), .5f);
                        r.v(b, p0.x + q.x, p0.y + q.y, p0.z + q.z, c); r.v(b, p0.x - q.x, p0.y - q.y, p0.z - q.z, c); r.v(b, p1.x, p1.y, p1.z, e);
                        x = nx; y = ny;
                    }
                }
            });
        }
        private static double clamp(double v) { return Math.max(-.5, Math.min(.5, v)); }
    }

    public static class Festive extends HudModule {
        final Setting.Mode type = mode("Праздник", "По дате", "Новый год", "Хэллоуин");
        final Setting.Bool snow = bool("Снег или искры вокруг", true);
        final Setting.Bool lights = bool("Гирлянда на экране", true);
        Festive() { super("Праздник", "Гирлянда и снег на Новый год, тыквы на Хэллоуин", 0, 0, Category.WORLD); on(); }
        /** 0 = ничего, 1 = Новый год, 2 = Хэллоуин. */
        public int now() {
            if (!enabled) return 0;
            if (type.index > 0) return type.index;
            var d = java.time.LocalDate.now();
            int k = d.getMonthValue() * 100 + d.getDayOfMonth();
            return k >= 1210 || k <= 115 ? 1 : k >= 1020 && k <= 1102 ? 2 : 0;
        }
        @Override public void tick() {
            int t = now();
            if (!snow.value || t == 0 || mc.world.random.nextInt(2) == 0) return;
            Vec3d p = mc.player.getEyePos();
            Fx.P f = Fx.spawn(t == 1 ? 4 : 1, p.x + Fx.rnd(-9, 9), p.y + (t == 1 ? Fx.rnd(3, 7) : Fx.rnd(-1, 3)), p.z + Fx.rnd(-9, 9), 0, t == 1 ? -.05 : .02, 0, .07f, 110, t == 1 ? 0xE0FFFFFF : 0xFFFF8A2B);
            f.drag = 1; f.sway = true; f.collide = t == 1;
        }
        @Override public void draw(net.minecraft.client.gui.DrawContext c, float x, float y, float dt, boolean edit) {
            w = 1; h = 1;
            if (lights.value) garland(c, 0, 0, c.getScaledWindowWidth());
        }
        public void garland(net.minecraft.client.gui.DrawContext c, float x, float y, float width) {
            int t = now();
            if (t == 0) return;
            int[] col = t == 1 ? new int[]{0xFFFF4D5E, 0xFF5CF29A, 0xFFFFD24D, 0xFF5CB8FF} : new int[]{0xFFFF8A2B, 0xFF9A5CFF, 0xFF7CDB3A};
            int n = Math.max(4, Math.round(width / 16));
            for (int i = 0; i < n * 4; i++) {
                float t0 = i / 4f % 4 / 4, y0 = y + (float) Math.sin(t0 * Math.PI) * 6;
                R2.round(c, x + i * width / n / 4, y0, width / n / 4 + .6f, .8f, .4f, 0xFF2E5B3C);
            }
            for (int i = 0; i < n; i++) {
                float t0 = (i + .5f) % 4 / 4, bx = x + (i + .5f) * width / n, by = y + (float) Math.sin(t0 * Math.PI) * 6 + 1;
                float on = .45f + .55f * (float) Math.max(0, Math.sin(System.nanoTime() / 4e8 + i * 1.7));
                int k = col[i % col.length];
                if (t == 2 && i % 4 == 2) { c.getMatrices().push(); c.getMatrices().translate(bx - 5, by, 0); c.getMatrices().scale(.65f, .65f, 1); c.drawItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.JACK_O_LANTERN), 0, 0); c.getMatrices().pop(); continue; }
                R2.glow(c, bx - 1.6f, by, 3.2f, 4.5f, 1.6f, 4 * on, Col.alpha(k, on * .7f), Col.alpha(k, on * .7f));
                R2.round(c, bx - 1.6f, by, 3.2f, 4.5f, 1.6f, Col.lerp(0xFF30343F, k, on));
            }
        }
    }

    // ---------- персонаж ----------

    public static class Footprints extends Players.Cosmetic {
        final Setting.Num life = num("Сколько секунд видны", 8, 2, 30, 1);
        final Setting.Num size = num("Размер", 1, 0.5, 2, 0.1);
        final Setting.Color color = color("Цвет", 0xE0FFFFFF, true);
        private record Print(double x, double y, double z, double yaw, long at) {}
        private final Deque<Print> list = new ArrayDeque<>();
        private Vec3d last = Vec3d.ZERO;
        private boolean left;
        Footprints() { super("Следы на земле", "Светящиеся отпечатки, которые медленно гаснут"); }
        @Override public void onDisable() { list.clear(); }
        @Override public void tick() {
            list.removeIf(p -> System.currentTimeMillis() - p.at > life.value * 1000);
            Vec3d p = mc.player.getPos();
            if (p.squaredDistanceTo(last) > 400) last = p;
            if (!mc.player.isOnGround() || Math.hypot(p.x - last.x, p.z - last.z) < .65) return;
            double yaw = Math.atan2(p.z - last.z, p.x - last.x), k = left ? .14 : -.14;
            left = !left;
            last = p;
            if (list.size() > 300) list.poll();
            list.add(new Print(p.x - Math.sin(yaw) * k, p.y + .015 + (list.size() % 5) * .001, p.z + Math.cos(yaw) * k, yaw, System.currentTimeMillis()));
        }
        @Override public void render3D(R3 r, float d) {
            long now = System.currentTimeMillis();
            r.shape(VertexFormat.DrawMode.TRIANGLES, true, b -> {
                for (Print p : list) {
                    float a = Math.max(0, 1 - (now - p.at) / (life.f() * 1000));
                    int c = Col.alpha(color.get((float) (p.x + p.z) * .05f), a);
                    oval(r, b, p, .05, .105, .062, c);
                    oval(r, b, p, -.11, .055, .045, c);
                }
            });
        }
        private void oval(R3 r, BufferBuilder b, Print p, double off, double len, double wid, int c) {
            double k = size.value, cs = Math.cos(p.yaw), sn = Math.sin(p.yaw), cx = p.x + cs * off * k, cz = p.z + sn * off * k;
            for (int i = 0; i < 14; i++) {
                r.v(b, cx, p.y, cz, c);
                for (int j = i; j <= i + 1; j++) { double a = j * Math.PI / 7, x = Math.cos(a) * len * k, z = Math.sin(a) * wid * k; r.v(b, cx + x * cs - z * sn, p.y, cz + x * sn + z * cs, Col.alpha(c, .55f)); }
            }
        }
    }

    public static class RainbowArmor extends Module {
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        final Setting.Num power = num("Сила цвета", 0.8, 0.1, 1, 0.05);
        /** Сейчас рисуется броня самого игрока. */
        public boolean own;
        private int part;
        RainbowArmor() { super("Радужная броня", Category.PLAYER, "Твоя броня переливается цветами темы"); }
        public int tint(int c) { return Col.lerp(c, c & 0xFF000000 | color.get(part++ % 6 * .12f) & 0xFFFFFF, power.f()); }
        public void begin(boolean v) { own = enabled && v; part = 0; }
    }

    public static class Glint extends Module {
        public final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        public static final net.minecraft.util.Identifier TEX = net.minecraft.util.Identifier.of("lumen", "textures/fx/glint.png");
        public boolean dirty;
        Glint() { super("Цвет зачарования", Category.PLAYER, "Блеск на мечах и броне любого цвета"); }
        public void begin() {
            if (!enabled) return;
            int c = color.get();
            RenderSystem.setShaderTexture(0, TEX);
            RenderSystem.setShaderColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
            dirty = true;
        }
        public void end() { if (dirty) { dirty = false; RenderSystem.setShaderColor(1, 1, 1, 1); } }
    }

    public static class Pet extends Players.Cosmetic {
        final Setting.Mode type = mode("Питомец", "Дракончик", "Призрак", "Пчёлка");
        final Setting.Num size = num("Размер", 1, 0.5, 2, 0.1);
        final Setting.Bool first = bool("Виден от первого лица", true);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        private Vec3d pos, prev;
        private double yaw;
        Pet() { super("Питомец", "Летает рядом с тобой"); }
        @Override public void onEnable() { pos = null; }
        @Override public void tick() {
            double a = Math.toRadians(mc.player.getYaw());
            // справа и чуть впереди, чтобы был в кадре
            Vec3d want = mc.player.getPos().add(-Math.cos(a) * 1.35 - Math.sin(a) * 2.1, 1.75, -Math.sin(a) * 1.35 + Math.cos(a) * 2.1);
            if (pos == null || pos.squaredDistanceTo(want) > 400) pos = want;
            prev = pos;
            pos = pos.add(want.subtract(pos).multiply(.16));
            Vec3d v = pos.subtract(prev);
            double turn = v.horizontalLength() > .04 ? Math.atan2(v.z, v.x) : a + Math.PI / 2 + .35;
            yaw += Math.atan2(Math.sin(turn - yaw), Math.cos(turn - yaw)) * .2;
        }
        @Override public void render3D(R3 r, float d) {
            if (pos == null || prev == null || first() && !first.value || mc.player.isSpectator()) return;
            double t = System.nanoTime() / 1e9;
            Vec3d p = prev.lerp(pos, d).add(0, Math.sin(t * 2.2) * .08, 0);
            int light = Math.max(mc.world.getLightLevel(net.minecraft.world.LightType.BLOCK, BlockPos.ofFloored(p)), mc.world.getLightLevel(net.minecraft.world.LightType.SKY, BlockPos.ofFloored(p)) - mc.world.getAmbientDarkness());
            RenderSystem.depthMask(true);
            r.shape(VertexFormat.DrawMode.QUADS, false, b -> {
                Model m = new Model(r, b, p, yaw, .055 * size.value, .45f + .55f * light / 15f);
                int c = color.get() | 0xFF000000, c2 = Col.lerp(color.get(.35f) | 0xFF000000, -1, .25f), dark = Col.lerp(c, 0xFF000000, .35f);
                double flap = Math.sin(t * (type.is(2) ? 40 : 9));
                if (type.is(0)) {
                    m.box(-3, -2, -2, 3, 2, 2, c); m.box(-2.6, -2.3, -1.4, 2.6, -1.8, 1.4, c2);
                    m.box(2, .5, -1.9, 6, 4.3, 1.9, c); m.box(5.8, .7, -1.3, 7.8, 2.4, 1.3, c2);
                    for (int s = -1; s <= 1; s += 2) {
                        m.box(5.2, 2.6, s * 1.92 - .15, 6.05, 3.7, s * 1.92 + .15, 0xFF14161F); m.box(5.6, 3.1, s * 1.95 - .18, 6.08, 3.5, s * 1.95 + .18, -1);
                        m.box(2.4, 4.1, s * 1.2 - .35, 3.2, 5.9, s * 1.2 + .35, c2);
                        m.box(-2.2, -3.4, s * 1.2 - .5, -1, -1.8, s * 1.2 + .5, dark); m.box(1, -3.4, s * 1.2 - .5, 2.2, -1.8, s * 1.2 + .5, dark);
                        m.wing(-1.8, 1.8, s * 1.8, 1.6, s * 6.5, flap * 3.4, c2, dark);
                    }
                    for (int i = 0; i < 5; i++) { double q = 1.4 - i * .22, z = Math.sin(t * 3 - i * .7) * i * .45; m.box(-4.4 - i * 1.5, -.9 + i * .15, z - q, -2.8 - i * 1.5, -.9 + i * .15 + q * 1.7, z + q, i % 2 == 0 ? c : dark); }
                    for (int i = 0; i < 4; i++) m.box(-2.4 + i * 1.5, 1.9, -.25, -1.6 + i * 1.5, 2.9, .25, c2);
                } else if (type.is(1)) {
                    int w = Col.lerp(-1, c, .22f);
                    m.box(-2.6, -2, -2.6, 2.6, 3.4, 2.6, w); m.box(-2, 3.3, -2, 2, 4.2, 2, w);
                    for (int i = 0; i < 9; i++) { double x = i / 3 * 1.8 - 1.8, z = i % 3 * 1.8 - 1.8, l = 1.4 + Math.sin(t * 4 + i * 1.9) * .7; m.box(x - .8, -2 - l, z - .8, x + .8, -1.9, z + .8, w); }
                    for (int s = -1; s <= 1; s += 2) { m.box(2.5, .9, s * 1.2 - .5, 2.72, 2.4, s * 1.2 + .5, 0xFF1A1D2B); m.box(2.5, .2, s * 1.9 - .4, 2.7, .7, s * 1.9 + .4, 0xFFFF9FBE); m.box(-.3, .2 + flap * .5, s * 3.1 - .7, 1.2, 1.4 + flap * .5, s * 3.1 + .7, w); }
                    m.box(2.5, -.3, -.4, 2.72, .4, .4, 0xFF1A1D2B);
                } else {
                    for (int i = 0; i < 4; i++) m.box(-3 + i * 1.5, -1.8, -1.8, -1.5 + i * 1.5, 1.8, 1.8, i % 2 == 0 ? 0xFFFFC93A : 0xFF33281F);
                    m.box(-3.8, -.3, -.3, -3, .3, .3, 0xFF33281F);
                    for (int s = -1; s <= 1; s += 2) { m.box(2.95, -.1, s * 1 - .4, 3.1, 1, s * 1 + .4, 0xFF14161F); m.box(2.6, 1.7, s * .8 - .15, 3.8, 2.9, s * .8 + .15, 0xFF33281F); m.wing(-1, 1.7, s * .6, 1, s * 4.4, 1.6 + flap * 1.2, 0xFFE8F6FF, 0xFFBFE3FF); }
                }
            });
            RenderSystem.depthMask(false);
            if (type.is(1) || type.is(0)) r.sprites(R3.tex("glow"), true, b -> r.sprite(b, p.x, p.y + .05, p.z, .5f * size.f(), 0, Col.alpha(color.get(), .22f)));
        }

        /** Кубики в осях питомца: x вперёд, y вверх, z вбок. */
        private static class Model {
            final R3 r; final BufferBuilder b; final Vec3d o; final double cs, sn, k; final float light;
            Model(R3 r, BufferBuilder b, Vec3d o, double yaw, double k, float light) { this.r = r; this.b = b; this.o = o; cs = Math.cos(yaw); sn = Math.sin(yaw); this.k = k; this.light = light; }
            void v(double x, double y, double z, int c) { r.v(b, o.x + (x * cs - z * sn) * k, o.y + y * k, o.z + (x * sn + z * cs) * k, c); }
            int shade(int c, float s) { return Col.lerp(0xFF000000, c, s * light); }
            void box(double x0, double y0, double z0, double x1, double y1, double z1, int c) {
                int up = shade(c, 1), dn = shade(c, .55f), sd = shade(c, .82f), fr = shade(c, .7f);
                v(x0, y1, z0, up); v(x0, y1, z1, up); v(x1, y1, z1, up); v(x1, y1, z0, up);
                v(x0, y0, z0, dn); v(x1, y0, z0, dn); v(x1, y0, z1, dn); v(x0, y0, z1, dn);
                for (double z : new double[]{z0, z1}) { v(x0, y0, z, sd); v(x1, y0, z, sd); v(x1, y1, z, sd); v(x0, y1, z, sd); }
                for (double x : new double[]{x0, x1}) { v(x, y0, z0, fr); v(x, y0, z1, fr); v(x, y1, z1, fr); v(x, y1, z0, fr); }
            }
            void wing(double x0, double y, double z0, double x1, double z1, double up, int c, int c2) {
                int a = shade(c, 1), e = shade(c2, .9f);
                double zm = (z0 + z1) / 2;
                v(x0, y, z0, a); v(x1, y, z0, a); v(x1 + .8, y + up * .7, zm, a); v(x0 - 1.2, y + up * .7, zm, e);
                v(x0 - 1.2, y + up * .7, zm, e); v(x1 + .8, y + up * .7, zm, a); v(x1 - .6, y + up, z1, e); v(x0 - 1.8, y + up, z1, e);
            }
        }
    }

    // ---------- камера ----------

    public static class Orbit extends Module {
        final Setting.Num radius = num("Расстояние", 5, 2, 20, 0.5);
        final Setting.Num speed = num("Скорость", 0.4, -2, 2, 0.1);
        final Setting.Num pitch = num("Угол сверху", 18, -20, 80, 1);
        private Perspective before;
        private double angle;
        private long last;
        Orbit() { super("Облёт камерой", Category.CAMERA, "Камера летает вокруг тебя. Только в своём мире"); }
        @Override public void onEnable() {
            if (mc.world == null || !mc.isInSingleplayer()) { enabled = false; if (mc.world != null) Pvp.BANNER.show("Облёт камерой", "работает только в одиночном мире", 0xFFFFC14D); return; }
            before = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            angle = mc.player.getYaw();
            last = System.nanoTime();
        }
        @Override public void onDisable() { if (before != null) mc.options.setPerspective(before); before = null; }
        public boolean active() { return enabled && mc.world != null && mc.isInSingleplayer(); }
        public float yaw() { long now = System.nanoTime(); angle += Math.min(.1, (now - last) / 1e9) * speed.value * 60; last = now; return (float) angle; }
        public float tilt() { return pitch.f(); }
        public float distance() { return radius.f(); }
    }

    public static class NicePhoto extends dev.lumen.core.Action {
        final Setting.Num blur = num("Размытие фона", 1.2, 0, 4, 0.1);
        final Setting.Bool vignette = bool("Затемнить края", true);
        private int state;
        private boolean hud;
        NicePhoto() { super("Красивое фото", Category.CAMERA, "Снимок без интерфейса с размытым фоном"); }
        @Override protected void run() {
            if (mc.world == null || state != 0) return;
            mc.setScreen(null);
            hud = mc.options.hudHidden;
            mc.options.hudHidden = true;
            state = 3;
        }
        /** Конец отрисовки мира. */
        public void frame(Vec3d cam) {
            if (state == 0 || --state > 0) return;
            float focus = mc.options.getPerspective().isFirstPerson() ? -1 : (float) cam.distanceTo(mc.player.getEyePos());
            try { Photo.take(focus, blur.f(), mc.gameRenderer.getFarPlaneDistance(), vignette.value); }
            finally { mc.options.hudHidden = hud; }
            Client.play(net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK.value(), 1.7f, .5f);
            Achievements.unlock("photo");
        }
    }

    public static class Emotes extends Module {
        public static final String[] NAMES = {"Привет", "Танец", "Хлопки", "Дэб", "Зарядка", "Сидеть"};
        final Setting.Bool camera = bool("Показывать от третьего лица", true);
        private int now = -1;
        private long at;
        private Vec3d start;
        private Perspective before;
        Emotes() { super("Эмоции", Category.PLAYER, "Танцы и жесты. Видишь их только ты"); on(); }
        public void play(int i) {
            if (!enabled || mc.player == null) return;
            stop();
            now = i; at = System.currentTimeMillis(); start = mc.player.getPos();
            if (camera.value) { before = mc.options.getPerspective(); mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT); }
            Achievements.unlock("emote");
        }
        public void stop() { now = -1; if (before != null) mc.options.setPerspective(before); before = null; }
        @Override public void onDisable() { stop(); }
        @Override public void onAttack(Entity e) { stop(); }
        @Override public void tick() {
            if (now < 0) return;
            double sec = (System.currentTimeMillis() - at) / 1000.0;
            if (mc.player.getPos().squaredDistanceTo(start) > .15 || mc.player.isDead() || sec > (now == 0 ? 3 : now == 2 || now == 3 ? 4 : now == 5 ? 120 : 12)) stop();
        }
        public boolean active() { return enabled && now >= 0; }
        public void pose(net.minecraft.client.render.entity.model.PlayerEntityModel m) {
            float t = (System.currentTimeMillis() - at) / 1000f, in = Math.min(1, t * 5);
            float s = (float) Math.sin(t * 8), s2 = (float) Math.sin(t * 4);
            var ra = m.rightArm; var la = m.leftArm;
            switch (now) {
                case 0 -> { ra.pitch = 0; ra.roll = in * (2.55f + s * .3f); m.head.roll = .08f * s2; }
                case 1 -> {
                    ra.pitch = -1.2f + s * .8f; la.pitch = -1.2f - s * .8f; ra.roll = .3f; la.roll = -.3f;
                    m.body.yaw = s2 * .25f; m.head.roll = s2 * .2f; m.rightLeg.pitch = s * .45f; m.leftLeg.pitch = -s * .45f;
                    float up = Math.abs(s) * 1.2f; for (var p : new net.minecraft.client.model.ModelPart[]{m.head, m.body, ra, la}) p.pivotY -= up;
                }
                case 2 -> { float q = .55f + .35f * (float) Math.sin(t * 16); ra.pitch = la.pitch = -1.35f * in; ra.yaw = -q; la.yaw = q; ra.roll = la.roll = 0; }
                case 3 -> { ra.pitch = -1.7f * in; ra.yaw = -.9f * in; ra.roll = 0; la.pitch = 0; la.roll = -2.1f * in; m.head.pitch = .7f * in; m.head.yaw = .5f * in; }
                case 4 -> { float q = .5f + .5f * (float) Math.sin(t * 7); ra.pitch = la.pitch = 0; ra.roll = .2f + q * 2.6f; la.roll = -ra.roll; m.rightLeg.roll = q * .4f; m.leftLeg.roll = -q * .4f; m.rightLeg.pitch = m.leftLeg.pitch = 0; }
                default -> {
                    for (var p : new net.minecraft.client.model.ModelPart[]{m.head, m.body, ra, la, m.rightLeg, m.leftLeg}) p.pivotY += 10 * in;
                    m.rightLeg.pitch = m.leftLeg.pitch = -1.45f * in; m.rightLeg.yaw = .25f; m.leftLeg.yaw = -.25f; ra.pitch = la.pitch = -.35f * in;
                }
            }
        }
    }
}
