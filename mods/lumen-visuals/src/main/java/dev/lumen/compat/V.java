package dev.lumen.compat;

import net.minecraft.client.render.entity.state.ItemEntityRenderState;

/** Отличия между версиями Minecraft. Этот файл — для 1.21.4; для других версий есть замена в versions/<версия>/java. */
public final class V {
    private V() {}

    /** Предмет на земле объёмный (блок), а не плоский (меч, яблоко). */
    public static boolean itemHasDepth(ItemEntityRenderState s) { return s.itemRenderState.hasDepth(); }
}
