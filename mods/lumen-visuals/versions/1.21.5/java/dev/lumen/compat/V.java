package dev.lumen.compat;

import net.minecraft.client.render.entity.state.ItemEntityRenderState;

/** Отличия между версиями Minecraft. Копия для 1.21.5+. */
public final class V {
    private V() {}

    /** Предмет на земле объёмный (блок), а не плоский (меч, яблоко): толщина модели больше 1/16. */
    public static boolean itemHasDepth(ItemEntityRenderState s) {
        float[] z = {Float.MAX_VALUE, -Float.MAX_VALUE};
        s.itemRenderState.load(v -> { z[0] = Math.min(z[0], v.z()); z[1] = Math.max(z[1], v.z()); });
        return z[1] - z[0] > .0625f;
    }
}
