package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lumen.modules.Modules;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BackgroundRenderer.class)
public class BackgroundRendererMixin {
    /** Туман воды, лавы, слепоты не трогаем: это игровая механика. */
    @ModifyReturnValue(method = "applyFog", at = @At("RETURN"))
    private static Fog lumen$fog(Fog f) { return lumen$active() ? Modules.FOG.apply(f) : f; }

    /** Тот же цвет для фона, иначе на горизонте остаётся тёмная полоса. */
    @ModifyReturnValue(method = "getFogColor", at = @At("RETURN"))
    private static org.joml.Vector4f lumen$color(org.joml.Vector4f c) {
        if (!lumen$active()) return c;
        int k = Modules.FOG.color.get();
        return new org.joml.Vector4f((k >> 16 & 255) / 255f, (k >> 8 & 255) / 255f, (k & 255) / 255f, c.w);
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean lumen$active() {
        var mc = MinecraftClient.getInstance();
        if (!Modules.FOG.enabled || mc.player == null || mc.gameRenderer.getCamera().getSubmersionType() != CameraSubmersionType.NONE) return false;
        if (mc.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS) || mc.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.DARKNESS)) return false;
        return true;
    }
}
