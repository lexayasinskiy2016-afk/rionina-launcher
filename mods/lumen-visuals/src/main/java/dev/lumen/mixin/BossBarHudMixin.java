package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossBarHud.class)
public class BossBarHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void lumen$boss(DrawContext c, CallbackInfo ci) { if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.bossbar.value) ci.cancel(); }
}
