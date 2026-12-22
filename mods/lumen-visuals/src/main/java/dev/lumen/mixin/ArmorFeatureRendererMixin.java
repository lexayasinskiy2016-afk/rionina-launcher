package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.*;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorFeatureRenderer.class)
public class ArmorFeatureRendererMixin {
    private static final String M = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V";
    @Inject(method = M, at = @At("HEAD"))
    private void lumen$begin(MatrixStack m, VertexConsumerProvider v, int l, BipedEntityRenderState s, float a, float b, CallbackInfo ci) {
        var p = MinecraftClient.getInstance().player;
        Modules.RAINBOW.begin(p != null && s instanceof PlayerEntityRenderState q && q.id == p.getId());
    }
    @Inject(method = M, at = @At("RETURN"))
    private void lumen$end(MatrixStack m, VertexConsumerProvider v, int l, BipedEntityRenderState s, float a, float b, CallbackInfo ci) { Modules.RAINBOW.own = false; }
}
