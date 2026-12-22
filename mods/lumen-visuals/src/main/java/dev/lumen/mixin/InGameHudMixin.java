package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void lumen$cross(DrawContext c, RenderTickCounter t, CallbackInfo ci) { if (Modules.CROSSHAIR.active()) ci.cancel(); }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void lumen$effects(DrawContext c, RenderTickCounter t, CallbackInfo ci) { if (Modules.POTIONS.enabled) ci.cancel(); }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true)
    private void lumen$board(DrawContext c, RenderTickCounter t, CallbackInfo ci) { if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.scoreboard.value) ci.cancel(); }

    @Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true)
    private void lumen$pumpkin(DrawContext c, Identifier id, float a, CallbackInfo ci) {
        if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.pumpkin.value && id.getPath().contains("pumpkin")) ci.cancel();
    }
}
