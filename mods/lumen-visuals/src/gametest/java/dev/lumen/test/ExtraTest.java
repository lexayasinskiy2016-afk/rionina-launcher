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
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.*;
import net.minecraft.text.*;

/** Функции 1.2. */
@SuppressWarnings("UnstableApiUsage")
public class ExtraTest implements FabricClientGameTest {
    private static void check(boolean ok, String s) { if (!ok) throw new AssertionError(s); }
    private static Module m(String n) { return Modules.ALL.stream().filter(x -> x.name.equals(n)).findFirst().orElseThrow(() -> new AssertionError(n)); }
    private static void click(ClientGameTestContext c, String label, int n) {
        c.waitTicks(3);
        c.runOnClient(mc -> { var s = ((ClickGui) mc.currentScreen).spot(label, n); mc.currentScreen.mouseClicked(s.x() + 3, s.y() + 3, 0); });
    }
    private static void type(ClientGameTestContext c, String t) { c.runOnClient(mc -> { for (char ch : t.toCharArray()) mc.currentScreen.charTyped(ch, 0); }); }
    private static void tab(ClientGameTestContext c, Module.Category k) { c.runOnClient(mc -> { var g = (ClickGui) mc.currentScreen; g.mouseClicked(g.tabX(), g.tabY(k), 0); }); c.waitTicks(15); }
    private static void pause(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }

    @Override public void runTest(ClientGameTestContext c) {
        check(Timers.parse("10") == 600 && Timers.parse("90с") == 90 && Timers.parse("1ч 30м") == 5400 && Timers.parse("1:30") == 90 && Timers.parse("abc") < 0 && Timers.parse("10x") < 0 && Timers.parse("") < 0, "время");
        check(Arrays.equals(ChatTools.coords("<Vasya> босс тут: 1200 64 -500"), new String[]{"1200", "64", "-500", "босс тут"}), "чат 1");
        check(ChatTools.coords("X: 100 Y: 70 Z: -30")[2].equals("-30"), "чат 2");
        for (String s : new String[]{"22/12/2026 11:24", "1 2 3", "купил 5 за 100", "ip 192.168.1.1 100", "Online: 12:30:45"}) check(ChatTools.coords(s) == null, "ложная метка: " + s);
        Path dir = Path.of(System.getenv("LUMEN_SOUNDS"));
        c.runOnClient(mc -> {
            mc.getWindow().setWindowedSize(1280, 720); mc.options.getGuiScale().setValue(2); mc.onResolutionChanged();
            Modules.MOBILE.enabled = false; Modules.THEME.eco.value = false;
            for (Module x : Modules.ALL) if (x.canToggle()) x.set(false);
            Modules.MENU_BG.enabled = true;
        });
        c.waitTicks(10);
        c.takeScreenshot("e01-title");
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            var s = w.getServer();
            for (String q : new String[]{"gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "difficulty easy", "kill @e[type=!player]", "time set 6000", "gamemode survival @a", "tp @a 0.5 -60 0.5 0 10", "item replace entity @a weapon.mainhand with diamond_sword"}) s.runCommand(q);
            w.getClientWorld().waitForChunksRender();

            // профили
            c.setScreen(ClickGui::new); c.waitTicks(10);
            tab(c, Module.Category.CLIENT);
            click(c, "Красота", 0);
            c.runOnClient(mc -> check(m("Крылья").enabled && m("Китайская шляпа").enabled && !m("Маленькие предметы").enabled, "Красота"));
            click(c, "поле 1", 0); type(c, "Мой стиль"); click(c, "Сохранить", 0);
            click(c, "Макс. FPS", 0);
            c.runOnClient(mc -> check(!m("Крылья").enabled && Modules.MOBILE.eco(), "FPS"));
            c.waitTicks(10);
            c.takeScreenshot("e02-profiles");
            click(c, "Включить", 0);
            c.runOnClient(mc -> {
                check(m("Крылья").enabled && !Modules.MOBILE.eco(), "свой профиль не загрузился");
                try {
                    Path f = Files.createTempDirectory("p").resolve("От друга.json"); Files.copy(Profiles.DIR.resolve("Мой стиль.json"), f);
                    mc.currentScreen.onFilesDropped(List.of(f));
                    check(Profiles.names().contains("От друга"), "профиль друга");
                    Path bad = f.resolveSibling("bad.json"); Files.writeString(bad, "{\"a\":1}");
                    mc.currentScreen.onFilesDropped(List.of(bad));
                    check(!Profiles.names().contains("bad"), "чужой json принят");
                } catch (java.io.IOException e) { throw new AssertionError(e); }
            });
            // таймеры и друзья через меню
            tab(c, Module.Category.TIMERS);
            click(c, "поле 1", 0); type(c, "Босс"); click(c, "10м", 0);
            click(c, "поле 1", 0); type(c, "Сундук"); click(c, "поле 2", 0); type(c, "1ч 5м"); click(c, "Запустить", 0);
            c.waitTicks(15);
            c.takeScreenshot("e03-timers");
            c.runOnClient(mc -> { check(Timers.list().size() == 2, "таймеры"); Timers.load(); check(Timers.list().size() == 2, "таймеры не сохранились"); });
            tab(c, Module.Category.FRIENDS);
            click(c, "поле 1", 0); type(c, "Drug_2026"); click(c, "Добавить", 0);
            c.runOnClient(mc -> check(Friends.is("drug_2026"), "друг"));

            // картинки
            c.runOnClient(mc -> {
                try {
                    String cape = CustomImages.add(dir.resolve("cape.jpg")), wing = CustomImages.add(dir.resolve("wing.png"));
                    Modules.CAPE.image.value = cape; Modules.CAPE.onFile();
                    for (Setting q : m("Крылья").settings) if (q instanceof Setting.Image i) i.value = wing;
                    m("Крылья").onFile();
                    check(CustomImages.get(cape) != null && CustomImages.cape(cape) != null && CustomImages.get(wing) != null, "картинки");
                    Files.write(CustomImages.DIR.resolve("bad.png"), new byte[]{1, 2, 3}); check(CustomImages.get("bad.png") == null, "битая картинка");
                } catch (java.io.IOException e) { throw new AssertionError(e); }
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                for (String n : new String[]{"Орбита", "Магический круг", "Частицы мира"}) m(n).enabled = false;
                mc.setScreen(null);
            });
            c.waitTicks(40);
            c.takeScreenshot("e04-cape-wings");
            c.runOnClient(mc -> { m("Крылья").enabled = false; m("Китайская шляпа").enabled = false; });
            c.waitTicks(5);
            c.takeScreenshot("e05-cape");

            // друг рядом, предметы на земле, чат
            c.runOnClient(mc -> {
                mc.options.setPerspective(Perspective.FIRST_PERSON);
                Modules.CARD.enabled = Modules.FRIENDS.enabled = m("Таймеры на экране").enabled = m("Метки в мире").enabled = m("Указатель пути").enabled = true;
                var p = new OtherClientPlayerEntity(mc.world, new GameProfile(UUID.nameUUIDFromBytes("d".getBytes()), "Drug_2026"));
                p.setId(-78); p.refreshPositionAndAngles(-1.5, -60, 5, 200, 0); p.setHeadYaw(200); p.setBodyYaw(200);
                mc.world.addEntity(p);
            });
            int i = 0;
            for (String it : new String[]{"diamond_sword", "nether_star", "enchanted_golden_apple", "dirt", "apple", "chest"})
                s.runCommand("summon item " + (-0.5 + i++ * .55) + " -59.9 3.6 {Item:{id:" + it + ",count:1},PickupDelay:32767,Motion:[0.0,0.0,0.0]}");
            c.runOnClient(mc -> {
                var h = mc.inGameHud.getChatHud();
                h.addMessage(Text.literal("<Vasya> привет"));
                for (int k = 0; k < 3; k++) h.addMessage(Text.literal("[Сервер] Заходи на сайт"));
                h.addMessage(Text.literal("<Petya> " + mc.getSession().getUsername() + " иди сюда"));
                h.addMessage(Text.literal("<Vasya> Босс: 1200 64 -500"));
            });
            c.waitTicks(30);
            c.takeScreenshot("e06-friend-items-chat");
            c.runOnClient(mc -> {
                mc.interactionManager.attackEntity(mc.player, mc.world.getEntityById(-78));
                check(Target.entity == null, "друг стал целью");
                mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen(""));
                mc.currentScreen.handleTextClick(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lumen point 1200 64 -500 Босс")));
                check(Waypoints.active != null && Waypoints.active.x == 1200 && Waypoints.active.name.equals("Босс"), "метка из чата");
                mc.player.networkHandler.sendCommand("lumen timer 1с Проверка");
                check(Timers.list().size() == 3, "команда таймера");
                mc.setScreen(null);
                mc.world.removeEntity(-78, Entity.RemovalReason.DISCARDED);
            });
            s.runCommand("kill @e[type=item]");
            pause(1100); c.waitTicks(12);
            c.runOnClient(mc -> check(Timers.list().size() == 2, "таймер не сработал"));
            c.takeScreenshot("e07-timer-done");

            // бой и тотем
            c.runOnClient(mc -> { Waypoints.active = null; Modules.CHAT.enabled = false; mc.inGameHud.getChatHud().clear(true); Modules.TOTEMS.enabled = Modules.FIGHT.enabled = true; });
            s.runCommand("summon husk 0.5 -60 3 {NoAI:1b,Health:20f}"); c.waitTicks(8);
            s.runCommand("damage @p 3 minecraft:magic");
            for (i = 0; i < 9 && c.computeOnClient(mc -> Modules.FIGHT.result()).isEmpty(); i++) {
                c.runOnClient(mc -> { for (var e : mc.world.getEntities()) if (e instanceof LivingEntity l && l != mc.player && l.isAlive()) { mc.interactionManager.attackEntity(mc.player, l); break; } });
                c.waitTicks(14);
            }
            c.runOnClient(mc -> check(Modules.FIGHT.result().equals("Победа") && Modules.FIGHT.hits() >= 2 && Math.abs(Modules.FIGHT.dealt() - 20) < .6, "статистика " + Modules.FIGHT.hits() + " " + Modules.FIGHT.dealt()));
            c.takeScreenshot("e08-fight");
            s.runCommand("item replace entity @p weapon.offhand with totem_of_undying"); s.runCommand("damage @p 100 minecraft:magic"); c.waitTicks(5);
            c.runOnClient(mc -> check(Modules.TOTEMS.used(mc.player) == 1, "тотем не посчитан"));
            c.takeScreenshot("e09-totem");

            // размытие, инвентарь, музыка
            s.runCommand("summon husk 0.5 -60 5 {NoAI:1b}"); c.waitTicks(60);
            c.runOnClient(mc -> { Modules.BLUR.enabled = true; Modules.BLUR.power.value = .85; m("Музыка").enabled = true; });
            for (i = 0; i < 8; i++) { c.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() + 4)); c.waitTicks(1); }
            c.takeScreenshot("e10-blur");
            c.runOnClient(mc -> { Modules.BLUR.set(false); for (Setting q : Modules.MENUS.settings) if (q instanceof Setting.Num n) n.value = .6; });
            c.waitTicks(45);
            c.setScreen(() -> new InventoryScreen(net.minecraft.client.MinecraftClient.getInstance().player));
            c.takeScreenshot("e11-inventory-anim"); pause(800); c.waitTicks(3);
            c.takeScreenshot("e12-inventory");
            c.runOnClient(mc -> { check(Music.track != null && Music.track.title().equals("Песня"), "музыка " + Music.track + Music.error); mc.setScreen(null); });
            // смерть
            var ds = (Pvp.SoundModule) m("Звук моей смерти");
            c.runOnClient(mc -> { try { ds.use(CustomSounds.add(dir.resolve("two.ogg"))); CustomSounds.get("two.ogg").get(); } catch (Exception e) { throw new AssertionError(e); } ds.enabled = true; });
            s.runCommand("clear @a"); s.runCommand("kill @a"); c.waitTicks(20); pause(1000);
            c.runOnClient(mc -> { mc.player.requestRespawn(); mc.setScreen(null); });
            c.waitTicks(10);
        }
    }
}
