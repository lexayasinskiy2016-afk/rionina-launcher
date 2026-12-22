package dev.lumen.modules;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.render.*;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.*;
import net.minecraft.item.*;
import net.minecraft.sound.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;

public final class Pvp {
    private Pvp() {}

    public static class ItemSize extends Module {
        final Setting.Num main = num("Основная рука", 0.7, 0.2, 1.5, 0.05);
        final Setting.Num off = num("Вторая рука", 0.6, 0.2, 1.5, 0.05);
        final Setting.Num totem = num("Тотем", 0.5, 0.2, 1.5, 0.05);
        final Setting.Num shield = num("Опустить щит", 0.25, 0, 0.6, 0.05);
        ItemSize() { super("Маленькие предметы", Category.COMBAT, "Предметы в руках меньше и не закрывают обзор"); }
        public void apply(MatrixStack m, Arm arm, ItemStack s, boolean mainHand) {
            float k = s.isOf(Items.TOTEM_OF_UNDYING) ? totem.f() : mainHand ? main.f() : off.f();
            int d = arm == Arm.RIGHT ? 1 : -1;
            if (s.getItem() instanceof ShieldItem) m.translate(0, -shield.value, 0);
            m.translate(d * .56, -.52, -.72);
            m.scale(k, k, k);
            m.translate(-d * .56, .52, .72);
        }
    }

    /** Карточка игрока рядом. Только в прямой видимости, невидимок не показывает. */
    public static class PlayerCard extends HudModule {
        final Setting.Num range = num("Дистанция", 24, 5, 64, 1);
        final Setting.Mode skin = mode("Скин", "Модель целиком", "Только лицо");
        final Setting.Bool hp = bool("Здоровье", true), gear = bool("Предметы и броня", true), ping = bool("Пинг", true);
        private AbstractClientPlayerEntity who;
        private long seen;
        private float show;
        PlayerCard() { super("Кто передо мной", "Ник, скин и вещи игрока, к которому ты подошёл", 0.99f, 0.32f, Category.COMBAT); on(); }

        @Override public void tick() {
            AbstractClientPlayerEntity best = null;
            double top = .8;
            Vec3d eye = mc.player.getEyePos(), look = mc.player.getRotationVec(1);
            for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player || p.isInvisibleTo(mc.player) || p.isInvisible() || p.isSpectator() || !p.isAlive() || p.distanceTo(mc.player) > range.value) continue;
                double k = p.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look);
                if (k > top && mc.player.canSee(p)) { top = k; best = p; }
            }
            if (best != null) { who = best; seen = System.currentTimeMillis(); }
            else if (who != null && (System.currentTimeMillis() - seen > 1500 || who.isRemoved())) who = null;
        }

        public AbstractClientPlayerEntity who() { return who; }

        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            AbstractClientPlayerEntity p = who != null ? who : edit ? mc.player : null;
            show = Col.approach(show, p != null ? 1 : 0, 12, dt);
            w = 132; h = skin.is(0) ? 66 : 44;
            if (p == null) return;
            x += (1 - show) * 14 * (fx > .5f ? 1 : -1);
            R2.panel(c, x, y, w, h);
            float tx = x + 44;
            if (skin.is(0)) {
                R2.round(c, x + 5, y + 5, 33, h - 10, 4, 0x30FFFFFF);
                float yaw = p.bodyYaw;
                InventoryScreen.drawEntity(c, (int) x + 5, (int) y + 5, (int) x + 38, (int) (y + h) - 5, 25, .06f, x + 60, y + 24, p);
                p.bodyYaw = yaw;
            } else PlayerSkinDrawer.draw(c, p.getSkinTextures(), (int) x + 7, (int) y + 7, 30);
            float tw = x + w - 7 - tx, cy = y + 7;
            boolean friend = Modules.FRIENDS.enabled && Friends.is(p);
            R2.text(c, R2.trim((friend ? "★ " : "") + p.getName().getString(), tw), tx, cy, friend ? Friends.COLOR : Hud.W);
            cy += 11;
            String info = Math.round(p.distanceTo(mc.player)) + " м";
            PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
            if (ping.value && e != null) info += "  •  " + e.getLatency() + " ms";
            int used = Modules.TOTEMS.used(p);
            if (used > 0) info += "  •  тотемов: " + used;
            R2.small(c, info, tx, cy, Hud.G);
            cy += 10;
            if (hp.value) {
                float k = MathHelper.clamp(p.getHealth() / Math.max(1, p.getMaxHealth()), 0, 1);
                String v = String.format(Locale.ROOT, "%.0f", p.getHealth() + p.getAbsorptionAmount());
                float bw = tw - R2.width(v) - 5;
                R2.round(c, tx, cy + 2.5f, bw, 4, 2, 0x38FFFFFF);
                R2.round(c, tx, cy + 2.5f, Math.max(4, bw * k), 4, 2, Theme.at(0), Theme.at(.4f));
                R2.text(c, v, x + w - 7 - R2.width(v), cy, Theme.at(.2f));
                cy += 12;
            }
            if (gear.value && skin.is(0)) {
                float ix = tx;
                for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack st = p.getEquippedStack(s);
                    if (!st.isEmpty()) { Hud.item(c, st, ix, cy + 1, .8f, false); ix += 13.5f; }
                }
            }
        }
    }

    public static class Supplies extends HudModule {
        private static final Item[] ITEMS = {Items.TOTEM_OF_UNDYING, Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.END_CRYSTAL, Items.EXPERIENCE_BOTTLE, Items.WIND_CHARGE, Items.ARROW};
        final Setting.Bool zero = bool("Напоминать, что тотемов нет", true);
        Supplies() { super("Расходники", "Тотемы, яблоки, жемчуг и стрелы: сколько осталось и перезарядка", 0.99f, 0.72f, Category.COMBAT); on(); }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            List<ItemStack> l = new ArrayList<>();
            var inv = mc.player.getInventory();
            boolean any = false;
            for (Item i : ITEMS) {
                int n = inv.count(i);
                any |= n > 0;
                if (n > 0 || edit && l.size() < 4) l.add(new ItemStack(i, Math.max(1, n)));
            }
            boolean none = zero.value && any && inv.count(Items.TOTEM_OF_UNDYING) == 0;
            if (none) l.add(0, new ItemStack(Items.TOTEM_OF_UNDYING));
            w = Math.max(1, l.size()) * 22 + 6; h = 29;
            if (l.isEmpty()) return;
            R2.panel(c, x, y, w, h);
            float cx = x + 6;
            for (int i = 0; i < l.size(); i++, cx += 22) {
                ItemStack s = l.get(i);
                Hud.item(c, s, cx, y + 3, 1, false);
                float cd = mc.player.getItemCooldownManager().getCooldownProgress(s, 0);
                if (cd > 0) { c.getMatrices().push(); c.getMatrices().translate(0, 0, 200); R2.rect(c, cx, y + 3 + 16 * (1 - cd), 16, 16 * cd, 0xA0FFFFFF); c.getMatrices().pop(); }
                String n = none && i == 0 ? "0" : String.valueOf(edit ? s.getCount() : inv.count(s.getItem()));
                R2.scaled(c, n, cx + 8 - R2.width(n) * .4f, y + 20, .8f, none && i == 0 ? 0xFFFF5F6E : Hud.W);
            }
        }
    }

    public static class LowHealth extends Module {
        final Setting.Num hp = num("Меньше скольких HP", 8, 2, 16, 1);
        final Setting.Num power = num("Сила", 0.6, 0.1, 1, 0.05);
        final Setting.Bool armor = bool("Предупреждать о поломке брони", true);
        final Setting.Color color = color("Цвет", 0xFFFF2038, false);
        private float a;
        LowHealth() { super("Мало здоровья", Category.COMBAT, "Края экрана краснеют, когда ты почти умер"); on(); }
        @Override public void render2D(DrawContext c, float delta) {
            float have = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            boolean safe = mc.player.isCreative() || mc.player.isSpectator();
            float want = safe || have > hp.value ? 0 : (.55f + .45f * (1 - have / hp.f())) * power.f();
            a += (want - a) * .1f;
            int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
            if (a > .02f) {
                float pulse = a * (.8f + .2f * (float) Math.sin(System.nanoTime() / 1.6e8));
                int k = Col.alpha(color.get(), pulse), o = k & 0xFFFFFF;
                float ew = sw * .16f, eh = sh * .22f;
                R2.quad(c, 0, 0, ew, sh, k, k, o, o); R2.quad(c, sw - ew, 0, ew, sh, o, o, k, k);
                R2.quad(c, 0, 0, sw, eh, k, o, o, k); R2.quad(c, 0, sh - eh, sw, eh, o, k, k, o);
            }
            if (!armor.value || safe) return;
            for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack st = mc.player.getEquippedStack(s);
                if (!st.isDamageable() || st.getDamage() < st.getMaxDamage() * .9) continue;
                String t = "Броня ломается!";
                R2.text(c, t, (sw - R2.width(t)) / 2, sh * .68f, Col.alpha(0xFFFF6B7D, .7f + .3f * (float) Math.sin(System.nanoTime() / 2e8)));
                break;
            }
        }
    }

    public static class Banner extends HudModule {
        private String title = "", sub = "";
        private int color;
        private long at;
        private int streak;
        private long lastKill;
        Banner() { super("Баннер убийства", "Крупная надпись с ником после победы и серия убийств", 0.5f, 0.24f, Category.COMBAT); on(); }
        public void show(String t, String s, int col) { title = t; sub = s; color = col; at = System.currentTimeMillis(); }
        @Override public void onKill(Entity e) {
            long now = System.currentTimeMillis();
            streak = now - lastKill < 15000 ? streak + 1 : 1;
            lastKill = now;
            show(switch (streak) { case 1 -> "Убийство"; case 2 -> "Двойное убийство"; case 3 -> "Тройное убийство"; default -> "Серия x" + streak; }, e.getName().getString(), 0);
        }
        @Override public void draw(DrawContext c, float x, float y, float dt, boolean edit) {
            w = 120; h = 34;
            float t = edit ? 1 : (System.currentTimeMillis() - at) / 1000f;
            if (t > 2.4f) return;
            float a = Math.min(1, Math.min(t * 6, (2.4f - t) * 2.5f)), k = 1.7f + .5f * (1 - Math.min(1, t * 6));
            String s1 = edit ? "Убийство" : title, s2 = edit ? "Ник игрока" : sub;
            int col = color == 0 || edit ? Theme.at(0) : color;
            R2.scaled(c, s1, x + (w - R2.width(s1) * k) / 2, y + 3, k, Col.alpha(col, a));
            R2.text(c, s2, x + (w - R2.width(s2)) / 2, y + 22, Col.alpha(Hud.W, a));
        }
    }
    public static final Banner BANNER = new Banner();

    /** Общая часть звуков удара и убийства: встроенные плюс свой файл. */
    public abstract static class SoundModule extends Module {
        public final Setting.Mode type;
        public final Setting.Sound file;
        final Setting.Num volume, pitch;
        SoundModule(String n, String d, String[] names) {
            super(n, Category.COMBAT, d);
            String[] all = Arrays.copyOf(names, names.length + 1);
            all[names.length] = "Свой файл";
            type = mode("Звук", all);
            file = add(new Setting.Sound("Файл").when(this::custom));
            add(new Setting.Button("Свои звуки (mp3, ogg, wav)", "Открыть папку", () -> { CustomSounds.rescan(); Util.getOperatingSystem().open(CustomSounds.DIR); }));
            add(new Setting.Button("Проверить", "Послушать", () -> play(1)));
            volume = num("Громкость", 0.7, 0.05, 1, 0.05);
            pitch = num("Высота", 1, 0.5, 2, 0.05);
        }
        public boolean custom() { return type.index == type.modes.length - 1; }
        public void use(String name) { file.value = name; type.index = type.modes.length - 1; }
        abstract SoundEvent builtin(int i);
        void play(float mul) {
            float p = Math.min(2, pitch.f() * mul);
            if (custom()) CustomSounds.play(file.value, p, volume.f()); else Client.play(builtin(type.index), p, volume.f());
        }
    }

    public static class HitSound extends SoundModule {
        final Setting.Bool rise = bool("Выше с каждым комбо", false);
        HitSound() { super("Звук удара", "Звук при попадании: встроенный или твой файл", new String[]{"Дзинь", "Кристалл", "Опыт", "Стекло", "Колокольчик", "Щелчок"}); }
        @Override public void onAttack(Entity e) { if (e instanceof LivingEntity l && l.isAlive()) play(rise.value ? 1 + Math.min(Target.combo, 10) * .05f : 1); }
        @Override SoundEvent builtin(int i) {
            return switch (i) {
                case 0 -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
                case 1 -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
                case 2 -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
                case 3 -> SoundEvents.BLOCK_GLASS_BREAK;
                case 4 -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
                default -> SoundEvents.UI_BUTTON_CLICK.value();
            };
        }
    }

    public static class KillSound extends SoundModule {
        KillSound() { super("Звук убийства", "Звук, когда цель умерла: встроенный или твой файл", new String[]{"Победа", "Новый уровень", "Гром", "Тотем", "Колокол", "Наковальня", "Салют"}); }
        @Override public void onKill(Entity e) { play(1); }
        @Override SoundEvent builtin(int i) {
            return switch (i) {
                case 0 -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
                case 1 -> SoundEvents.ENTITY_PLAYER_LEVELUP;
                case 2 -> SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER;
                case 3 -> SoundEvents.ITEM_TOTEM_USE;
                case 4 -> SoundEvents.BLOCK_BELL_USE;
                case 5 -> SoundEvents.BLOCK_ANVIL_LAND;
                default -> SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST;
            };
        }
    }
}
