package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.render.RenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPhase.class)
public class RenderPhaseMixin {
    @Inject(method = "setupGlintTexturing", at = @At("TAIL"))
    private static void lumen$glint(float scale, CallbackInfo ci) { Modules.GLINT.begin(); }
    @Inject(method = "endDrawing", at = @At("TAIL"))
    private void lumen$end(CallbackInfo ci) { if (Modules.GLINT != null) Modules.GLINT.end(); }
}
