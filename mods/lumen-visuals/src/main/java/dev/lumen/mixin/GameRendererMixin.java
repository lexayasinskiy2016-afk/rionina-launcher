package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lumen.modules.Modules;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void lumen$blur(net.minecraft.client.render.RenderTickCounter t, CallbackInfo ci) { if (Modules.BLUR.enabled) dev.lumen.render.Blur.apply(Modules.BLUR.power.f()); }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void lumen$hurt(MatrixStack m, float d, CallbackInfo ci) { if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.hurt.value) ci.cancel(); }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void lumen$bob(MatrixStack m, float d, CallbackInfo ci) { if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.bob.value) ci.cancel(); }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
    private void lumen$totem(ItemStack s, CallbackInfo ci) { if (Modules.NO_RENDER.enabled && Modules.NO_RENDER.totem.value) ci.cancel(); }

    /** Только FOV мира: changingFov=false используется для руки. */
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float lumen$zoom(float fov, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) boolean changing) { return changing ? Modules.ZOOM.apply(fov) : fov; }

    @ModifyReturnValue(method = "getBasicProjectionMatrix", at = @At("RETURN"))
    private Matrix4f lumen$aspect(Matrix4f m) {
        if (!Modules.ASPECT.enabled) return m;
        var win = net.minecraft.client.MinecraftClient.getInstance().getWindow();
        return m.m00(m.m00() * win.getFramebufferWidth() / win.getFramebufferHeight() / Modules.ASPECT.ratio.f());
    }
}
