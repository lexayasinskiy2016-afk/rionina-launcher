package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.lumen.modules.Modules;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightmapTextureManager.class)
public class LightmapTextureManagerMixin {
    /** Второй getValue() в update() читает гамму. */
    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;", ordinal = 1))
    private Object lumen$gamma(Object v) { return Modules.BRIGHT.enabled ? (Object) Modules.BRIGHT.power.value : v; }
}
