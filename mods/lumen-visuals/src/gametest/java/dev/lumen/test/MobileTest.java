package dev.lumen.test;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.gui.*;
import dev.lumen.modules.*;
import net.fabricmc.fabric.api.client.gametest.v1.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.GameMenuScreen;

/** Экран телефона 600x270 и жесты пальцем. */
@SuppressWarnings("UnstableApiUsage")
public class MobileTest implements FabricClientGameTest {
    private static void check(boolean ok, String s) { if (!ok) throw new AssertionError(s); }

    @Override public void runTest(ClientGameTestContext c) {
        for (int i = 0; i < 4000; i++) {
            int rgb = (int) (Math.random() * 0xFFFFFF); float[] h = Col.toHsb(rgb);
            check((Col.hsb(h[0], h[1], h[2]) & 0xFFFFFF) == rgb, "цвет " + Integer.toHexString(rgb));
        }
        c.runOnClient(mc -> {
            for (Module m : Modules.ALL) if (m.canToggle()) m.enabled = m instanceof Hud.Watermark || m instanceof Hud.Keys || m instanceof Hud.TargetHud;
            Modules.MOBILE.enabled = true;
            mc.getWindow().setWindowedSize(1200, 540); mc.options.getGuiScale().setValue(2); mc.onResolutionChanged();
        });
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            w.getClientWorld().waitForChunksRender();
            c.setScreen(() -> new GameMenuScreen(true)); c.waitTicks(5);
            c.takeScreenshot("m1-pause");
            c.runOnClient(mc -> {
                var b = Screens.getButtons(mc.currentScreen).stream().filter(x -> x.getMessage().getString().equals("Lumen")).findFirst().orElseThrow();
                mc.currentScreen.mouseClicked(b.getX() + 5, b.getY() + 5, 0);
                check(mc.currentScreen instanceof ClickGui, "кнопка не открыла меню");
            });
            c.waitTicks(25);
            c.takeScreenshot("m2-menu");
            c.runOnClient(mc -> { mc.currentScreen.mouseClicked(40, 47, 0); mc.currentScreen.mouseReleased(40, 47, 0); });
            c.waitTicks(40);
            Module first = Modules.ALL.get(0);
            double x = 20 + 98 + 8 + 20, y = 3 + 34 + 14; // окно 560x264
            c.runOnClient(mc -> {
                var s = mc.currentScreen;
                boolean was = first.enabled;
                s.mouseClicked(x, y, 0); s.mouseReleased(x, y, 0);
                check(first.enabled != was, "тап не переключил");
                s.mouseClicked(x, y, 0); s.mouseReleased(x, y, 0);
                s.mouseClicked(x, y + 100, 0);
                for (int i = 1; i <= 10; i++) s.mouseDragged(x, y + 100 - i * 8, 0, 0, -8);
                s.mouseReleased(x, y + 20, 0);
            });
            c.waitTicks(40);
            c.takeScreenshot("m3-swiped");
            c.runOnClient(mc -> { check(first.enabled, "свайп что-то переключил");
                var g = (ClickGui) mc.currentScreen; double ty = g.tabY(Module.Category.CLIENT); g.mouseClicked(40, ty, 0); g.mouseReleased(40, ty, 0); });
            c.waitTicks(10);
            c.runOnClient(mc -> mc.currentScreen.mouseClicked(x, y + 92, 0)); // долгое нажатие на «Тему»
            c.waitTicks(40);
            c.runOnClient(mc -> mc.currentScreen.mouseReleased(x, y, 0));
            c.waitTicks(40);
            c.takeScreenshot("m4-settings");
            c.runOnClient(mc -> {
                var s = mc.currentScreen; double before = Modules.THEME.speed.value, sy = 3 + 34 + 2 + 35 + 26 + 17;
                s.mouseClicked(x + 60, sy, 0); s.mouseDragged(x + 200, sy, 0, 140, 0); s.mouseDragged(x + 260, sy, 0, 60, 0); s.mouseReleased(x + 260, sy, 0);
                check(Modules.THEME.speed.value > before, "ползунок не сдвинулся");
            });
            c.setScreen(HudEditor::new); c.waitTicks(10);
            c.takeScreenshot("m5-editor");
            c.runOnClient(mc -> { mc.currentScreen.mouseClicked(300, 140, 0); check(mc.currentScreen instanceof ClickGui, "кнопка «Готово»"); });
            c.setScreen(() -> null);
        }
    }
}
