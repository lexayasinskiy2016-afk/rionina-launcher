package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.lumen.modules.Modules;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin extends Screen {
    @Unique private long lumen$openedAt;
    @Unique private float lumen$scale = 1;

    protected HandledScreenMixin(Text t) { super(t); }

    @Unique private void lumen$zoom(DrawContext c, float k) {
        c.getMatrices().translate(width / 2f, height / 2f, 0);
        c.getMatrices().scale(k, k, 1);
        c.getMatrices().translate(-width / 2f, -height / 2f, 0);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void lumen$push(DrawContext c, int mx, int my, float d, CallbackInfo ci) {
        if (lumen$openedAt == 0) lumen$openedAt = System.nanoTime();
        lumen$scale = Modules.MENUS.enabled && Modules.MENUS.inventory.value ? .8f + .2f * Modules.MENUS.ease(lumen$openedAt) : 1;
        c.getMatrices().push();
        if (lumen$scale < 1) lumen$zoom(c, lumen$scale);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void lumen$pop(DrawContext c, int mx, int my, float d, CallbackInfo ci) { c.getMatrices().pop(); lumen$scale = 1; }

    @Inject(method = "drawSlot", at = @At("TAIL"))
    private void lumen$find(DrawContext c, net.minecraft.screen.slot.Slot s, CallbackInfo ci) { Modules.SEARCH.slot(c, s); }

    /** Затемнение мира остаётся на весь экран. */
    @WrapOperation(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;renderInGameBackground(Lnet/minecraft/client/gui/DrawContext;)V"))
    private void lumen$full(HandledScreen<?> s, DrawContext c, Operation<Void> op) {
        c.getMatrices().push();
        if (lumen$scale < 1) lumen$zoom(c, 1 / lumen$scale);
        op.call(s, c);
        c.getMatrices().pop();
    }
}
