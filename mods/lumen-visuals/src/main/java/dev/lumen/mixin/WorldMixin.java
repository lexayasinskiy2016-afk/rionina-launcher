package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lumen.modules.Modules;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(World.class)
public class WorldMixin {
    @Shadow @Final public boolean isClient;

    @ModifyReturnValue(method = "getRainGradient", at = @At("RETURN"))
    private float lumen$rain(float v) { return isClient && Modules.WEATHER.enabled ? (Modules.WEATHER.type.is(0) ? 0 : 1) : v; }

    @ModifyReturnValue(method = "getThunderGradient", at = @At("RETURN"))
    private float lumen$thunder(float v) { return isClient && Modules.WEATHER.enabled ? (Modules.WEATHER.type.is(2) ? 1 : 0) : v; }
}
