package dev.lumen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.lumen.gui.BoxTooltip;
import dev.lumen.modules.Modules;
import java.util.Optional;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.*;
import net.minecraft.item.tooltip.TooltipData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public class ItemStackMixin {
    @ModifyReturnValue(method = "getTooltipData", at = @At("RETURN"))
    private Optional<TooltipData> lumen$box(Optional<TooltipData> v) {
        ItemStack s = (ItemStack) (Object) this;
        if (v.isPresent() || !Modules.SHULKER.enabled || !(s.getItem() instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock)) return v;
        var c = s.get(DataComponentTypes.CONTAINER);
        return c == null || c.streamNonEmpty().findAny().isEmpty() ? v : Optional.of(new BoxTooltip(c.stream().toList()));
    }
}
