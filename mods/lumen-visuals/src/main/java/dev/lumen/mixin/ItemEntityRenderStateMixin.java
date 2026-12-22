package dev.lumen.mixin;

import dev.lumen.core.GroundItem;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.*;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements GroundItem {
    @Unique private boolean lumen$onGround;
    @Override public void lumen$ground(boolean v) { lumen$onGround = v; }
    @Override public boolean lumen$ground() { return lumen$onGround; }
}
