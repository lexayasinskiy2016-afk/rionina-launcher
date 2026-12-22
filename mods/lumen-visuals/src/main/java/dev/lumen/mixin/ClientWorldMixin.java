package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lumen.modules.Modules;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {
    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"))
    private int lumen$sky(int c) { return Modules.SKY.enabled ? Modules.SKY.color.get() | 0xFF000000 : c; }
}
