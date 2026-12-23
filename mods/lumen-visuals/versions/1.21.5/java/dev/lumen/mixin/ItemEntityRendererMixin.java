package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.lumen.core.GroundItem;
import dev.lumen.modules.Modules;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V";

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void lumen$state(ItemEntity e, ItemEntityRenderState s, float d, CallbackInfo ci) {
        ((GroundItem) s).lumen$ground(Modules.GROUND_ITEMS.enabled && Modules.GROUND_ITEMS.lay.value && e.isOnGround());
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private void lumen$low(MatrixStack m, float x, float y, float z, Operation<Void> op, @Local(argsOnly = true) ItemEntityRenderState s) {
        op.call(m, x, ((GroundItem) s).lumen$ground() ? dev.lumen.compat.V.itemHasDepth(s) ? .125f : .03f : y, z);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V"))
    private void lumen$flat(MatrixStack m, org.joml.Quaternionfc q, Operation<Void> op, @Local(argsOnly = true) ItemEntityRenderState s) {
        if (!((GroundItem) s).lumen$ground()) { op.call(m, q); return; }
        op.call(m, RotationAxis.POSITIVE_Y.rotation(s.uniqueOffset * 3));
        if (!dev.lumen.compat.V.itemHasDepth(s)) op.call(m, RotationAxis.POSITIVE_X.rotationDegrees(90));
    }
}
