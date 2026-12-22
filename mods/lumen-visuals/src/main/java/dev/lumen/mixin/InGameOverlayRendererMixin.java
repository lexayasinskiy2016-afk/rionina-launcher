package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public class InGameOverlayRendererMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void lumen$fire(MatrixStack m, VertexConsumerProvider v, CallbackInfo ci) { if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.fire.value) ci.cancel(); }
}
