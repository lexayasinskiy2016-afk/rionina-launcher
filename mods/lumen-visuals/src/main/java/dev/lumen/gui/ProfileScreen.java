package dev.lumen.gui;

import dev.lumen.core.*;
import dev.lumen.modules.*;
import dev.lumen.render.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;

/** Карточка игрока, которую можно сохранить картинкой. */
public class ProfileScreen extends Screen {
    private static final float W = 320, H = 190;
    private boolean save;
    public ProfileScreen() { super(R2.t("Lumen")); }
    private float x() { return (width - W) / 2; }
    private float y() { return (height - H) / 2 - 10; }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        float x = x(), y = y();
        R2.rect(c, 0, 0, width, height, 0xFF0B0D14);
        R2.quad(c, x, y, W, H, tone(0), tone(.2f), tone(.5f), tone(.7f));
        R2.round(c, x + 10, y + 10, 92, H - 20, 8, 0x50000000);
        InventoryScreen.drawEntity(c, (int) x + 12, (int) y + 16, (int) x + 100, (int) (y + H) - 26, 62, .06f, x + 150, y + 60, client.player);
        String n = client.player.getGameProfile().getName();
        R2.scaled(c, R2.trim(n, 60), x + 56 - R2.width(R2.trim(n, 60)) / 2, y + H - 24, 1, -1);
        R2.scaled(c, R2.trim(n, 105), x + 114, y + 14, 1.7f, -1);
        R2.text(c, "Lumen Visuals", x + 114, y + 33, 0xB0FFFFFF);
        var t = Modules.FIGHT.total();
        String[][] s = {{"Победы", "" + t.wins}, {"Смерти", "" + t.deaths}, {"Комбо", "x" + t.combo}, {"Урон", "" + Math.round(t.damage)}};
        for (int i = 0; i < 4; i++) {
            float bx = x + 114 + i * 49;
            R2.round(c, bx, y + 48, 45, 34, 6, 0x50000000);
            R2.scaled(c, s[i][1], bx + 22 - R2.width(s[i][1]) * .7f, y + 53, 1.4f, -1);
            R2.small(c, s[i][0], bx + 22 - R2.width(s[i][0]) * .4f, y + 70, 0xB0FFFFFF);
        }
        R2.text(c, "Достижения: " + Achievements.count() + " из " + Achievements.ALL.size(), x + 114, y + 92, -1);
        for (int i = 0; i < Achievements.ALL.size(); i++) {
            var a = Achievements.ALL.get(i);
            boolean on = Achievements.has(a);
            float ax = x + 114 + i % 2 * 98, ay = y + 106 + i / 2 * 12.5f;
            R2.round(c, ax, ay + 1, 6, 6, 3, on ? Friends.COLOR : 0x50FFFFFF);
            R2.scaled(c, a.title(), ax + 10, ay, .85f, on ? -1 : 0x70FFFFFF);
            if (!save && R2.in(mx, my, ax, ay - 2, 96, 12)) R2.small(c, a.desc(), width / 2f - R2.width(a.desc()) * .4f, y + H + 34, Hud.G);
        }
        if (save) { save = false; c.draw(); Photo.card(x, y, W, H); }
        float bx = width / 2f - 65, by = y + H + 10;
        boolean hov = R2.in(mx, my, bx, by, 130, 20);
        R2.round(c, bx, by, 130, 20, 6, Col.alpha(Theme.at(0), hov ? .8f : .5f), Col.alpha(Theme.at(.3f), hov ? .8f : .5f));
        R2.text(c, "Сохранить картинку", width / 2f - R2.width("Сохранить картинку") / 2, by + 6, -1);
    }
    private static int tone(float o) { return Col.lerp(Theme.at(o), 0xFF10121B, .5f) | 0xFF000000; }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (R2.in(mx, my, width / 2f - 65, y() + H + 10, 130, 20)) save = true;
        return true;
    }
    @Override public boolean shouldPause() { return false; }
}
