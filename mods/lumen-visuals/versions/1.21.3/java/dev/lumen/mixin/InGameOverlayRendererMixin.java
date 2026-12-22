package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.2–1.21.3: огонь на экране рисуется с MinecraftClient вместо VertexConsumerProvider
@Mixin(InGameOverlayRenderer.class)
public class InGameOverlayRendererMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void lumen$fire(MinecraftClient mc, MatrixStack m, CallbackInfo ci) { if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.fire.value) ci.cancel(); }
}
