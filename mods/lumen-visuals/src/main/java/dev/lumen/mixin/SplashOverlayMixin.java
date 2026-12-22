package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.lumen.modules.Modules;
import java.util.function.Function;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashOverlay.class)
public class SplashOverlayMixin {
    @Shadow private float progress;
    @Unique private boolean lumen$second;

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(Lnet/minecraft/client/render/RenderLayer;IIIII)V"), index = 5)
    private int lumen$back(int c) { return Modules.LOADING.enabled ? c & 0xFF000000 | 0x0B0D16 : c; }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Ljava/util/function/Function;Lnet/minecraft/util/Identifier;IIFFIIIIIII)V"))
    private void lumen$logo(DrawContext c, Function<?, ?> f, Identifier id, int x, int y, float u, float v, int w, int h, int rw, int rh, int tw, int th, int color, Operation<Void> op) {
        if (!Modules.LOADING.enabled) { op.call(c, f, id, x, y, u, v, w, h, rw, rh, tw, th, color); return; }
        // логотип состоит из двух половин, свой экран рисуем один раз
        if (!(lumen$second = !lumen$second)) return;
        Modules.LOADING.draw(c, (color >>> 24) / 255f);
    }

    @Inject(method = "renderProgressBar", at = @At("HEAD"), cancellable = true)
    private void lumen$bar(DrawContext c, int x0, int y0, int x1, int y1, float a, CallbackInfo ci) {
        if (!Modules.LOADING.enabled) return;
        Modules.LOADING.bar(c, progress, a);
        ci.cancel();
    }
}
