package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {
    @Inject(method = "scale(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V", at = @At("TAIL"))
    private void lumen$scale(PlayerEntityRenderState s, MatrixStack m, CallbackInfo ci) {
        var p = MinecraftClient.getInstance().player;
        if (!Modules.SIZE.enabled || p == null || s.id != p.getId()) return;
        float k = Modules.SIZE.size.f();
        m.scale(k, k, k);
    }
}
