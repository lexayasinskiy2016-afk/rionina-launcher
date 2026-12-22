package dev.lumen.test;

import static dev.lumen.test.SceneTest.*;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.gui.*;
import dev.lumen.modules.*;
import dev.lumen.render.Photo;
import java.nio.file.*;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.screen.ingame.*;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.lwjgl.glfw.GLFW;

/** Меню, сундуки, паки 1.3. */
@SuppressWarnings("UnstableApiUsage")
public class ToolsTest implements FabricClientGameTest {
    private static void click(ClientGameTestContext c, String label, int n) { c.waitTicks(3); c.runOnClient(mc -> { var s = ((ClickGui) mc.currentScreen).spot(label, n); mc.currentScreen.mouseClicked(s.x() + 3, s.y() + 3, 0); }); }
    private static void type(ClientGameTestContext c, String t) { c.runOnClient(mc -> { for (char ch : t.toCharArray()) mc.currentScreen.charTyped(ch, 0); }); }
    private static void tab(ClientGameTestContext c, Module.Category k) { c.runOnClient(mc -> { var g = (ClickGui) mc.currentScreen; g.mouseClicked(g.tabX(), g.tabY(k), 0); }); c.waitTicks(12); }

    @Override public void runTest(ClientGameTestContext c) {
        check(Calc.eval("2+2*2") == 6 && Calc.eval("(1+2)*3-4/2") == 7 && Calc.eval("1000/64") == 15.625 && Double.isNaN(Calc.eval("2+")) && Double.isNaN(Calc.eval("1/0")) && Double.isNaN(Calc.eval("абв")) && Double.isNaN(Calc.eval("(".repeat(5000))), "калькулятор");
        check(Items2.matches("алмаз", "diamond_sword", "Diamond Sword") && Items2.matches("меч", "iron_sword", "Iron Sword") && !Items2.matches("алмаз", "dirt", "Dirt"), "поиск по-русски");
        setup(c);
        Path dir = Path.of(System.getenv("LUMEN_SOUNDS"));
        c.runOnClient(mc -> { Modules.MAIN_MENU.enabled = true; Modules.FESTIVE.enabled = true; });
        c.waitTicks(25);
        c.runOnClient(mc -> check(mc.currentScreen instanceof LumenTitle, "главное меню"));
        c.takeScreenshot("t01-title");
        c.runOnClient(mc -> mc.setScreen(new ClickGui(mc.currentScreen)));
        c.waitTicks(10);
        tab(c, Module.Category.PACKS);
        // паки: вложенная папка, битый файл, перетаскивание
        c.runOnClient(mc -> {
            Modules.LOADING.enabled = true;
            try {
                mc.currentScreen.onFilesDropped(List.of(dir.resolve("broken.zip")));
                Packs.rescan(); check(Packs.installed().isEmpty(), "битый архив принят");
                check(Packs.install(dir.resolve("shader.zip")).shader(), "шейдер не узнан");
            } catch (Exception e) { throw new AssertionError(e); }
            mc.currentScreen.onFilesDropped(List.of(dir.resolve("rp.zip")));
            check(mc.getResourcePackManager().getEnabledIds().contains("file/rp.zip"), "пак не включился");
        });
        for (int i = 0; i < 400 && c.computeOnClient(mc -> mc.getOverlay() == null); i++) c.waitTicks(1);
        pause(700); c.waitTicks(2);
        c.takeScreenshot("t02-loading");
        for (int i = 0; i < 1200 && c.computeOnClient(mc -> mc.getOverlay() != null); i++) c.waitTicks(1);
        c.waitTicks(10);
        c.takeScreenshot("t03-packs");
        c.runOnClient(mc -> { mc.currentScreen.close(); check(mc.currentScreen instanceof LumenTitle, "возврат в главное меню"); Modules.MAIN_MENU.enabled = false; mc.setScreen(new TitleScreen()); });
        c.waitTicks(3);
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            var s = w.getServer();
            for (String q : new String[]{"gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "kill @e[type=!player]", "time set 6000", "gamemode survival @a", "tp @a 0.5 -60 0.5 0 40",
                "setblock 0 -60 2 chest[facing=north]{Items:[{Slot:0b,id:diamond,count:5},{Slot:3b,id:dirt,count:64},{Slot:10b,id:diamond_sword,count:1},{Slot:13b,id:shulker_box,count:1,components:{container:[{slot:0,item:{id:totem_of_undying,count:1}},{slot:4,item:{id:golden_apple,count:12}},{slot:20,item:{id:ender_pearl,count:16}}]}}]}"}) s.runCommand(q);
            w.getClientWorld().waitForChunksRender();
            c.runOnClient(mc -> only("Память сундуков", "Поиск в сундуке", "Просмотр шалкера", "Калькулятор", "Достижения", "Карта", "Заметки на экране", "Указатель пути"));
            c.waitTicks(5);
            c.getInput().pressKey(o -> o.useKey);
            c.waitForScreen(GenericContainerScreen.class); c.waitTicks(5);
            c.runOnClient(mc -> {
                var f = (TextFieldWidget) mc.currentScreen.children().stream().filter(x -> x instanceof TextFieldWidget).findFirst().orElseThrow();
                mc.currentScreen.mouseClicked(f.getX() + 4, f.getY() + 4, 0); check(f.isFocused(), "поле не выбрано");
            });
            type(c, "алмаз");
            c.getInput().pressKey(GLFW.GLFW_KEY_E); c.waitTicks(3);
            c.runOnClient(mc -> { check(mc.currentScreen instanceof GenericContainerScreen, "буква закрыла сундук"); check(Modules.SEARCH.query.equals("алмаз"), "поиск " + Modules.SEARCH.query); });
            var pos = c.computeOnClient(mc -> { var a = (dev.lumen.mixin.HandledScreenAccessor) mc.currentScreen; return new int[]{a.lumen$x(), a.lumen$y()}; });
            c.getInput().setCursorPos((pos[0] + 8 + 4 * 18 + 8) * 2, (pos[1] + 18 + 18 + 8) * 2); c.waitTicks(3);
            c.takeScreenshot("t04-chest");
            c.setScreen(() -> null); s.runCommand("tp @a 30 -60 40 0 0"); c.waitTicks(10);
            c.setScreen(ClickGui::new); c.waitTicks(8);
            tab(c, Module.Category.CHESTS);
            click(c, "поле 1", 0); type(c, "тотем"); c.waitTicks(3);
            c.takeScreenshot("t05-memory");
            click(c, "Идти", 0);
            c.runOnClient(mc -> { check(Waypoints.active != null && Waypoints.active.x == .5 && !Waypoints.list().contains(Waypoints.active), "стрелка к сундуку"); ChestMemory.load(); check(ChestMemory.find("алмаз").get(0).count() == 6, "память не сохранилась"); });
            tab(c, Module.Category.NOTES);
            click(c, "поле 1", 0); type(c, "Построить ферму железа"); click(c, "Заметка", 0);
            click(c, "поле 1", 0); type(c, "всем удачи"); click(c, "Фраза для чата", 0); c.waitTicks(3);
            c.takeScreenshot("t06-notes");
            // рисование прицела
            tab(c, Module.Category.COMBAT);
            c.runOnClient(mc -> { ((Setting.Mode) m("Прицел").settings.stream().filter(x -> x.name.equals("Вид")).findFirst().orElseThrow()).index = 1; ((ClickGui) mc.currentScreen).open(m("Прицел")); });
            c.waitTicks(15); c.takeScreenshot("t07-grid");
            tab(c, Module.Category.PACKS); c.waitTicks(2); c.takeScreenshot("t08-packs-world");
            c.setScreen(() -> null);
            c.runOnClient(mc -> { Modules.CROSSHAIR.set(true); Modules.QUICK.toggle(); check(mc.currentScreen instanceof QuickMenu, "быстрое меню"); });
            c.waitTicks(8); c.takeScreenshot("t09-quick");
            c.getInput().pressKey(GLFW.GLFW_KEY_1); c.waitTicks(3);
            c.runOnClient(mc -> { check(mc.currentScreen == null, "быстрое меню не закрылось"); mc.player.networkHandler.sendChatMessage("=1000*3/64"); });
            c.waitTicks(4); c.takeScreenshot("t10-chat-crosshair");
            c.runOnClient(mc -> { Photo.last = null; m("Моя карточка").toggle(); }); c.waitTicks(4);
            c.takeScreenshot("t11-card");
            c.runOnClient(mc -> mc.currentScreen.mouseClicked(320, 360 / 2 + 95 + 5, 0));
            for (int i = 0; i < 60 && Photo.last == null; i++) c.waitTicks(1);
            check(Photo.last != null, "карточка"); 
            c.runOnClient(mc -> { try { Files.copy(Photo.last, Path.of("card.png"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception e) { throw new AssertionError(e); }
                Modules.THEME.font.index = 1; Modules.THEME.base.hsba[0] = .85f; Modules.THEME.base.hsba[1] = .6f; Modules.THEME.base.hsba[2] = .9f; mc.setScreen(new ClickGui()); });
            c.waitTicks(10); c.takeScreenshot("t12-theme");
            c.runOnClient(mc -> { Modules.THEME.font.index = 0; mc.setScreen(null); });
        }
    }
}
