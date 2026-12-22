package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.gui.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RotatingCubeMapRenderer.class)
public class RotatingCubeMapRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void lumen$menu(DrawContext c, int w, int h, float alpha, float d, CallbackInfo ci) {
        if (!Modules.MENU_BG.enabled) return;
        Modules.MENU_BG.draw(c, w, h);
        ci.cancel();
    }
}
