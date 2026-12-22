package dev.lumen.test;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.gui.*;
import dev.lumen.modules.*;
import net.fabricmc.fabric.api.client.gametest.v1.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.MixinEnvironment;

@SuppressWarnings("UnstableApiUsage")
public class VisualTest implements FabricClientGameTest {
    private static Module m(String n) { return Modules.ALL.stream().filter(x -> x.name.equals(n)).findFirst().orElseThrow(); }
    private static void mode(String m, int i) { for (Setting s : m(m).settings) if (s instanceof Setting.Mode k) { k.index = i; return; } }

    private static void hit(ClientGameTestContext c) {
        c.runOnClient(mc -> {
            LivingEntity t = null;
            for (var e : mc.world.getEntities()) if (e instanceof LivingEntity l && l != mc.player && l.isAlive() && l.distanceTo(mc.player) < 4) t = l;
            if (t == null) throw new AssertionError("нет цели");
            mc.interactionManager.attackEntity(mc.player, t);
            mc.player.swingHand(Hand.MAIN_HAND);
        });
    }

    @Override public void runTest(ClientGameTestContext c) {
        MixinEnvironment.getCurrentEnvironment().audit();
        c.runOnClient(mc -> { mc.getWindow().setWindowedSize(1280, 720); mc.options.getGuiScale().setValue(2); mc.onResolutionChanged(); });
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            var s = w.getServer();
            for (String q : new String[]{"gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "kill @e[type=!player]", "time set 13000", "gamemode survival @a", "tp @a 0.5 -60 0.5 0 12",
                "item replace entity @a weapon.mainhand with diamond_sword", "item replace entity @a armor.chest with diamond_chestplate[damage=200]", "item replace entity @a armor.feet with iron_boots", "effect give @a speed 200 1", "effect give @a strength 90",
                "summon zombie 0.5 -60 3 {NoAI:1b,Health:45f,attributes:[{id:max_health,base:45}],ArmorItems:[{},{},{},{id:iron_helmet}]}"}) s.runCommand(q);
            w.getClientWorld().waitForChunksRender();
            c.waitTicks(60);
            c.takeScreenshot("01-default");
            hit(c); c.waitTicks(3);
            c.takeScreenshot("02-hit");
            c.waitTicks(12);
            c.runOnClient(mc -> { m("Волна удара").enabled = true; mode("Метка цели", 1); });
            hit(c); c.waitTicks(4);
            c.takeScreenshot("03-ghosts");
            for (int i = 0; i < 8 && c.computeOnClient(mc -> Target.kills) < 1; i++) { c.waitTicks(14); if (c.computeOnClient(mc -> Target.kills) < 1) hit(c); c.waitTicks(2); }
            c.waitTicks(3);
            c.takeScreenshot("04-kill");
            c.runOnClient(mc -> { if (Target.kills < 1) throw new AssertionError("убийство не засчитано"); });

            c.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                for (String n : new String[]{"Крылья", "Орбита", "Магический круг", "Частицы шагов", "Компас", "Список функций", "Скорость", "Сессия", "Комбо", "Предмет в руке"}) m(n).enabled = true;
            });
            c.waitTicks(30);
            c.getInput().holdKeyFor(o -> o.forwardKey, 12);
            c.getInput().holdKeyFor(o -> o.jumpKey, 3);
            c.waitTicks(3);
            c.takeScreenshot("05-cosmetics");
            c.runOnClient(mc -> { m("Нимб").enabled = true; m("Китайская шляпа").enabled = false; Modules.FOG.enabled = Modules.SKY.enabled = Modules.TIME.enabled = Modules.SIZE.enabled = true; mode("Частицы мира", 5); });
            c.waitTicks(80);
            c.takeScreenshot("06-world");
            c.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.FIRST_PERSON);
                Modules.FOG.enabled = Modules.SKY.enabled = false;
                Modules.WEATHER.enabled = Modules.BRIGHT.enabled = Modules.VIEW.enabled = Modules.ASPECT.enabled = true;
                mode("Погода", 1);
                for (Module x : Modules.ALL) x.enabled = true;
            });
            c.waitTicks(40);
            c.takeScreenshot("07-everything");
            c.runOnClient(mc -> { for (Module x : Modules.ALL) if (x.category != Module.Category.HUD && x.canToggle()) x.enabled = false; Modules.OUTLINE.enabled = true; Modules.POTIONS.enabled = true; mc.player.setPitch(50); });
            c.waitTicks(20);
            c.takeScreenshot("08-outline");
            c.setScreen(ClickGui::new); c.waitTicks(25);
            c.takeScreenshot("09-menu");
            // клик по карточке, сохранение, ползунок
            c.runOnClient(mc -> {
                Module first = Modules.ALL.get(0); boolean was = first.enabled;
                double x = (mc.getWindow().getScaledWidth() - 430) / 2.0 + 98 + 20, y = (mc.getWindow().getScaledHeight() - 320) / 2.0 + 34 + 12;
                mc.currentScreen.mouseClicked(x, y, 0);
                if (first.enabled == was) throw new AssertionError("клик не переключил модуль");
                mc.currentScreen.mouseClicked(x, y, 0);
                mc.currentScreen.mouseClicked((mc.getWindow().getScaledWidth() - 430) / 2.0 + 30, ((dev.lumen.gui.ClickGui) mc.currentScreen).tabY(dev.lumen.core.Module.Category.PLAYER), 0);
                mc.currentScreen.mouseClicked(x, y, 1);
            });
            c.waitTicks(20);
            c.takeScreenshot("10-settings");
            c.setScreen(HudEditor::new); c.waitTicks(10);
            c.takeScreenshot("11-editor");
            c.runOnClient(mc -> {
                var hud = (HudModule) m("Клавиши"); float bx = hud.fx;
                mc.currentScreen.mouseClicked(hud.x() + 30, hud.y() + 30, 0);
                mc.currentScreen.mouseDragged(hud.x() + 130, hud.y() + 30, 0, 100, 0);
                mc.currentScreen.mouseReleased(0, 0, 0);
                if (hud.fx == bx) throw new AssertionError("элемент не сдвинулся");
                float nx = hud.fx; Config.save(); hud.fx = 0; Config.load();
                if (Math.abs(hud.fx - nx) > 1e-4) throw new AssertionError("настройки не сохранились");
            });
            c.setScreen(() -> null);

            // подсветка урона днём: до удара, стандартная, своя
            c.runOnClient(mc -> { for (Module x : Modules.ALL) if (x.canToggle()) x.enabled = false; mc.player.setPitch(12); });
            for (String q : new String[]{"time set 6000", "kill @e[type=!player]", "tp @a 0.5 -60 0.5 0 12", "summon husk 0.5 -60 3 {NoAI:1b,Health:90f,attributes:[{id:max_health,base:90}]}"}) s.runCommand(q);
            c.waitTicks(25);
            c.takeScreenshot("12-nohit");
            hit(c); c.waitTicks(4);
            c.takeScreenshot("13-vanilla-hit");
            c.runOnClient(mc -> { Modules.HIT_COLOR.enabled = Modules.VIEW.enabled = Modules.SWING.enabled = true; });
            c.waitTicks(20); hit(c); c.waitTicks(4);
            c.takeScreenshot("14-custom-hit");
            c.runOnClient(mc -> { Modules.HIT_COLOR.enabled = false; Modules.FOG.enabled = Modules.SKY.enabled = true; for (String n : new String[]{"След", "Круги прыжка", "Китайская шляпа", "Частицы шагов"}) m(n).enabled = true; mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT); });
            s.runCommand("tp @a 8 -60 0 0 25");
            c.waitTicks(30);
            c.getInput().holdKey(o -> o.leftKey); c.waitTicks(10);
            c.getInput().holdKey(o -> o.jumpKey); c.waitTicks(6);
            c.takeScreenshot("15-trail");
            c.getInput().releaseKey(o -> o.jumpKey); c.getInput().releaseKey(o -> o.leftKey);
            c.runOnClient(mc -> { mc.options.setPerspective(Perspective.FIRST_PERSON); Modules.ZOOM.enabled = true; });
            c.waitTicks(5);
            c.takeScreenshot("16-before-zoom");
            c.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_C); c.waitTicks(20);
            c.takeScreenshot("17-zoom");
            c.runOnClient(mc -> { if (Modules.ZOOM.sensitivity() > .5) throw new AssertionError("зум не сработал"); });
        }
    }
}
