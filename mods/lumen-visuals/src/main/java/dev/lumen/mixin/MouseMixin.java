package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.lumen.modules.*;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void lumen$click(long win, int button, int action, int mods, CallbackInfo ci) {
        if (action == 1 && button < 2 && MinecraftClient.getInstance().currentScreen == null) Target.click(button);
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void lumen$scroll(long win, double h, double v, CallbackInfo ci) { if (MinecraftClient.getInstance().currentScreen == null && Modules.ZOOM.onScroll(v)) ci.cancel(); }

    @ModifyExpressionValue(method = "updateMouse", at = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;smoothCameraEnabled:Z"))
    private boolean lumen$smooth(boolean v) { return v || Modules.SMOOTH_CAMERA.enabled; }

    /** Чувствительность мыши ниже во время зума. */
    @ModifyExpressionValue(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;", ordinal = 0))
    private Object lumen$sens(Object v) { return Modules.ZOOM.held() && v instanceof Double d ? (Object) (d * Math.cbrt(Modules.ZOOM.sensitivity())) : v; }
}
