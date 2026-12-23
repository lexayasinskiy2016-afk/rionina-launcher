package dev.lumen;

import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.gui.*;
import dev.lumen.modules.*;
import dev.lumen.render.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.fabric.api.event.player.*;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import org.slf4j.*;

public class Lumen implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Lumen");
    public static final long START = System.currentTimeMillis();
    private static long lastHud;

    @Override public void onInitializeClient() {
        // Проверка в CI (-Dlumen.audit=true): применяем все миксины, ждём пару секунд главного меню и выходим.
        if (Boolean.getBoolean("lumen.audit")) ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
            new Thread(() -> {
                try { Thread.sleep(8000); } catch (InterruptedException ignored) {}
                mc.execute(() -> { LOG.info("LUMEN AUDIT OK"); mc.scheduleStop(); });
            }, "Lumen audit").start();
        });
        Config.load();
        Waypoints.load();
        Friends.load();
        Achievements.load();
        ChestMemory.load();
        Notes.load();
        Timers.load();
        Profiles.rescan();
        CustomSounds.rescan();
        for (Module m : Modules.ALL) if (m instanceof Pvp.SoundModule s && s.custom() && !s.file.value.isEmpty()) CustomSounds.get(s.file.value);
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("Открыть меню", InputUtil.GLFW_KEY_RIGHT_SHIFT, "Lumen Visuals"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new ClickGui());
            if (mc.currentScreen != null && mc.currentScreen.getClass() == TitleScreen.class && Modules.MAIN_MENU.enabled) mc.setScreen(new LumenTitle());
            if (mc.player == null || mc.world == null) return;
            ChestMemory.tick();
            Binds.poll(mc);
            if (mc.isPaused()) return;
            Target.tick();
            for (Module m : Modules.ALL) if (m.enabled) m.tick();
            Fx.tick();
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && player == MinecraftClient.getInstance().player) {
                if (Modules.FRIENDS.enabled && Modules.FRIENDS.protect.value && Friends.is(entity)) return ActionResult.FAIL;
                Target.attack(entity);
                for (Module m : Modules.ALL) if (m.enabled) m.onAttack(entity);
            }
            return ActionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient && player == MinecraftClient.getInstance().player && Modules.CHESTS.enabled) ChestMemory.use(hit.getBlockPos());
            return ActionResult.PASS;
        });
        ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) -> Modules.BREAK.broke(pos));
        ClientSendMessageEvents.ALLOW_CHAT.register(msg -> {
            String s = Modules.CALC.enabled && msg.startsWith("=") ? Calc.text(msg.substring(1)) : null;
            if (s != null) MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal(s).withColor(Friends.COLOR & 0xFFFFFF));
            return s == null;
        });
        TooltipComponentCallback.EVENT.register(d -> d instanceof BoxTooltip b ? b : null);

        WorldRenderEvents.BLOCK_OUTLINE.register((ctx, o) -> !Modules.OUTLINE.enabled);
        WorldRenderEvents.LAST.register(ctx -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.world == null) return;
            Modules.HIT_COLOR.update();
            float d = dev.lumen.compat.Game.tickDelta(ctx.tickCounter());
            R3 r = new R3(ctx.camera());
            r.capture(ctx.projectionMatrix());
            r.begin();
            try {
                for (Module m : Modules.ALL) if (m.enabled) m.render3D(r, d);
                Fx.render(r, d);
            } finally { r.end(); }
            Modules.PHOTO.frame(ctx.camera().getPos());
        });

        HudRenderCallback.EVENT.register((c, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud() || mc.currentScreen instanceof HudEditor) return;
            float dt = frameTime();
            for (Module m : Modules.ALL) {
                // надписи меток и таймеров идут через баннер, даже если сам модуль выключен
                if (m == Pvp.BANNER && !m.enabled) Pvp.BANNER.draw(c, Pvp.BANNER.x(), Pvp.BANNER.y(), dt, false);
                if (!m.enabled) continue;
                m.render2D(c, dev.lumen.compat.Game.tickDelta(tick));
                if (m instanceof HudModule h) h.draw(c, h.x(), h.y(), dt, false);
            }
        });

        // В игре касания крутят камеру, поэтому кнопка живёт там, где есть курсор: пауза и чат.
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!Modules.MOBILE.enabled || !Modules.MOBILE.button.value || mc.player == null) return;
            if (screen instanceof GameMenuScreen || screen instanceof ChatScreen)
                Screens.getButtons(screen).add(ButtonWidget.builder(R2.t("Lumen"), b -> mc.setScreen(new ClickGui())).dimensions(w - 76, 6, 70, 24).build());
        });

        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            Modules.SEARCH.query = "";
            if (!Modules.SEARCH.enabled || !(screen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?> hs) || screen instanceof net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen) return;
            var a = (dev.lumen.mixin.HandledScreenAccessor) hs;
            var f = new net.minecraft.client.gui.widget.TextFieldWidget(mc.textRenderer, a.lumen$x() + 2, Math.max(2, a.lumen$y() - 17), 100, 14, R2.t("Поиск"));
            f.setPlaceholder(net.minecraft.text.Text.literal("Найти предмет").withColor(0x8D94A9));
            f.setChangedListener(s -> Modules.SEARCH.query = s);
            Screens.getButtons(screen).add(f);
            // пока пишешь в поле, буквы не должны закрывать инвентарь
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, key, scan, mods) -> {
                if (!f.isFocused() || key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) return true;
                f.keyPressed(key, scan, mods);
                return false;
            });
        });

        ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> { Modules.STATS.reset(); Fx.clear(); Waypoints.active = null; Modules.TOTEMS.reset(); ChatTools.reset(); });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> { Config.save(); Music.stop(); Track.stop(); });
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> CustomImages.rescan());
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> Commands.register(d));
        LOG.info("Lumen Visuals: функций {}", Modules.ALL.size());
    }

    /** Время кадра в секундах для анимаций HUD. */
    public static float frameTime() {
        long now = System.nanoTime();
        float dt = Math.min(.1f, (now - lastHud) / 1e9f);
        lastHud = now;
        return dt;
    }
}
