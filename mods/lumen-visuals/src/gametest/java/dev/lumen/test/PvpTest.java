package dev.lumen.test;

import com.mojang.authlib.GameProfile;
import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.gui.*;
import dev.lumen.modules.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.*;
import net.minecraft.item.*;
import org.lwjgl.glfw.GLFW;

/** Метки, вкладка PvP и свои звуки. Папка с образцами: -Dlumen.sounds или LUMEN_SOUNDS. */
@SuppressWarnings("UnstableApiUsage")
public class PvpTest implements FabricClientGameTest {
    private static void check(boolean ok, String s) { if (!ok) throw new AssertionError(s); }
    private static Module m(String n) { return Modules.ALL.stream().filter(x -> x.name.equals(n)).findFirst().orElseThrow(); }
    private static void type(net.minecraft.client.gui.screen.Screen s, String t) { for (char ch : t.toCharArray()) s.charTyped(ch, 0); }

    @Override public void runTest(ClientGameTestContext c) {
        check(Arrays.equals(Waypoints.parse("X: 100 Y: 64.5 Z: -200"), new double[]{100, 64.5, -200}), "xyz");
        check(Waypoints.parse("100, -200")[2] == -200, "xz");
        check(Waypoints.parse("100") == null && Waypoints.parse("1 2 3 4") == null && Waypoints.parse("99999999 0") == null, "мусор");
        c.runOnClient(mc -> {
            mc.getWindow().setWindowedSize(1280, 720); mc.options.getGuiScale().setValue(2); mc.onResolutionChanged();
            Modules.MOBILE.enabled = false;
            for (Module x : Modules.ALL) if (x.canToggle()) x.enabled = x.category == Module.Category.COMBAT || x.category == Module.Category.POINTS || x instanceof Hud.Watermark;
            Modules.HIT_COLOR.enabled = false; m("Эффект убийства").enabled = false; m("Звук удара").enabled = false; m("Звук убийства").enabled = false;
        });
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            var s = w.getServer();
            for (String q : new String[]{"gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "kill @e[type=!player]", "time set 6000", "gamemode survival @a", "tp @a 0.5 -60 0.5 0 5",
                "item replace entity @a weapon.mainhand with diamond_sword", "item replace entity @a weapon.offhand with totem_of_undying 1", "give @a golden_apple 12", "give @a ender_pearl 9", "give @a arrow 64", "item replace entity @a armor.chest with diamond_chestplate[damage=500]"}) s.runCommand(q);
            w.getClientWorld().waitForChunksRender();
            c.setScreen(ClickGui::new); c.waitTicks(30);
            float x0 = (640 - 430) / 2f, y0 = (360 - 320) / 2f, cx = x0 + 106, st = 23;
            c.runOnClient(mc -> {
                var g = mc.currentScreen;
                g.mouseClicked(x0 + 30, ((ClickGui) g).tabY(Module.Category.POINTS), 0); });
            c.waitTicks(15);
            c.runOnClient(mc -> {
                var g = mc.currentScreen;
                for (String[] q : new String[][]{{"Босс", "60 -55 140"}, {"Дом друга", "-900, 2300"}, {"База", "x=15 y=-60 z=40"}}) {
                    var f1 = ((ClickGui) g).spot("поле 1", 0); g.mouseClicked(f1.x() + 5, f1.y() + 5, 0); type(g, q[0]);
                    g.keyPressed(GLFW.GLFW_KEY_TAB, 0, 0); type(g, q[1]);
                    g.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
                }
                check(Waypoints.list().size() == 3 && Waypoints.active.name.equals("База"), "метки");
                g.render(new net.minecraft.client.gui.DrawContext(mc, mc.getBufferBuilders().getEntityVertexConsumers()), 0, 0, 0);
                var go = ((ClickGui) g).spot("Идти", 1); g.mouseClicked(go.x() + 3, go.y() + 3, 0);
                check(Waypoints.active != null && Waypoints.active.name.equals("Босс"), "кнопка «Идти»");
                Waypoints.active = null; Waypoints.load();
                check(Waypoints.list().size() == 3 && Waypoints.list().get(1).x == -900, "метки не сохранились");
                Waypoints.active = Waypoints.list().get(2);
            });
            c.waitTicks(30);
            c.takeScreenshot("p1-points");
            c.setScreen(() -> null); c.waitTicks(25);
            c.takeScreenshot("p2-world");

            c.runOnClient(mc -> {
                var p = new OtherClientPlayerEntity(mc.world, new GameProfile(UUID.nameUUIDFromBytes("x".getBytes()), "Notch_2026"));
                p.setId(-77); p.refreshPositionAndAngles(1.5, -60, 5, 160, 0); p.setHeadYaw(160); p.setBodyYaw(160);
                p.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD)); p.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                p.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET)); p.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                mc.world.addEntity(p);
            });
            c.waitTicks(25);
            c.takeScreenshot("p3-card");
            c.runOnClient(mc -> { check(Modules.CARD.who() != null, "карточка"); mc.world.getEntityById(-77).setInvisible(true); });
            c.waitTicks(45);
            c.runOnClient(mc -> { check(Modules.CARD.who() == null, "невидимка видна"); mc.world.removeEntity(-77, Entity.RemovalReason.DISCARDED); });
            s.runCommand("difficulty easy"); s.runCommand("damage @p 17 minecraft:magic"); c.waitTicks(12);
            c.runOnClient(mc -> check(mc.player.getHealth() < 8, "урон не прошёл " + mc.player.getHealth()));
            c.takeScreenshot("p4-lowhp");

            // звуки
            Path dir = Path.of(System.getenv("LUMEN_SOUNDS"));
            Pvp.SoundModule hit = (Pvp.SoundModule) m("Звук удара"), kill = (Pvp.SoundModule) m("Звук убийства");
            c.setScreen(ClickGui::new);
            c.runOnClient(mc -> {
                var g = mc.currentScreen;
                type2(g, x0, y0, "звук удара");
                g.mouseClicked(cx + 20, y0 + 34 + 15, 1);
                g.onFilesDropped(List.of(dir.resolve("two.ogg"), dir.resolve("three.mp3"), dir.resolve("тест 1.wav")));
                check(hit.enabled && hit.custom() && hit.file.value.equals("тест 1.wav"), "файл не подхватился: " + hit.file.value);
            });
            c.waitTicks(40);
            c.takeScreenshot("p5-sound");
            for (String f : new String[]{"тест 1.wav", "two.ogg", "three.mp3"}) {
                c.runOnClient(mc -> { hit.use(f); try { check(CustomSounds.get(f).get().data().length > 30000, f); } catch (Exception e) { throw new AssertionError(f, e); } });
            }
            c.runOnClient(mc -> { try { CustomSounds.decode(dir.resolve("bad.mp3")); throw new AssertionError("плохой файл принят"); } catch (Exception ok) { } });
            c.setScreen(() -> null);
            s.runCommand("effect give @a instant_health 1 5"); s.runCommand("summon husk 0.5 -60 3 {NoAI:1b,Health:12f}"); c.waitTicks(20);
            c.runOnClient(mc -> { hit.use("тест 1.wav"); kill.enabled = true; kill.use("three.mp3"); });
            for (int i = 0; i < 6 && c.computeOnClient(mc -> !Target.active() && Target.kills > 0 ? 1 : 0) == 0; i++) {
                c.runOnClient(mc -> { for (var e : mc.world.getEntities()) if (e instanceof LivingEntity l && l != mc.player && l.isAlive()) { mc.interactionManager.attackEntity(mc.player, l); break; } });
                c.waitTicks(14);
            }
            c.takeScreenshot("p6-banner");
            try { Thread.sleep(1200); } catch (InterruptedException e) { }
            c.runOnClient(mc -> { check(Target.kills > 0, "убийство"); hit.use("two.ogg"); ((Setting.Button) hit.settings.stream().filter(q -> q instanceof Setting.Button b && b.label.equals("Послушать")).findFirst().orElseThrow()).action.run(); });
            c.waitTicks(20);
            try { Thread.sleep(1200); } catch (InterruptedException e) { }

            // дошёл до метки и точка смерти
            s.runCommand("tp @a 60 -57 140"); c.waitTicks(25);
            c.runOnClient(mc -> check(Waypoints.active == null, "прибытие не засчитано"));
            s.runCommand("gamerule keepInventory true"); s.runCommand("clear @a"); s.runCommand("kill @a"); c.waitTicks(20);
            c.runOnClient(mc -> { check(Waypoints.active != null && Waypoints.active.death, "точка смерти"); mc.player.requestRespawn(); mc.setScreen(null); });
            c.waitTicks(40);
            c.takeScreenshot("p7-death");
            c.setScreen(ClickGui::new);
            c.runOnClient(mc -> mc.currentScreen.mouseClicked(x0 + 30, ((ClickGui) mc.currentScreen).tabY(Module.Category.COMBAT), 0));
            c.waitTicks(40);
            c.takeScreenshot("p8-pvptab");
            c.setScreen(() -> null);
        }
    }

    private static void type2(net.minecraft.client.gui.screen.Screen g, float x0, float y0, String t) { g.mouseClicked(x0 + 430 - 60, y0 + 15, 0); type(g, t); }
}
