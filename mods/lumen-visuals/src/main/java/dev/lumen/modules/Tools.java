package dev.lumen.modules;

import com.mojang.text2speech.Narrator;
import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import java.util.*;
import net.minecraft.block.MapColor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.*;
import net.minecraft.client.texture.*;
import net.minecraft.entity.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;

/** Удобство, звук и бой, версия 1.3. */
public final class Tools {
    private Tools() {}

    public static class MiniMap extends HudModule {
        private static final int N = 128;
        private static final Identifier ID = Identifier.of("lumen", "minimap");
        final Setting.Num size = num("Размер", 80, 50, 140, 5);
        final Setting.Num zoom = num("Блоков в ширину", 80, 32, 120, 8);
        final Setting.Bool coords = bool("Координаты под картой", false);
        private NativeImageBackedTexture tex;
        private int row;
        private String dim = "";
        MiniMap() { super("Карта", "Местность вокруг. Игроков и мобов не показывает", 0.99f, 0.02f); }

        @Override public void tick() {
            if (tex == null) { tex = G.dynamicTexture("lumen_minimap", N, N); mc.getTextureManager().registerTexture(ID, tex); }
            NativeImage img = tex.getImage();
            if (!Waypoints.dim().equals(dim)) { dim = Waypoints.dim(); for (int i = 0; i < N * N; i++) img.setColorArgb(i % N, i / N, 0xFF10131C); }
            int px = mc.player.getBlockX() - N / 2, pz = mc.player.getBlockZ() - N / 2;
            for (int k = 0; k < 8; k++, row = (row + 1) % N) {
                int z = pz + row;
                for (int i = 0; i < N; i++) {
                    int x = px + i;
                    img.setColorArgb(x & N - 1, z & N - 1, color(x, z));
                }
            }
            tex.upload();
        }
        private int height(int x, int z) {
            if (!mc.world.getDimension().hasCeiling()) return mc.world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, x, z) - 1;
            // в Незере потолок закрывает всё, поэтому берём пол под игроком
            BlockPos.Mutable p = new BlockPos.Mutable(x, mc.player.getBlockY() + 1, z);
            for (int i = 0; i < 24 && mc.world.getBlockState(p).isAir(); i++) p.move(Direction.DOWN);
            return p.getY();
        }
        private int color(int x, int z) {
            if (!mc.world.isChunkLoaded(x >> 4, z >> 4)) return 0xFF10131C;
            int y = height(x, z), n = mc.world.isChunkLoaded(x >> 4, z - 1 >> 4) ? height(x, z - 1) : y;
            BlockPos p = new BlockPos(x, y, z);
            var s = mc.world.getBlockState(p);
            MapColor c = s.getMapColor(mc.world, p);
            for (int i = 0; i < 4 && c == MapColor.CLEAR; i++) { p = p.down(); s = mc.world.getBlockState(p); c = s.getMapColor(mc.world, p); }
            if (c == MapColor.CLEAR) return 0xFF10131C;
            float k = c == MapColor.WATER_BLUE ? .85f : y > n ? 1 : y < n ? .7f : .86f;
            return Col.lerp(0xFF000000, 0xFF000000 | c.color, k);
        }

        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            w = size.f() + 6; h = size.f() + 6 + (coords.value ? 11 : 0);
            R2.panel(c, x, y, w, h);
            if (tex == null) return;
            float d = dev.lumen.compat.Game.tickDelta(mc.getRenderTickCounter()), s = size.f(), z = zoom.f(), k = s / z;
            Vec3d p = mc.player.getLerpedPos(d);
            float u = (float) ((p.x - z / 2) / N), v = (float) ((p.z - z / 2) / N), x0 = x + 3, y0 = y + 3;
            u -= Math.floor(u); v -= Math.floor(v);
            final float u0 = u, v0 = v, q = z / N;
            var m = c.getMatrices().peek().getPositionMatrix();
            c.draw(vc -> {
                VertexConsumer b = vc.getBuffer(RenderLayer.getGuiTextured(ID));
                b.vertex(m, x0, y0, 0).texture(u0, v0).color(-1); b.vertex(m, x0, y0 + s, 0).texture(u0, v0 + q).color(-1);
                b.vertex(m, x0 + s, y0 + s, 0).texture(u0 + q, v0 + q).color(-1); b.vertex(m, x0 + s, y0, 0).texture(u0 + q, v0).color(-1);
            });
            var a = Waypoints.active;
            Vec3d t = a == null ? null : Waypoints.pos(a);
            if (t != null) {
                double dx = (t.x - p.x) * k, dz = (t.z - p.z) * k, g = Math.min(1, (s / 2 - 4) / Math.max(Math.abs(dx), Math.abs(dz)));
                R2.round(c, (float) (x0 + s / 2 + dx * g - 2.5), (float) (y0 + s / 2 + dz * g - 2.5), 5, 5, 2.5f, Waypoints.color(a));
            }
            R2.arrow(c, x0 + s / 2, y0 + s / 2, 4, mc.player.getYaw(d) + 180, -1);
            R2.small(c, "С", x0 + s / 2 - 2, y0 + 1, Hud.W);
            if (coords.value) { String i = mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ(); R2.small(c, i, x + (w - R2.width(i) * .8f) / 2, y + h - 10, Hud.W); }
        }
    }

    public static class ChestSearch extends Module {
        public String query = "";
        ChestSearch() { super("Поиск в сундуке", Category.CHESTS, "Нужные предметы подсвечиваются, остальные темнеют"); on(); }
        public void slot(DrawContext c, net.minecraft.screen.slot.Slot s) {
            if (!enabled || query.isBlank()) return;
            c.getMatrices().push();
            c.getMatrices().translate(0, 0, 260);
            if (Items2.matches(query, s.getStack())) {
                int k = Theme.at(s.id * .03f);
                R2.rect(c, s.x, s.y, 16, 16, Col.alpha(k, .25f));
                R2.rect(c, s.x - 1, s.y - 1, 18, 1, k); R2.rect(c, s.x - 1, s.y + 16, 18, 1, k); R2.rect(c, s.x - 1, s.y, 1, 16, k); R2.rect(c, s.x + 16, s.y, 1, 16, k);
            } else R2.rect(c, s.x, s.y, 16, 16, 0xA0101219);
            c.getMatrices().pop();
        }
    }
    public static class ShulkerView extends Module {
        ShulkerView() { super("Просмотр шалкера", Category.CHESTS, "Наведи мышку на шалкер и увидишь, что внутри"); on(); }
    }
    public static class ChestMemoryModule extends Module {
        ChestMemoryModule() { super("Память сундуков", Category.CHESTS, "Помнит вещи в сундуках после того, как их откроешь"); on(); }
    }

    public static class Calculator extends Module {
        Calculator() { super("Калькулятор", Category.NOTES, "Напиши в чат =1000/64, другие этого не увидят"); on(); }
    }
    public static class NotesHud extends HudModule {
        NotesHud() { super("Заметки на экране", "Список дел сбоку экрана", 0.01f, 0.72f, Category.NOTES); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            List<String> l = new ArrayList<>();
            for (var n : Notes.notes()) if (!n.done && l.size() < 6) l.add(R2.trim(n.text, 150));
            if (l.isEmpty() && edit) l.add("Построить дом");
            w = 40; h = l.size() * 11 + 7;
            if (l.isEmpty()) return;
            for (String s : l) w = Math.max(w, R2.width(s) + 20);
            R2.panel(c, x, y, w, h);
            for (int i = 0; i < l.size(); i++) { R2.round(c, x + 6, y + 7 + i * 11, 3, 3, 1.5f, Theme.at(i * .1f)); R2.text(c, l.get(i), x + 13, y + 5 + i * 11, Hud.W); }
        }
    }
    public static class Quick extends dev.lumen.core.Action {
        Quick() { super("Быстрое меню", Category.NOTES, "Фразы для чата и эмоции. По умолчанию клавиша B"); key = org.lwjgl.glfw.GLFW.GLFW_KEY_B; }
        @Override protected void run() { if (mc.player != null) mc.setScreen(new dev.lumen.gui.QuickMenu()); }
    }
    public static class Profile extends dev.lumen.core.Action {
        Profile() { super("Моя карточка", Category.FRIENDS, "Скин, победы и достижения. Можно сохранить картинкой"); }
        @Override protected void run() { if (mc.player != null) mc.setScreen(new dev.lumen.gui.ProfileScreen()); }
    }

    public static class Toasts extends HudModule {
        private Achievements.A now;
        private long at;
        Toasts() { super("Достижения", "Плашка за победы, находки и другие успехи", 0.5f, 0.05f, Category.CLIENT); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            w = 150; h = 30;
            float t = (System.currentTimeMillis() - at) / 1000f;
            if (now == null || t > 4) {
                now = Achievements.QUEUE.poll();
                if (now != null) { at = System.currentTimeMillis(); t = 0; Client.play(net.minecraft.sound.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.3f, .4f); }
            }
            Achievements.A a = now != null ? now : edit ? Achievements.ALL.get(0) : null;
            if (a == null) return;
            if (!edit) y -= (1 - Math.min(1, Math.min(t * 5, (4 - t) * 5))) * 60;
            R2.panel(c, x, y, w, h);
            R2.round(c, x + 7, y + 7, 16, 16, 8, Theme.at(0), Theme.at(.4f));
            R2.scaled(c, "!", x + 13.2f, y + 9.5f, 1.3f, -1);
            R2.gradientText(c, a.title(), x + 30, y + 5, 1);
            R2.small(c, a.desc(), x + 30, y + 17, Hud.G);
        }
    }

    // ---------- звук ----------

    public static class BattleMusic extends Module {
        final Setting.Sound file = add(new Setting.Sound("Трек (до 4 минут)"));
        final Setting.Num volume = num("Громкость", 0.5, 0.05, 1, 0.05);
        final Setting.Num hold = num("Затихать через, с", 8, 3, 30, 1);
        private long last;
        BattleMusic() { super("Музыка в бою", Category.COMBAT, "Твой трек играет, пока идёт драка"); }
        @Override public void onFile() { enabled = true; }
        @Override public void onAttack(Entity e) { if (e instanceof LivingEntity) last = System.currentTimeMillis(); }
        @Override public void onDeath() { last = 0; }
        @Override public void onDisable() { Track.stop(); }
        @Override public void tick() {
            Track.prepare(file.value);
            Track.want(System.currentTimeMillis() - last < hold.value * 1000 ? volume.f() : 0);
        }
    }

    public static class Voice extends Module {
        final Setting.Mode type = mode("Голос", "Компьютер", "Мои записи");
        final Setting.Sound kill = add(new Setting.Sound("Убийство").when(() -> type.is(1)));
        final Setting.Sound two = add(new Setting.Sound("Двойное и больше").when(() -> type.is(1)));
        final Setting.Sound pop = add(new Setting.Sound("Тотем").when(() -> type.is(1)));
        final Setting.Num volume = add(new Setting.Num("Громкость записей", .8, .1, 1, .1).when(() -> type.is(1)));
        private int streak;
        private long last;
        public String said = "";
        Voice() { super("Голос", Category.COMBAT, "Говорит «двойное убийство» и «тотем»"); add(new Setting.Button("Проверить", "Послушать", () -> say("Двойное убийство", two))); }
        @Override public void onFile() { type.index = 1; enabled = true; }
        private void say(String s, Setting.Sound f) {
            said = s;
            if (type.is(1)) { CustomSounds.play(f.value, 1, volume.f()); return; }
            net.minecraft.util.Util.getIoWorkerExecutor().execute(() -> { try { dev.lumen.compat.Game.narrate(s); } catch (Throwable e) { dev.lumen.Lumen.LOG.warn("Голос недоступен: {}", e.toString()); } });
        }
        public void totem(boolean own) { if (enabled) say(own ? "Твой тотем" : "Тотем", pop); }
        @Override public void onKill(Entity e) {
            long now = System.currentTimeMillis();
            streak = now - last < 15000 ? streak + 1 : 1;
            last = now;
            say(streak == 1 ? "Убийство" : streak == 2 ? "Двойное убийство" : streak == 3 ? "Тройное убийство" : "Серия " + streak, streak == 1 ? kill : two);
        }
    }

    // ---------- повтор ----------

    public static class Replay extends HudModule {
        private record Shot(long at, EntityRenderState me, EntityRenderState foe, EntityRenderer<?, ?> look, Vec3d a, Vec3d b) {}
        final Setting.Num speed = num("Скорость", 0.5, 0.2, 1, 0.1);
        final Setting.Num back = num("Секунд до победы", 2, 1, 5, 0.5);
        private final ArrayDeque<Shot> rec = new ArrayDeque<>();
        private List<Shot> film = List.of();
        private LivingEntity foe;
        private long killAt, playAt, lastShot;
        Replay() { super("Повтор победы", "Маленький замедленный повтор последнего удара", 0.99f, 0.86f, Category.COMBAT); }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private static EntityRenderState state(Entity e, float d) {
            EntityRenderer r = mc.getEntityRenderDispatcher().getRenderer(e);
            EntityRenderState s = r.createRenderState();
            r.updateRenderState(e, s, d);
            s.displayName = null; s.invisible = false;
            return s;
        }
        @Override public void onAttack(Entity e) { if (e instanceof LivingEntity l && l != foe) { if (killAt == 0) { foe = l; rec.clear(); } } }
        @Override public void onKill(Entity e) { if (e == foe) killAt = System.currentTimeMillis(); }
        @Override public void render3D(R3 r, float d) {
            long now = System.currentTimeMillis();
            if (foe == null || now - lastShot < 25) return;
            lastShot = now;
            if (foe.squaredDistanceTo(mc.player) > 400) { foe = null; rec.clear(); killAt = 0; return; }
            rec.add(new Shot(now, state(mc.player, d), state(foe, d), mc.getEntityRenderDispatcher().getRenderer(foe), mc.player.getLerpedPos(d), foe.getLerpedPos(d)));
            while (rec.size() > 1 && now - rec.peek().at > back.value * 1000 + 900) rec.poll();
            if (killAt != 0 && now - killAt > 800) { film = List.copyOf(rec); playAt = now; foe = null; rec.clear(); killAt = 0; }
        }
        public int frames() { return film.size(); }

        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            w = 140; h = 84;
            if (film.isEmpty()) { if (edit) { R2.panel(c, x, y, w, h); R2.text(c, "Повтор победы", x + 8, y + 7, Hud.W); } return; }
            long len = film.get(film.size() - 1).at - film.get(0).at, t = (long) ((System.currentTimeMillis() - playAt) * speed.value);
            if (t > len) { film = List.of(); return; }
            Shot s = film.get(0);
            for (Shot q : film) if (q.at - film.get(0).at <= t) s = q;
            R2.panel(c, x, y, w, h);
            Shot end = film.get(film.size() - 1);
            Vec3d mid = end.a.add(end.b).multiply(.5), line = end.b.subtract(end.a);
            float turn = (float) Math.toDegrees(Math.atan2(line.z, line.x)), scale = (float) Math.min(24, 100 / Math.max(3, line.horizontalLength() + 1.6));
            c.enableScissor((int) x + 2, (int) y + 2, (int) (x + w) - 2, (int) (y + h) - 2);
            var m = c.getMatrices();
            m.push();
            m.translate(x + w / 2, y + h - 14, 120);
            m.multiplyPositionMatrix(new org.joml.Matrix4f().scaling(scale, scale, -scale));
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-10));
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 + turn));
            c.draw();
            DiffuseLighting.enableGuiDepthLighting();
            render(c, m, mc.getEntityRenderDispatcher().getRenderer(mc.player), s.me, s.a.subtract(mid));
            render(c, m, s.look, s.foe, s.b.subtract(mid));
            c.draw();
            DiffuseLighting.enableGuiDepthLighting();
            m.pop();
            c.disableScissor();
            m.push();
            m.translate(0, 0, 200);
            R2.small(c, "Повтор  x" + speed.text(), x + 8, y + 6, Hud.W);
            R2.round(c, x + 8, y + h - 6, w - 16, 2, 1, 0x38FFFFFF);
            R2.round(c, x + 8, y + h - 6, Math.max(2, (w - 16) * t / Math.max(1, len)), 2, 1, Theme.at(0), Theme.at(.4f));
            m.pop();
        }
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void render(DrawContext c, net.minecraft.client.util.math.MatrixStack m, EntityRenderer r, EntityRenderState s, Vec3d off) {
            m.push();
            m.translate(off.x, off.y, off.z);
            c.draw(v -> r.render(s, m, v, 0xF000F0));
            m.pop();
        }
    }

    // ---------- меню ----------

    public static class LoadingScreen extends Module {
        public final Setting.Image image = add(new Setting.Image("Картинка"));
        LoadingScreen() { super("Экран загрузки", Category.CAMERA, "Твоя картинка и полоска вместо красного экрана"); }
        @Override public void onFile() { enabled = true; }
        public void draw(DrawContext c, float a) {
            int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
            var i = CustomImages.get(image.value);
            if (i == null) {
                R2.quad(c, 0, 0, w, h, dim(0, a), dim(.25f, a), dim(.5f, a), dim(.75f, a));
                float s = Math.min(w, h) * .09f, t = (float) Math.sin(System.nanoTime() / 5e8) * .08f + 1;
                c.getMatrices().push();
                c.getMatrices().translate(w / 2f, h * .44f, 0);
                c.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45));
                c.getMatrices().scale(t, t, 1);
                R2.glow(c, -s, -s, s * 2, s * 2, s * .4f, 14, Col.alpha(Theme.at(0), .4f * a), Col.alpha(Theme.at(.4f), .4f * a));
                R2.round(c, -s, -s, s * 2, s * 2, s * .4f, Col.alpha(Theme.at(0), a), Col.alpha(Theme.at(.4f), a));
                R2.round(c, -s * .4f, -s * .4f, s * .8f, s * .8f, s * .2f, Col.alpha(-1, a));
                c.getMatrices().pop();
                return;
            }
            float k = Math.max((float) w / i.w(), (float) h / i.h());
            int iw = (int) Math.ceil(i.w() * k), ih = (int) Math.ceil(i.h() * k);
            c.drawTexture(RenderLayer::getGuiTextured, i.id(), 0, 0, (iw - w) / 2f, (ih - h) / 2f, w, h, iw, ih, Col.alpha(-1, a));
        }
        public void bar(DrawContext c, float k, float a) {
            float w = c.getScaledWindowWidth() * .5f, x = w / 2, y = c.getScaledWindowHeight() * .82f;
            R2.round(c, x - 2, y - 2, w + 4, 8, 4, Col.alpha(0x90000000, a));
            R2.round(c, x, y, Math.max(4, w * k), 4, 2, Col.alpha(Theme.at(0), a), Col.alpha(Theme.at(.4f), a));
        }
        private static int dim(float o, float a) { return Col.alpha(Col.lerp(Theme.at(o), 0xFF0B0D16, .7f), a); }
    }
    public static class MainMenu extends Module {
        MainMenu() { super("Главное меню Lumen", Category.CAMERA, "Меню игры в стиле Lumen с твоим фоном"); }
    }
}
