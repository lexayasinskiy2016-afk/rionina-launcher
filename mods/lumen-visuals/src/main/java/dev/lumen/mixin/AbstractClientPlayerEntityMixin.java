package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lumen.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractClientPlayerEntity.class)
public class AbstractClientPlayerEntityMixin {
    @ModifyReturnValue(method = "getSkinTextures", at = @At("RETURN"))
    private SkinTextures lumen$cape(SkinTextures s) { return Modules.CAPE.enabled && (Object) this == MinecraftClient.getInstance().player ? Modules.CAPE.apply(s) : s; }
}
