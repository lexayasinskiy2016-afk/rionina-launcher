package dev.lumen.core;

import dev.lumen.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

public final class Binds {
    private Binds() {}
    public static void poll(MinecraftClient mc) {
        for (Module m : Modules.ALL) {
            if (m.key < 0 || m == Modules.ZOOM) continue;
            boolean down = InputUtil.isKeyPressed(mc.getWindow().getHandle(), m.key);
            if (down && !m.keyDown && mc.currentScreen == null && m.canToggle()) { m.toggle(); Modules.SOUNDS.toggle(m.enabled); }
            m.keyDown = down;
        }
    }
    public static String name(int key) { return key < 0 ? "нет" : InputUtil.fromKeyCode(key, 0).getLocalizedText().getString().toUpperCase(); }
}
