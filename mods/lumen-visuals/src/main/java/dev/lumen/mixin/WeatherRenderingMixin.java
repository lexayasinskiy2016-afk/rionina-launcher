package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.lumen.modules.Modules;
import net.minecraft.client.render.WeatherRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WeatherRendering.class)
public class WeatherRenderingMixin {
    @ModifyExpressionValue(method = "renderPieces", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/ColorHelper;getWhite(F)I"))
    private int lumen$rain(int c) { return Modules.NICE_WEATHER.enabled && Modules.NICE_WEATHER.tint.value ? c & 0xFF000000 | Modules.NICE_WEATHER.rain.get() & 0xFFFFFF : c; }
}
