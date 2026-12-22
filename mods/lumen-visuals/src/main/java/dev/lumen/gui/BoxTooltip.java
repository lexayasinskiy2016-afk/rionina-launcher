package dev.lumen.gui;

import dev.lumen.core.Col;
import dev.lumen.render.R2;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipData;

/** Содержимое шалкера в подсказке предмета. */
public record BoxTooltip(List<ItemStack> items) implements TooltipData, TooltipComponent {
    @Override public int getHeight(TextRenderer t) { return 3 * 18 + 4; }
    @Override public int getWidth(TextRenderer t) { return 9 * 18; }
    @Override public void drawItems(TextRenderer t, int x, int y, int w, int h, DrawContext c) {
        for (int i = 0; i < 27; i++) {
            int sx = x + i % 9 * 18, sy = y + i / 9 * 18;
            R2.round(c, sx + .5f, sy + .5f, 17, 17, 3, Col.alpha(-1, .1f));
            if (i >= items.size() || items.get(i).isEmpty()) continue;
            c.drawItem(items.get(i), sx + 1, sy + 1);
            c.drawStackOverlay(MinecraftClient.getInstance().textRenderer, items.get(i), sx + 1, sy + 1);
        }
    }
}
