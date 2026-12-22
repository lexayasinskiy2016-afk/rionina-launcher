package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.entity.*;
import net.minecraft.sound.*;
import net.minecraft.util.math.*;

/** Функции версии 1.2. */
public final class Extra {
    private Extra() {}

    // ---------- PvP ----------

    public static class Totems extends Pvp.SoundModule {
        private final Map<UUID, Integer> count = new HashMap<>();
        final Setting.Bool sound = bool("Свой звук", false);
        final Setting.Bool banner = bool("Надпись на экране", true);
        final Setting.Mode tex = mode("Частицы", Fx.NAMES);
        final Setting.Num amount = num("Количество частиц", 70, 0, 200, 5);
        final Setting.Color color = color("Цвет", 0xFFFFFFFF, true);
        Totems() { super("Тотемы", "Эффект, когда сработал тотем, и счёт потраченных", new String[]{"Колокол", "Кристалл", "Стекло"}); tex.def(2); on(); }
        @Override SoundEvent builtin(int i) { return i == 0 ? SoundEvents.BLOCK_BELL_USE : i == 1 ? SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME : SoundEvents.BLOCK_GLASS_BREAK; }
        public int used(Entity e) { return enabled ? count.getOrDefault(e.getUuid(), 0) : 0; }
        public void reset() { count.clear(); }
        public void pop(Entity e) {
            if (!enabled) return;
            int n = count.merge(e.getUuid(), 1, Integer::sum);
            boolean self = e == mc.player && mc.options.getPerspective().isFirstPerson();
            for (int i = 0; i < amount.i(); i++) {
                double a = i * 2.4, r = Fx.rnd(.05f, .3f), off = self ? 1.3 : 0; // от первого лица не лепим в глаза
                Fx.P p = Fx.spawn(tex.index, e.getX() + Math.cos(a) * off, e.getY() + e.getHeight() * Fx.rnd(.2f, 1), e.getZ() + Math.sin(a) * off, Math.cos(a) * r, Fx.rnd(.08f, .4f), Math.sin(a) * r, Fx.rnd(.08f, .2f), (int) Fx.rnd(30, 65), color.get(i / amount.f()));
                p.gravity = .01f; p.collide = true;
            }
            if (e == mc.player) Achievements.unlock("totem");
            Modules.VOICE.totem(e == mc.player);
            if (sound.value) play(1);
            if (banner.value) Pvp.BANNER.show(e == mc.player ? "Твой тотем!" : "Тотем!", e.getName().getString() + ": уже " + n, 0xFFFFD24D);
        }
        @Override public void tick() {
            if (!count.isEmpty()) for (var p : mc.world.getPlayers()) if (p.isDead()) count.remove(p.getUuid());
        }
    }

    public static class LowHpSound extends Pvp.SoundModule {
        final Setting.Num hp = num("Меньше скольких HP", 8, 2, 16, 1);
        private boolean low;
        LowHpSound() { super("Звук малого здоровья", "Предупредит звуком, что пора лечиться", new String[]{"Колокольчик", "Колокол", "Наковальня"}); }
        @Override SoundEvent builtin(int i) { return i == 0 ? SoundEvents.BLOCK_NOTE_BLOCK_BELL.value() : i == 1 ? SoundEvents.BLOCK_BELL_USE : SoundEvents.BLOCK_ANVIL_LAND; }
        @Override public void tick() {
            float have = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            boolean now = have <= hp.value && mc.player.isAlive() && !mc.player.isCreative() && !mc.player.isSpectator();
            if (now && !low) play(1);
            // небольшой запас, чтобы не звенело на границе
            low = now || low && have <= hp.value + 2 && mc.player.isAlive();
        }
    }

    public static class DeathSound extends Pvp.SoundModule {
        DeathSound() { super("Звук моей смерти", "Встроенный звук или твой файл, когда ты умер", new String[]{"Гром", "Дракон", "Наковальня"}); }
        @Override SoundEvent builtin(int i) { return i == 0 ? SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER : i == 1 ? SoundEvents.ENTITY_ENDER_DRAGON_GROWL : SoundEvents.BLOCK_ANVIL_LAND; }
        @Override public void onDeath() { play(1); }
    }

    /** Итог драки. Урон считается по изменению здоровья, которое прислал сервер. */
    public static class FightStats extends HudModule {
        public static class Total { public int wins, deaths, combo; public double damage; }
        private static final Path FILE = Files2.ROOT.resolve("stats.json");
        private final Total total = Files2.read(FILE, Total.class, new Total());
        final Setting.Bool players = bool("Только бои с игроками", false);
        final Setting.Num hold = num("Показывать, с", 7, 2, 20, 1);
        private boolean fighting;
        private long start, last, shownAt;
        private int hits, combo;
        private double dealt, taken;
        private String name = "", result = "";
        private LivingEntity target;
        private float targetHp, myHp;
        FightStats() { super("Статистика боя", "Итог драки: удары, комбо, урон, время и общий счёт", 0.99f, 0.04f, Category.COMBAT); on(); }

        @Override public void onAttack(Entity e) {
            if (!(e instanceof LivingEntity l) || !l.isAlive() || players.value && !(e instanceof net.minecraft.entity.player.PlayerEntity)) return;
            long now = System.currentTimeMillis();
            if (!fighting) { fighting = true; start = now; hits = combo = 0; dealt = taken = 0; myHp = hp(mc.player); }
            if (l != target) { target = l; targetHp = hp(l); }
            name = l.getName().getString();
            hits++;
            combo = Math.max(combo, Target.combo);
            if (combo >= 5) Achievements.unlock("combo5");
            if (combo >= 10) Achievements.unlock("combo10");
            last = now;
        }
        private static float hp(LivingEntity e) { return e.getHealth() + e.getAbsorptionAmount(); }
        private void measure() {
            float me = hp(mc.player);
            if (me < myHp) { taken += myHp - me; last = System.currentTimeMillis(); }
            myHp = me;
            if (target != null) { float t = hp(target); if (t < targetHp) dealt += targetHp - t; targetHp = t; }
        }
        @Override public void tick() {
            if (!fighting) return;
            measure();
            if (System.currentTimeMillis() - last > 8000) finish("Бой окончен");
        }
        @Override public void onKill(Entity e) {
            if (!fighting || e != target) return;
            measure();
            total.wins++;
            Achievements.unlock("win1");
            if (total.wins >= 10) Achievements.unlock("win10");
            if (total.wins >= 100) Achievements.unlock("win100");
            finish("Победа");
        }
        @Override public void onDeath() {
            if (fighting) { measure(); finish("Поражение"); }
            total.deaths++;
            Files2.write(FILE, total);
        }
        private void finish(String r) {
            fighting = false; target = null; result = r; shownAt = System.currentTimeMillis();
            total.combo = Math.max(total.combo, combo);
            total.damage += dealt;
            Files2.write(FILE, total);
        }
        public Total total() { return total; }
        public int hits() { return hits; }
        public double dealt() { return dealt; }
        public double taken() { return taken; }
        public String result() { return result; }

        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            w = 150; h = 77;
            float t = (System.currentTimeMillis() - shownAt) / 1000f;
            if (!edit && (t > hold.value || result.isEmpty())) return;
            y += edit ? 0 : 10 * Math.max(0, 1 - t * 5);
            R2.panel(c, x, y, w, h);
            String r = result.isEmpty() ? "Победа" : result;
            R2.gradientText(c, r, x + 8, y + 6, 1);
            String n = R2.trim(name.isEmpty() ? "Соперник" : name, w - 24 - R2.width(r));
            R2.text(c, n, x + w - 8 - R2.width(n), y + 6, Hud.W);
            String[][] rows = {{"Удары", hits + "", "Комбо", "x" + combo}, {"Нанёс", num(dealt), "Получил", num(taken)}, {"Время", Hud.time(Math.max(0, last - start) / 1000), "Урон/с", num(dealt / Math.max(1, (last - start) / 1000.0))}};
            for (int i = 0; i < 3; i++) for (int k = 0; k < 2; k++) {
                float cx = x + 8 + k * 70, cy = y + 21 + i * 12;
                R2.small(c, rows[i][k * 2], cx, cy, Hud.G);
                R2.small(c, rows[i][k * 2 + 1], cx + 64 - R2.width(rows[i][k * 2 + 1]) * .8f, cy, Hud.W);
            }
            R2.rect(c, x + 8, y + 58.5f, w - 16, .5f, 0x40FFFFFF);
            R2.small(c, "Всего побед: " + total.wins + "   смертей: " + total.deaths, x + 8, y + 64, Hud.G);
        }
        private static String num(double d) { return String.format(Locale.ROOT, "%.1f", d); }
    }

    // ---------- косметика ----------

    public static class Cape extends Module {
        public final Setting.Image image = add(new Setting.Image("Картинка"));
        Cape() {
            super("Свой плащ", Category.PLAYER, "Плащ из твоей картинки, видишь только ты");
            add(new Setting.Button("Свои картинки (png, jpg)", "Открыть папку", () -> Files2.open(CustomImages.DIR)));
        }
        @Override public void onFile() { enabled = true; }
        public SkinTextures apply(SkinTextures s) {
            var i = CustomImages.cape(image.value);
            return i == null ? s : new SkinTextures(s.texture(), s.textureUrl(), i.id(), s.elytraTexture(), s.model(), s.secure());
        }
    }

    // ---------- мир ----------

    public static class GroundItems extends Module {
        public final Setting.Bool lay = bool("Лежат на земле", true);
        final Setting.Bool glow = bool("Редкие светятся", true);
        GroundItems() { super("Предметы на земле", Category.WORLD, "Предметы лежат как настоящие, редкие светятся"); on(); }
        @Override public void render3D(R3 r, float d) {
            if (!glow.value) return;
            r.sprites(R3.tex("glow"), true, b -> {
                for (Entity e : mc.world.getEntities()) {
                    if (!(e instanceof ItemEntity it) || it.squaredDistanceTo(mc.player) > 40 * 40) continue;
                    var rar = it.getStack().getRarity();
                    Integer rgb = rar.getFormatting().getColorValue();
                    if (rar == net.minecraft.util.Rarity.COMMON || rgb == null) continue;
                    Vec3d p = it.getLerpedPos(d);
                    float k = .85f + .15f * (float) Math.sin((it.age + d) * .12);
                    r.sprite(b, p.x, p.y + .15, p.z, .5f * k, 0, 0x90000000 | rgb);
                    for (int i = 1; i < 7; i++) r.sprite(b, p.x, p.y + .15 + i * .13, p.z, .16f - i * .015f, 0, Col.alpha(0x90000000 | rgb, 1 - i / 7f));
                }
            });
        }
    }

    // ---------- камера и меню ----------

    public static class SmoothCamera extends Module {
        SmoothCamera() { super("Плавная камера", Category.CAMERA, "Камера поворачивается мягко, хорошо для видео"); }
    }

    public static class MotionBlur extends Module {
        public final Setting.Num power = num("Сила", 0.5, 0.1, 0.9, 0.05);
        MotionBlur() { super("Размытие в движении", Category.CAMERA, "Картинка смазывается при повороте"); }
        @Override public void onDisable() { Blur.reset(); }
    }

    public static class SmoothMenus extends Module {
        public final Setting.Bool inventory = bool("Инвентарь и сундуки", true);
        public final Setting.Bool chat = bool("Чат", true);
        public final Setting.Bool tab = bool("Список игроков", true);
        final Setting.Num time = num("Длительность, с", 0.2, 0.05, 0.6, 0.05);
        public long tabAt;
        SmoothMenus() { super("Плавные меню", Category.CAMERA, "Анимация инвентаря, чата и списка игроков"); on(); }
        /** 0..1 с замедлением к концу. */
        public float ease(long from) {
            float t = Math.min(1, (System.nanoTime() - from) / 1e9f / time.f());
            return 1 - (1 - t) * (1 - t) * (1 - t);
        }
    }

    public static class MenuBackground extends Module {
        final Setting.Mode type = mode("Фон", "Цвета темы", "Своя картинка");
        final Setting.Image image = add(new Setting.Image("Картинка").when(() -> type.is(1)));
        final Setting.Num dark = num("Затемнение", 0.2, 0, 0.8, 0.05);
        MenuBackground() { super("Фон главного меню", Category.CAMERA, "Твоя картинка или перелив вместо панорамы"); }
        @Override public void onFile() { type.index = 1; enabled = true; }
        public void draw(DrawContext c, int w, int h) {
            var i = type.is(1) ? CustomImages.get(image.value) : null;
            if (i != null) {
                float k = Math.max((float) w / i.w(), (float) h / i.h());
                int iw = (int) Math.ceil(i.w() * k), ih = (int) Math.ceil(i.h() * k);
                c.drawTexture(RenderLayer::getGuiTextured, i.id(), 0, 0, (iw - w) / 2f, (ih - h) / 2f, w, h, iw, ih);
            } else R2.quad(c, 0, 0, w, h, dim(0), dim(.25f), dim(.5f), dim(.75f));
            if (dark.value > 0) R2.rect(c, 0, 0, w, h, Col.alpha(0xFF000000, dark.f()));
        }
        private static int dim(float o) { return Col.lerp(Theme.at(o), 0xFF0B0D16, .55f); }
    }

    // ---------- удобство ----------

    public static class Chat extends Module {
        public final Setting.Bool coords = bool("Кнопка метки у координат", true);
        public final Setting.Bool time = bool("Время сообщений", true);
        public final Setting.Bool stack = bool("Склеивать повторы", true);
        public final Setting.Bool mention = bool("Подсветка и звук, если тебя назвали", true);
        Chat() { super("Улучшенный чат", Category.HUD, "Метки из координат, время, склейка повторов, твой ник"); on(); }
    }

    public static class NowPlaying extends HudModule {
        NowPlaying() { super("Музыка", "Что играет в Spotify или браузере (Windows 10 и 11)", 0.01f, 0.17f); }
        @Override public void onDisable() { Music.stop(); }
        @Override public void tick() { if (mc.player.age % 40 == 0) Music.start(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            Music.Track t = Music.track;
            w = 140; h = 32;
            if (t == null && !edit) return;
            String title = t == null ? "Название трека" : t.title(), artist = t == null ? Music.error.isEmpty() ? "Исполнитель" : Music.error : t.artist();
            boolean on = t == null || t.playing();
            R2.panel(c, x, y, w, h);
            for (int i = 0; i < 4; i++) {
                float b = on ? 4 + 8 * (float) Math.abs(Math.sin(System.nanoTime() / 1e9 * (2.3 + i * .7) + i)) : 3;
                R2.round(c, x + 8 + i * 4, y + 19 - b, 2.5f, b, 1, Theme.at(i * .1f));
            }
            R2.text(c, R2.trim(title, w - 38), x + 30, y + 5, Hud.W);
            R2.small(c, R2.trim(artist, (w - 38) / .8f), x + 30, y + 15, Hud.G);
            double k = t == null ? .4 : t.length() > 0 ? t.now() / t.length() : 0;
            if (t != null && t.length() <= 0) return;
            R2.round(c, x + 8, y + 26, w - 16, 2, 1, 0x38FFFFFF);
            R2.round(c, x + 8, y + 26, (float) Math.max(2, (w - 16) * Math.min(1, k)), 2, 1, Theme.at(0), Theme.at(.4f));
        }
    }

    public static class TimerHud extends HudModule {
        final Setting.Mode sound = mode("Звук", "Колокол", "Новый уровень", "Победа", "Без звука");
        final Setting.Num volume = num("Громкость", 0.8, 0.1, 1, 0.1);
        TimerHud() { super("Таймеры на экране", "Обратный отсчёт и сигнал в конце", 0.99f, 0.55f, Category.TIMERS); on(); }
        @Override public void tick() {
            for (Timers.Timer t; (t = Timers.poll()) != null; ) {
                Pvp.BANNER.show(t.name, "время вышло", 0xFFFFC14D);
                SoundEvent[] s = {SoundEvents.BLOCK_BELL_USE, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE};
                if (sound.index < 3) Client.play(s[sound.index], 1, volume.f());
            }
        }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            record Line(String n, String t, float k) {}
            List<Line> l = new ArrayList<>();
            for (var t : Timers.list()) if (l.size() < 5) l.add(new Line(R2.trim(t.name, 90), Hud.time((t.left() + 999) / 1000), (float) t.left() / Math.max(1, t.length)));
            if (l.isEmpty() && edit) l.add(new Line("Босс", "9:59", .8f));
            w = 60; h = Math.max(1, l.size()) * 17 + 4;
            if (l.isEmpty()) return;
            for (Line i : l) w = Math.max(w, R2.width(i.n) + R2.width(i.t) + 28);
            R2.panel(c, x, y, w, h);
            float cy = y + 5;
            for (Line i : l) {
                R2.text(c, i.n, x + 7, cy, Hud.W);
                R2.text(c, i.t, x + w - 7 - R2.width(i.t), cy, Theme.at(0));
                R2.round(c, x + 7, cy + 10.5f, Math.max(1.5f, (w - 14) * Math.min(1, i.k)), 1.5f, .7f, Theme.at(0), Theme.at(.4f));
                cy += 17;
            }
        }
    }

    public static class FriendsModule extends Module {
        public final Setting.Bool protect = bool("Не бить друзей", true);
        public final Setting.Bool tag = bool("Цветной ник над головой", true);
        FriendsModule() { super("Друзья", Category.FRIENDS, "Свой цвет для друзей и защита от случайного удара"); on(); }
    }
}
