package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void lumen$push(AbstractClientPlayerEntity p, float d, float pitch, Hand hand, float swing, ItemStack item, float equip, MatrixStack m, VertexConsumerProvider v, int light, CallbackInfo ci) {
        m.push();
        if (item.isEmpty()) return;
        Arm arm = hand == Hand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
        if (Modules.VIEW.enabled) Modules.VIEW.apply(m, arm);
        if (Modules.ITEM_SIZE.enabled) Modules.ITEM_SIZE.apply(m, arm, item, hand == Hand.MAIN_HAND);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void lumen$pop(AbstractClientPlayerEntity p, float d, float pitch, Hand hand, float swing, ItemStack item, float equip, MatrixStack m, VertexConsumerProvider v, int light, CallbackInfo ci) { m.pop(); }

    @Inject(method = "applySwingOffset", at = @At("HEAD"), cancellable = true)
    private void lumen$swing(MatrixStack m, Arm arm, float progress, CallbackInfo ci) {
        if (!Modules.SWING.enabled) return;
        Modules.SWING.apply(m, arm, progress);
        ci.cancel();
    }
}
