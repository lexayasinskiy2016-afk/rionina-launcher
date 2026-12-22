package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.lumen.core.Friends;
import dev.lumen.modules.Modules;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @ModifyReturnValue(method = "getDisplayName", at = @At("RETURN"))
    private Text lumen$friend(Text t, @Local(argsOnly = true) Entity e) {
        return t != null && Modules.FRIENDS.enabled && Modules.FRIENDS.tag.value && Friends.is(e) ? Text.literal("★ ").append(t.getString()).withColor(Friends.COLOR & 0xFFFFFF) : t;
    }
}
