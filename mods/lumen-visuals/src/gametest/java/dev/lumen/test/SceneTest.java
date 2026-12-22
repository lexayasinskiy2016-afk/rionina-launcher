package dev.lumen.test;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.modules.*;
import dev.lumen.render.*;
import java.nio.file.*;
import net.fabricmc.fabric.api.client.gametest.v1.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.*;

/** Мир и персонаж 1.3. */
@SuppressWarnings("UnstableApiUsage")
public class SceneTest implements FabricClientGameTest {
    static void check(boolean ok, String s) { if (!ok) throw new AssertionError(s); }
    static Module m(String n) { return Modules.ALL.stream().filter(x -> x.name.equals(n)).findFirst().orElseThrow(() -> new AssertionError(n)); }
    static void pause(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
    static void only(String... n) { for (Module x : Modules.ALL) if (x.canToggle()) x.set(false); for (String s : n) m(s).set(true); }
    static void setup(ClientGameTestContext c) {
        c.runOnClient(mc -> { mc.getWindow().setWindowedSize(1280, 720); mc.options.getGuiScale().setValue(2); mc.onResolutionChanged(); Modules.MOBILE.enabled = false; Modules.THEME.eco.value = false; only(); });
        c.waitTicks(5);
    }

    @Override public void runTest(ClientGameTestContext c) {
        setup(c);
        Path dir = Path.of(System.getenv("LUMEN_SOUNDS"));
        try (TestSingleplayerContext w = c.worldBuilder().create()) {
            var s = w.getServer();
            for (String q : new String[]{"gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "difficulty easy", "kill @e[type=!player]", "time set 18000", "gamemode survival @a", "tp @a 0.5 -60 0.5 0 -25",
                "item replace entity @a weapon.mainhand with diamond_sword[enchantment_glint_override=true]", "item replace entity @a armor.chest with diamond_chestplate[enchantment_glint_override=true]", "item replace entity @a armor.legs with iron_leggings", "item replace entity @a armor.head with diamond_helmet", "item replace entity @a armor.feet with diamond_boots"}) s.runCommand(q);
            w.getClientWorld().waitForChunksRender();
            c.runOnClient(mc -> only("Красивое небо", "Красивая погода", "Праздник", "Питомец", "Цвет зачарования", "Карта"));
            c.waitTicks(60);
            c.takeScreenshot("s01-aurora-pet"); c.runOnClient(mc -> mc.player.setYaw(150)); c.waitTicks(25); c.takeScreenshot("s01b-aurora");
            c.runOnClient(mc -> { for (Setting q : Modules.NICE_SKY.settings) { if (q instanceof Setting.Bool b) b.value = false; if (q instanceof Setting.Image i) try { i.value = CustomImages.add(dir.resolve("cape.jpg")); } catch (Exception e) { throw new AssertionError(e); } } mc.player.setPitch(-70); });
            c.waitTicks(3);
            c.takeScreenshot("s02-picture-sky");
            s.runCommand("time set 6000"); s.runCommand("weather rain");
            for (int i = 0; i < 6; i++) for (int j = 0; j < 6; j++) s.runCommand("setblock " + (6 + i) + " -60 " + (8 + j) + " " + new String[]{"red_wool", "gold_block", "lime_wool"}[(i + j) % 3]);
            c.runOnClient(mc -> { Modules.NICE_SKY.set(false); m("Следы на земле").set(true); mc.player.setPitch(35); mc.player.setYaw(0); });
            c.waitTicks(20);
            c.getInput().holdKeyFor(o -> o.forwardKey, 30);
            c.runOnClient(mc -> { mc.player.setYaw(180); });
            c.waitTicks(40);
            c.takeScreenshot("s03-rain-prints-map");
            s.runCommand("weather clear");
            // броня и эмоции
            c.runOnClient(mc -> { only("Радужная броня", "Цвет зачарования", "Эмоции", "Питомец"); Modules.EMOTES.play(0); mc.player.setPitch(5); });
            c.waitTicks(20); c.takeScreenshot("s04-wave-armor");
            for (int e : new int[]{1, 3, 4, 5}) { c.runOnClient(mc -> Modules.EMOTES.play(e)); c.waitTicks(14); c.takeScreenshot("s05-emote" + e); }
            c.runOnClient(mc -> { Modules.EMOTES.stop(); check(mc.options.getPerspective() == Perspective.FIRST_PERSON, "камера не вернулась"); });
            for (int p : new int[]{1, 2}) { c.runOnClient(mc -> ((Setting.Mode) m("Питомец").settings.get(0)).index = p); c.waitTicks(3); c.takeScreenshot("s06-pet" + p); }
            // трещины, облёт, фото
            c.runOnClient(mc -> { only("Разрушение блоков"); mc.player.setPitch(75); });
            c.waitTicks(3);
            c.getInput().holdKey(o -> o.attackKey); c.waitTicks(12); c.takeScreenshot("s07-cracks"); c.waitTicks(14); c.getInput().releaseKey(o -> o.attackKey); c.waitTicks(2);
            c.takeScreenshot("s08-shards");
            s.runCommand("tp @a 9.5 -60 4 0 10"); s.runCommand("summon pig 9.5 -60 12 {NoAI:1b}");
            c.runOnClient(mc -> { only(); Modules.ORBIT.set(true); check(Modules.ORBIT.enabled, "облёт"); });
            c.waitTicks(20);
            float y0 = c.computeOnClient(mc -> mc.gameRenderer.getCamera().getYaw()); c.waitTicks(10);
            check(c.computeOnClient(mc -> mc.gameRenderer.getCamera().getYaw()) != y0, "камера не летит");
            c.takeScreenshot("s09-orbit");
            c.runOnClient(mc -> { Photo.last = null; Modules.PHOTO.toggle(); });
            for (int i = 0; i < 80 && Photo.last == null; i++) c.waitTicks(1);
            check(Photo.last != null && Files.exists(Photo.last), "фото");
            c.runOnClient(mc -> { check(!mc.options.hudHidden, "интерфейс не вернулся"); try { Files.copy(Photo.last, Path.of("photo.png"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception e) { throw new AssertionError(e); } Modules.ORBIT.set(false); });
            // бой: повтор, сердца, музыка, голос
            s.runCommand("kill @e[type=pig]"); s.runCommand("tp @a 0.5 -60 0.5 0 10"); s.runCommand("item replace entity @a weapon.mainhand with diamond_sword"); c.waitTicks(25);
            s.runCommand("summon husk 0.5 -60 3 {NoAI:1b,Health:20f}");
            c.runOnClient(mc -> { only("Повтор победы", "Эффект убийства", "Музыка в бою", "Голос", "Статистика боя", "Достижения"); ((Setting.Mode) m("Эффект убийства").settings.get(0)).index = 4;
                try { ((Setting.Sound) m("Музыка в бою").settings.get(0)).value = CustomSounds.add(dir.resolve("three.mp3")); } catch (Exception e) { throw new AssertionError(e); } });
            c.waitTicks(20);
            boolean music = false;
            for (int i = 0; i < 9 && !Modules.VOICE.said.equals("Убийство"); i++) {
                c.runOnClient(mc -> { for (var e : mc.world.getEntities()) if (e instanceof LivingEntity l && l != mc.player && l.isAlive()) { mc.interactionManager.attackEntity(mc.player, l); mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND); break; } });
                c.waitTicks(14); music |= c.computeOnClient(mc -> Track.playing());
            }
            check(music, "музыка в бою"); check(Modules.VOICE.said.equals("Убийство"), "голос");
            c.takeScreenshot("s10-hearts");
            for (int i = 0; i < 60 && Modules.REPLAY.frames() == 0; i++) c.waitTicks(1);
            check(Modules.REPLAY.frames() > 5, "повтор пуст"); c.waitTicks(22); c.takeScreenshot("s11-replay");
            c.waitTicks(30); c.takeScreenshot("s12-replay2");
        }
    }
}
