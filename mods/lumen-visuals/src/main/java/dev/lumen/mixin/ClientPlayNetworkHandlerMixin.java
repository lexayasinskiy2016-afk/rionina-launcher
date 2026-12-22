package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void lumen$totem(net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket p, CallbackInfo ci) {
        var mc = MinecraftClient.getInstance();
        if (p.getStatus() != 35 || !mc.isOnThread() || mc.world == null) return;
        var e = p.getEntity(mc.world);
        if (e != null) Modules.TOTEMS.pop(e);
    }

    @Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
    private void lumen$tps(WorldTimeUpdateS2CPacket p, CallbackInfo ci) { if (MinecraftClient.getInstance().isOnThread()) Modules.STATS.onTimePacket(); }
}
