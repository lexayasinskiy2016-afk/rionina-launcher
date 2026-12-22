package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    @Shadow private boolean visible;

    @Inject(method = "setVisible", at = @At("HEAD"))
    private void lumen$open(boolean v, CallbackInfo ci) { if (v && !visible) Modules.MENUS.tabAt = System.nanoTime(); }

    @Inject(method = "render", at = @At("HEAD"))
    private void lumen$push(DrawContext c, int w, Scoreboard s, ScoreboardObjective o, CallbackInfo ci) {
        c.getMatrices().push();
        if (Modules.MENUS.enabled && Modules.MENUS.tab.value) c.getMatrices().translate(0, (Modules.MENUS.ease(Modules.MENUS.tabAt) - 1) * 60, 0);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void lumen$pop(DrawContext c, int w, Scoreboard s, ScoreboardObjective o, CallbackInfo ci) { c.getMatrices().pop(); }
}
