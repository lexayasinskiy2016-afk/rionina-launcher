package dev.lumen.mixin;

import dev.lumen.modules.Modules;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPos(net.minecraft.util.math.Vec3d p);
    @Shadow public abstract net.minecraft.util.math.Vec3d getPos();

    @Inject(method = "update", at = @At("TAIL"))
    private void lumen$orbit(net.minecraft.world.BlockView w, net.minecraft.entity.Entity e, boolean third, boolean inverse, float d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!Modules.ORBIT.active() || !third) return;
        setRotation(Modules.ORBIT.yaw(), Modules.ORBIT.tilt());
        var eye = e.getLerpedPos(d).add(0, e.getHeight() * .7, 0);
        var back = net.minecraft.util.math.Vec3d.fromPolar(Modules.ORBIT.tilt(), ((Camera) (Object) this).getYaw()).multiply(-Modules.ORBIT.distance());
        // в стены камеру не пускаем
        var hit = e.getWorld().raycast(new net.minecraft.world.RaycastContext(eye, eye.add(back), net.minecraft.world.RaycastContext.ShapeType.VISUAL, net.minecraft.world.RaycastContext.FluidHandling.NONE, e));
        setPos(eye.add(hit.getPos().subtract(eye).multiply(.92)));
    }

    @ModifyVariable(method = "clipToSpace", at = @At("HEAD"), argsOnly = true)
    private float lumen$distance(float d) { return Modules.THIRD.enabled ? Modules.THIRD.get() * d / 4 : d; }
}
