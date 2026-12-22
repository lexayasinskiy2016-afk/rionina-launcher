package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lumen.modules.Modules;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientWorld.Properties.class)
public class ClientWorldPropertiesMixin {
    @ModifyReturnValue(method = "getTimeOfDay", at = @At("RETURN"))
    private long lumen$time(long t) { return Modules.TIME.enabled ? Modules.TIME.get() : t; }
}
