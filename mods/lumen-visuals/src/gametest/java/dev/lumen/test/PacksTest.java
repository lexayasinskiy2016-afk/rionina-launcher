package dev.lumen.test;

import static dev.lumen.test.SceneTest.*;

import dev.lumen.core.*;
import java.nio.file.*;
import net.fabricmc.fabric.api.client.gametest.v1.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;

/** Настоящий Modrinth и настоящий Iris, если он есть. Нужна сеть, поэтому запускается отдельно. */
@SuppressWarnings("UnstableApiUsage")
public class PacksTest implements FabricClientGameTest {
    private static void ready(ClientGameTestContext c) { for (int i = 0; i < 2000 && (Packs.busy || c.computeOnClient(mc -> mc.getOverlay() != null)); i++) { pause(20); c.waitTicks(1); } c.waitTicks(3); }
    @Override public void runTest(ClientGameTestContext c) {
        setup(c);
        c.runOnClient(mc -> Packs.search("default dark mode", false)); ready(c);
        check(!Packs.found.isEmpty(), "поиск: " + Packs.status);
        var f = Packs.found.stream().filter(x -> x.slug().equals("default-dark-mode")).findFirst().orElse(Packs.found.get(0));
        c.runOnClient(mc -> Packs.download(f)); ready(c);
        c.runOnClient(mc -> check(Packs.installed().stream().anyMatch(p -> !p.shader() && Packs.on(p)), "скачанный пак: " + Packs.status));
        System.out.println("LUMEN пак: " + Packs.status);
        c.takeScreenshot("p1-pack");
        c.runOnClient(mc -> Packs.search("", true)); ready(c);
        check(Packs.found.size() > 5 && Packs.found.get(0).shader(), "поиск шейдеров: " + Packs.status);
        System.out.println("LUMEN первый: " + Packs.found.get(0)); if (!Packs.iris()) return;
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            w.getServer().runCommand("time set 6000"); w.getClientWorld().waitForChunksRender();
            c.runOnClient(mc -> only("Питомец", "Красивое небо", "Следы на земле")); c.waitTicks(10);
            c.takeScreenshot("p2-off");
            var p = c.computeOnClient(mc -> { try { var k = Packs.install(Path.of(System.getenv("LUMEN_SOUNDS")).resolve("invert.zip")); System.out.println("LUMEN шейдер: " + Packs.set(k, true)); return k; } catch (Exception e) { throw new AssertionError(e); } });
            c.waitTicks(30); check(c.computeOnClient(mc -> Packs.on(p)), "шейдер не включился");
            c.takeScreenshot("p3-shader");
            c.runOnClient(mc -> { Packs.set(p, false); check(!Packs.on(p), "шейдер не выключился"); });
            c.waitTicks(20); c.takeScreenshot("p4-off");
            c.runOnClient(mc -> Packs.download(Packs.found.get(0))); ready(c); c.waitTicks(10);
            String st = c.computeOnClient(mc -> Packs.status); System.out.println("LUMEN популярный шейдер: " + st);
            check(st.startsWith("Включён"), st);
            c.takeScreenshot("p5-real");
        }
    }
}
