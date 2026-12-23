package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRendering.class)
public class SkyRenderingMixin {
    @Inject(method = "renderTopSky", at = @At("TAIL"))
    private void lumen$sky(float r, float g, float b, CallbackInfo ci) { if (Modules.NICE_SKY.enabled) Modules.NICE_SKY.render(); }
    @ModifyConstant(method = "renderMoon", constant = {@Constant(floatValue = 20), @Constant(floatValue = -20)})
    private float lumen$moon(float v) { return Modules.NICE_SKY.enabled ? v * Modules.NICE_SKY.moon.f() : v; }
    @ModifyConstant(method = "renderSun", constant = {@Constant(floatValue = 30), @Constant(floatValue = -30)})
    private float lumen$sun(float v) { return Modules.NICE_SKY.enabled ? v * Modules.NICE_SKY.sun.f() : v; }
}
