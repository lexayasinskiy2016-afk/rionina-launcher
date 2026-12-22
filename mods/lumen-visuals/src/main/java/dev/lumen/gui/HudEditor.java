package dev.lumen.gui;

import dev.lumen.Lumen;
import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.modules.Modules;
import dev.lumen.render.R2;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Перетаскивание элементов HUD с прилипанием к центру. */
public class HudEditor extends Screen {
    private HudModule drag;
    private double ox, oy;
    private boolean snapX, snapY;

    public HudEditor() { super(R2.t("Редактор HUD")); }

    @Override public void render(DrawContext c, int mx, int my, float delta) {
        float dt = Lumen.frameTime();
        R2.rect(c, 0, 0, width, height, 0x70080A10);
        if (drag != null && snapX) R2.rect(c, width / 2f - .5f, 0, 1, height, Theme.at(0));
        if (drag != null && snapY) R2.rect(c, 0, height / 2f - .5f, width, 1, Theme.at(0));
        String s = Modules.MOBILE.touch() ? "Перетаскивай элементы пальцем" : "Перетаскивай элементы мышкой, ПКМ скрывает, Esc возвращает в меню";
        R2.text(c, s, (width - R2.width(s)) / 2, height / 2f - 20, 0xFFDDE1EE);
        R2.round(c, width / 2f - 35, height / 2f - 4, 70, 22, 6, Theme.at(0), Theme.at(.4f));
        R2.text(c, "Готово", (width - R2.width("Готово")) / 2, height / 2f + 3, 0xFFFFFFFF);
        HudModule over = drag != null ? drag : at(mx, my);
        for (Module m : Modules.ALL) if (m.enabled && m instanceof HudModule h) {
            if (h == over) R2.round(c, h.x() - 3, h.y() - 3, h.w + 6, h.h + 6, 6, Col.alpha(Theme.at(0), .35f), Col.alpha(Theme.at(.4f), .35f));
            h.draw(c, h.x(), h.y(), dt, true);
        }
    }

    private HudModule at(double x, double y) {
        HudModule r = null;
        for (Module m : Modules.ALL) if (m.enabled && m instanceof HudModule h && R2.in(x, y, h.x() - 2, h.y() - 2, h.w + 4, h.h + 4)) r = h;
        return r;
    }

    @Override public boolean mouseClicked(double x, double y, int b) {
        HudModule h = at(x, y);
        if (h == null) {
            if (R2.in(x, y, width / 2f - 35, height / 2f - 4, 70, 22)) close();
            return true;
        }
        if (b == 1) h.toggle(); else { drag = h; ox = x - h.x(); oy = y - h.y(); }
        return true;
    }

    @Override public boolean mouseDragged(double x, double y, int b, double dx, double dy) {
        if (drag == null) return false;
        float nx = (float) (x - ox), ny = (float) (y - oy);
        snapX = Math.abs(nx + drag.w / 2 - width / 2f) < 4;
        snapY = Math.abs(ny + drag.h / 2 - height / 2f) < 4;
        drag.moveTo(snapX ? (width - drag.w) / 2 : nx, snapY ? (height - drag.h) / 2 : ny);
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int b) { drag = null; return true; }
    @Override public void close() { Config.save(); client.setScreen(new ClickGui()); }
    @Override public boolean shouldPause() { return false; }
}
