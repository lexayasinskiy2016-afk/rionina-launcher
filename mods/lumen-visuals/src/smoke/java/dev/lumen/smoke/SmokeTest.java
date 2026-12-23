package dev.lumen.smoke;

import dev.lumen.core.Module;
import dev.lumen.modules.Modules;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.option.Perspective;

/**
 * Короткая проверка для каждой версии игры: мир, ночь, дождь, все функции Lumen включены сразу.
 * Игра не должна упасть ни от первого, ни от третьего лица.
 */
@SuppressWarnings("UnstableApiUsage")
public class SmokeTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext c) {
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            var s = w.getServer();
            for (String q : new String[]{"gamerule doMobSpawning false", "time set 18000", "weather rain", "summon pig ~2 ~ ~2", "summon zombie ~-3 ~ ~3"}) s.runCommand(q);
            w.getClientWorld().waitForChunksRender();
            c.runOnClient(mc -> { for (Module m : Modules.ALL) if (m.canToggle() && m != Modules.ORBIT) m.set(true); });
            c.waitTicks(80);
            c.takeScreenshot("smoke-1-night-rain");
            c.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_BACK));
            c.getInput().holdKeyFor(o -> o.forwardKey, 30);
            c.waitTicks(40);
            c.takeScreenshot("smoke-2-third-person");
            s.runCommand("time set 6000"); s.runCommand("weather clear");
            c.runOnClient(mc -> { mc.options.setPerspective(Perspective.FIRST_PERSON); mc.player.setPitch(-60); });
            c.waitTicks(40);
            c.takeScreenshot("smoke-3-day-sky");
            c.runOnClient(mc -> dev.lumen.Lumen.LOG.info("LUMEN SMOKE OK"));
        }
    }
}
