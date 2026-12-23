package dev.lumen.modules;

import dev.lumen.Lumen;
import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.network.*;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.*;
import net.minecraft.util.math.MathHelper;

public final class Hud {
    private Hud() {}
    public static final int W = 0xFFF1F3FA, G = 0xFF949BB0;

    static void item(DrawContext c, ItemStack s, float x, float y, float k, boolean overlay) {
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().scale(k, k, 1);
        c.drawItem(s, 0, 0);
        if (overlay) c.drawStackOverlay(net.minecraft.client.MinecraftClient.getInstance().textRenderer, s, 0, 0);
        c.getMatrices().pop();
    }

    static String time(long sec) { return sec >= 3600 ? String.format("%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60) : String.format("%d:%02d", sec / 60, sec % 60); }

    public static class Watermark extends HudModule {
        final Setting.Bool fps = bool("FPS", true), ping = bool("Пинг", true), tps = bool("TPS", true), clock = bool("Часы", true), nick = bool("Ник", false);
        public Watermark() { super("Строка статуса", "Название, FPS, пинг, TPS и время", 0.01f, 0.015f); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            List<String> parts = new ArrayList<>();
            if (nick.value) parts.add(mc.getSession().getUsername());
            if (fps.value) parts.add(mc.getCurrentFps() + " fps");
            if (ping.value) {
                PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                parts.add((e == null ? 0 : e.getLatency()) + " ms");
            }
            if (tps.value && Modules.STATS.enabled) parts.add(String.format(Locale.ROOT, "%.1f tps", Modules.STATS.tps));
            if (clock.value) parts.add(java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
            float width = 14 + R2.width("Lumen");
            for (String s : parts) width += 13 + R2.width(s);
            w = width; h = 17;
            R2.panel(c, x, y, w, h);
            float tx = x + 7;
            R2.gradientText(c, "Lumen", tx, y + 4.5f, 1);
            tx += R2.width("Lumen");
            for (String s : parts) {
                R2.round(c, tx + 5.5f, y + 7.5f, 2, 2, 1, Col.alpha(Theme.at(0.3f), .7f));
                tx += 13;
                R2.text(c, s, tx, y + 4.5f, W);
                tx += R2.width(s);
            }
        }
    }

    public static class TargetHud extends HudModule {
        private LivingEntity last;
        private float show, hp, trail;
        final Setting.Bool items = bool("Предметы цели", true);
        public TargetHud() { super("Панель цели", "Ник, здоровье и броня того, кого ты бьёшь", 0.74f, 0.55f); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            LivingEntity t = Target.active() ? Target.entity : edit ? mc.player : null;
            if (t != null && t != last) { last = t; hp = trail = ratio(t); }
            show = Col.approach(show, t != null ? 1 : 0, 12, dt);
            w = 134; h = 38;
            if (last == null || show < .03f) { last = null; return; }
            float want = ratio(last);
            hp = Col.approach(hp, want, 14, dt);
            trail = trail < hp ? hp : Col.approach(trail, want, 4, dt);
            float k = .85f + .15f * show;
            c.getMatrices().push();
            c.getMatrices().translate(x + w / 2, y + h / 2, 0);
            c.getMatrices().scale(k * (show < .5f ? show * 2 : 1), k, 1);
            c.getMatrices().translate(-w / 2, -h / 2, 0);
            R2.panel(c, 0, 0, w, h);
            float tx = 8;
            if (last instanceof AbstractClientPlayerEntity p) {
                float hurt = p.hurtTime / 10f;
                c.getMatrices().push();
                c.getMatrices().translate(5 + hurt, 5 + hurt, 0);
                float s = (28 - hurt * 2) / 28f;
                c.getMatrices().scale(s, s, 1);
                PlayerSkinDrawer.draw(c, p.getSkinTextures(), 0, 0, 28);
                if (hurt > 0) R2.rect(c, 0, 0, 28, 28, Col.alpha(0xFFFF3040, hurt * .45f));
                c.getMatrices().pop();
                tx = 38;
            }
            float bw = w - tx - 7;
            String val = String.format(Locale.ROOT, "%.1f", last.getHealth() + last.getAbsorptionAmount());
            R2.text(c, R2.trim(last.getName().getString() + (Modules.TOTEMS.used(last) > 0 ? " (-" + Modules.TOTEMS.used(last) + ")" : ""), bw - R2.width(val) - 4), tx, 5, Modules.FRIENDS.enabled && Friends.is(last) ? Friends.COLOR : W);
            R2.text(c, val, w - 7 - R2.width(val), 5, Theme.at(0.2f));
            if (items.value) {
                float ix = tx;
                for (EquipmentSlot sl : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack st = last.getEquippedStack(sl);
                    if (st.isEmpty()) continue;
                    item(c, st, ix, 15.5f, .65f, false);
                    ix += 12;
                }
            }
            R2.round(c, tx, h - 9, bw, 4, 2, 0x38FFFFFF);
            R2.round(c, tx, h - 9, Math.max(4, bw * trail), 4, 2, 0x70FFFFFF);
            R2.round(c, tx, h - 9, Math.max(4, bw * hp), 4, 2, Theme.at(0), Theme.at(.4f));
            c.getMatrices().pop();
        }
        private static float ratio(LivingEntity e) { return MathHelper.clamp(e.getHealth() / Math.max(1, e.getMaxHealth()), 0, 1); }
    }

    public static class ModuleList extends HudModule {
        final Setting.Bool back = bool("Подложка", true);
        public ModuleList() { super("Список функций", "Включённые функции столбиком", 1, 0.02f); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            List<Module> l = new ArrayList<>();
            for (Module m : Modules.ALL) {
                m.anim = Col.approach(m.anim, m.enabled ? 1 : 0, 12, dt);
                if (m.anim > .03f && m.category != Category.CLIENT && m != this) l.add(m);
            }
            l.sort(Comparator.comparingDouble(m -> -R2.width(m.name)));
            float mw = 40, cy = y;
            for (Module m : l) mw = Math.max(mw, R2.width(m.name) + 10);
            boolean right = fx > .5f;
            // Карта по умолчанию в том же углу: список уходит под неё
            for (Module m : Modules.ALL) if (m instanceof Tools.MiniMap map && map.enabled && right && map.fx > .5f && fy < .1f && map.fy < .1f)
                cy = Math.max(cy, map.fy * (c.getScaledWindowHeight() - map.h) + map.h + 6);
            int i = 0;
            for (Module m : l) {
                float tw = R2.width(m.name) + 10, rx = right ? x + w - tw * m.anim : x - tw * (1 - m.anim);
                int col = Theme.at(i++ * .06f);
                if (back.value) R2.rect(c, rx, cy, tw, 12 * m.anim, Col.alpha(Theme.bg(), .8f * m.anim));
                R2.rect(c, right ? x + w - 1.5f : x, cy, 1.5f, 12 * m.anim, col);
                R2.text(c, m.name, rx + 4, cy + 2, Col.alpha(col, m.anim));
                cy += 12 * m.anim;
            }
            w = mw; h = Math.max(14, cy - y);
        }
    }

    public static class Keys extends HudModule {
        private final float[] a = new float[7];
        final Setting.Bool mouse = bool("Кнопки мыши и CPS", true), space = bool("Пробел", true);
        public Keys() { super("Клавиши", "WASD, пробел, мышь и клики в секунду", 0.01f, 0.5f); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            var o = mc.options;
            w = 62; h = 41 + (mouse.value ? 21 : 0) + (space.value ? 14 : 0);
            key(c, 0, o.forwardKey, "W", x + 21, y, 20, 20, dt);
            key(c, 1, o.leftKey, "A", x, y + 21, 20, 20, dt);
            key(c, 2, o.backKey, "S", x + 21, y + 21, 20, 20, dt);
            key(c, 3, o.rightKey, "D", x + 42, y + 21, 20, 20, dt);
            float cy = y + 42;
            if (mouse.value) {
                key(c, 4, o.attackKey, "ЛКМ " + Target.cps(0), x, cy, 30.5f, 20, dt);
                key(c, 5, o.useKey, "ПКМ " + Target.cps(1), x + 31.5f, cy, 30.5f, 20, dt);
                cy += 21;
            }
            if (space.value) key(c, 6, o.jumpKey, "", x, cy, 62, 13, dt);
        }
        private void key(DrawContext c, int i, KeyBinding k, String s, float x, float y, float w, float h, float dt) {
            a[i] = Col.approach(a[i], k.isPressed() ? 1 : 0, 18, dt);
            R2.round(c, x, y, w, h, 4, Theme.bg());
            if (a[i] > .02f) R2.round(c, x, y, w, h, 4, Col.alpha(Theme.at(i * .08f), a[i] * .85f), Col.alpha(Theme.at(i * .08f + .15f), a[i] * .85f));
            if (s.isEmpty()) { R2.round(c, x + w / 2 - 12, y + h / 2 - .75f, 24, 1.5f, .7f, W); return; }
            float z = s.length() > 1 ? .72f : 1;
            R2.scaled(c, s, x + (w - R2.width(s) * z) / 2, y + (h - 8 * z) / 2, z, W);
        }
    }

    public static class Armor extends HudModule {
        final Setting.Mode dir = mode("Расположение", "В ряд", "Столбиком");
        final Setting.Bool percent = bool("Прочность в %", true);
        public Armor() { super("Броня", "Надетая броня и её прочность", 0.99f, 0.985f); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            EquipmentSlot[] sl = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            Item[] demo = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
            List<ItemStack> l = new ArrayList<>();
            for (EquipmentSlot s : sl) if (!mc.player.getEquippedStack(s).isEmpty()) l.add(mc.player.getEquippedStack(s));
            if (l.isEmpty() && edit) for (Item i : demo) l.add(new ItemStack(i));
            boolean row = dir.is(0);
            int n = Math.max(1, l.size());
            w = row ? n * 23 + 5 : 50; h = row ? (percent.value ? 30 : 22) : n * 18 + 4;
            if (l.isEmpty()) return;
            R2.panel(c, x, y, w, h);
            float cx = x + 6, cy = y + 3;
            for (ItemStack s : l) {
                item(c, s, cx, cy, 1, !percent.value);
                if (percent.value && s.isDamageable()) {
                    float k = 1 - (float) s.getDamage() / s.getMaxDamage();
                    String t = Math.round(k * 100) + "%";
                    int col = MathHelper.hsvToRgb(k * .36f, .6f, 1) | 0xFF000000;
                    if (row) R2.scaled(c, t, cx + 8 - R2.width(t) * .36f, cy + 17.5f, .72f, col); else R2.scaled(c, t, cx + 19, cy + 4.5f, .85f, col);
                }
                if (row) cx += 23; else cy += 18;
            }
        }
    }

    public static class Potions extends HudModule {
        public Potions() { super("Зелья", "Активные эффекты и их время", 0.01f, 0.28f); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            List<StatusEffectInstance> l = new ArrayList<>(mc.player.getStatusEffects());
            if (l.isEmpty() && edit) { l.add(new StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 1800, 1)); l.add(new StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.STRENGTH, 900, 1)); }
            l.sort(Comparator.comparingInt(e -> e.isInfinite() ? Integer.MIN_VALUE : -e.getDuration()));
            float mw = 80;
            for (var e : l) mw = Math.max(mw, 22 + R2.width(label(e)) + 14 + R2.width(dur(e)));
            w = mw; h = 18 + l.size() * 13;
            if (l.isEmpty()) return;
            R2.panel(c, x, y, w, h);
            R2.gradientText(c, "Зелья", x + 7, y + 4, 1);
            float cy = y + 16;
            for (var e : l) {
                c.drawSpriteStretched(RenderLayer::getGuiTextured, mc.getStatusEffectSpriteManager().getSprite(e.getEffectType()), Math.round(x + 6), Math.round(cy), 10, 10);
                R2.text(c, label(e), x + 20, cy + 1, W);
                boolean low = !e.isInfinite() && e.getDuration() < 200;
                R2.text(c, dur(e), x + w - 7 - R2.width(dur(e)), cy + 1, low ? 0xFFFF6B7D : G);
                cy += 13;
            }
        }
        private static String label(StatusEffectInstance e) { return e.getEffectType().value().getName().getString() + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : ""); }
        private static String dur(StatusEffectInstance e) { return e.isInfinite() ? "∞" : time(e.getDuration() / 20); }
    }

    /** Простая плашка «подпись + значение». */
    abstract static class Line extends HudModule {
        Line(String n, String d, float x, float y) { super(n, d, x, y); }
        void line(DrawContext c, float x, float y, String label, String val) {
            w = R2.width(label) + R2.width(val) + 18; h = 17;
            R2.panel(c, x, y, w, h);
            R2.text(c, label, x + 7, y + 4.5f, Theme.at(0));
            R2.text(c, val, x + 11 + R2.width(label), y + 4.5f, W);
        }
    }

    public static class Coords extends Line {
        final Setting.Bool nether = bool("Координаты другого мира", true);
        public Coords() { super("Координаты", "XYZ и пересчёт для Незера", 0.01f, 0.985f); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            var p = mc.player.getBlockPos();
            String s = p.getX() + " " + p.getY() + " " + p.getZ();
            var key = mc.world.getRegistryKey();
            if (nether.value && key == net.minecraft.world.World.OVERWORLD) s += "  (" + (p.getX() >> 3) + " " + (p.getZ() >> 3) + ")";
            if (nether.value && key == net.minecraft.world.World.NETHER) s += "  (" + p.getX() * 8 + " " + p.getZ() * 8 + ")";
            line(c, x, y, "XYZ", s);
        }
    }

    public static class Speed extends Line {
        public Speed() { super("Скорость", "Скорость в блоках в секунду", 0.01f, 0.93f); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            double dx = mc.player.getX() - dev.lumen.compat.Game.prevX(mc.player), dz = mc.player.getZ() - dev.lumen.compat.Game.prevZ(mc.player);
            line(c, x, y, "Скорость", String.format(Locale.ROOT, "%.1f бл/с", Math.sqrt(dx * dx + dz * dz) * 20));
        }
    }

    public static class Session extends Line {
        public Session() { super("Сессия", "Время в игре и число убийств", 0.01f, 0.1f); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            line(c, x, y, "Сессия", time((System.currentTimeMillis() - Lumen.START) / 1000) + "   убийств: " + Target.kills);
        }
    }

    public static class Combo extends Line {
        public Combo() { super("Комбо", "Сколько ударов подряд ты нанёс", 0.5f, 0.6f); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            if (edit || Target.combo > 1) line(c, x, y, "Комбо", "x" + Math.max(1, Target.combo));
        }
    }

    public static class Compass extends HudModule {
        private static final String[] N = {"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};
        public Compass() { super("Компас", "Лента сторон света сверху", 0.5f, 0.015f); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            w = 150; h = 19;
            R2.panel(c, x, y, w, h);
            float yaw = MathHelper.wrapDegrees(mc.player.getYaw(1));
            for (int a = 0; a < 360; a += 15) {
                float d = MathHelper.wrapDegrees(a - yaw), px = x + w / 2 + d * .85f, f = 1 - Math.abs(d) / 82;
                if (f <= 0) continue;
                if (a % 45 == 0) { String s = N[a / 45]; R2.text(c, s, px - R2.width(s) / 2, y + 4, Col.alpha(a % 90 == 0 ? Theme.at(0) : W, f)); }
                else R2.rect(c, px - .5f, y + 7, 1, 4, Col.alpha(G, f));
            }
            R2.round(c, x + w / 2 - 4, y + h - 3, 8, 1.5f, .7f, Theme.at(.3f));
        }
    }

    public static class Cooldown extends HudModule {
        private float k;
        public Cooldown() { super("Перезарядка", "Полоска готовности удара", 0.5f, 0.56f); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            w = 50; h = 4;
            float v = edit ? .7f : mc.player.getAttackCooldownProgress(0);
            k = v < k ? v : Col.approach(k, v, 25, dt);
            if (!edit && k > .985f) return;
            R2.round(c, x, y, w, h, 2, Theme.bg());
            R2.round(c, x, y, Math.max(4, w * k), h, 2, Theme.at(0), Theme.at(.4f));
        }
    }

    public static class Held extends HudModule {
        public Held() { super("Предмет в руке", "Название, количество и прочность", 0.99f, 0.89f); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            ItemStack s = mc.player.getMainHandStack();
            if (s.isEmpty() && edit) s = new ItemStack(Items.DIAMOND_SWORD);
            if (s.isEmpty()) return;
            String n = R2.trim(s.getName().getString(), 110);
            String d = s.isDamageable() ? (s.getMaxDamage() - s.getDamage()) + " / " + s.getMaxDamage() : "x" + mc.player.getInventory().count(s.getItem());
            w = 32 + Math.max(R2.width(n), R2.width(d) * .8f); h = 24;
            R2.panel(c, x, y, w, h);
            item(c, s, x + 5, y + 4, 1, false);
            R2.text(c, n, x + 25, y + 4, W);
            R2.small(c, d, x + 25, y + 14, G);
        }
    }
}
