package dev.lumen.compat;

import net.minecraft.client.render.entity.state.ItemEntityRenderState;

/** Отличия между версиями Minecraft — вариант для 1.21.2–1.21.3. */
public final class V {
    private V() {}

    public static boolean itemHasDepth(ItemEntityRenderState s) { return s.model != null && s.model.hasDepth(); }
}
