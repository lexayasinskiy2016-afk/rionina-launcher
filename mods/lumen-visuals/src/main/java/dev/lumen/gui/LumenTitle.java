package dev.lumen.gui;

import dev.lumen.core.*;
import dev.lumen.modules.Modules;
import dev.lumen.render.R2;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;

/** Главное меню в стиле Lumen. */
public class LumenTitle extends Screen {
    private record Item(String text, Runnable run) {}
    private final List<Item> items = List.of(
        new Item("Одиночная игра", () -> client.setScreen(new SelectWorldScreen(this))),
        new Item("Сетевая игра", () -> client.setScreen(new MultiplayerScreen(this))),
        new Item("Lumen", () -> client.setScreen(new ClickGui(this))),
        new Item("Настройки", () -> client.setScreen(new OptionsScreen(this, client.options))),
        new Item("Выйти из игры", () -> client.scheduleStop()));
    private final float[] hover = new float[8], dots = new float[60 * 4];
    private float in;

    public LumenTitle() {
        super(R2.t("Lumen"));
        Random r = new Random();
        for (int i = 0; i < dots.length; i++) dots[i] = r.nextFloat();
    }
    private float top() { return height * .42f; }
    private float step() { return Math.min(27, (height - top() - 30) / items.size()); }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        float dt = dev.lumen.Lumen.frameTime();
        in = Col.approach(in, 1, 5, dt);
        Modules.MENU_BG.draw(c, width, height);
        double t = System.nanoTime() / 1e9;
        for (int i = 0; i < dots.length; i += 4) {
            float s = 1 + dots[i + 2] * 2, y = height - (float) ((dots[i + 1] + t * (.01 + dots[i + 3] * .02)) % 1) * height, x = dots[i] * width + (float) Math.sin(t * .5 + i) * 8;
            R2.round(c, x, y, s, s, s / 2, Col.alpha(-1, .1f + .3f * dots[i + 3]));
        }
        String n = "MINECRAFT";
        float k = Math.min(5, width / 95f), lx = (width - R2.width(n) * k) / 2, ly = height * .2f - (1 - in) * 20;
        c.getMatrices().push();
        c.getMatrices().translate(lx, ly, 0);
        c.getMatrices().scale(k, k, 1);
        float sx = .4f;
        for (char ch : n.toCharArray()) { R2.text(c, String.valueOf(ch), sx, .4f, Col.alpha(0x70000000, in)); sx += R2.width(String.valueOf(ch)); }
        R2.gradientText(c, n, 0, 0, in);
        c.getMatrices().pop();
        String sub = net.minecraft.SharedConstants.getGameVersion().getName() + "  •  Lumen Visuals";
        R2.text(c, sub, (width - R2.width(sub)) / 2, ly + k * 11, Col.alpha(0xC0FFFFFF, in));
        float st = step();
        for (int i = 0; i < items.size(); i++) {
            float y = top() + i * st + (1 - in) * (20 + i * 8);
            boolean h = R2.in(mx, my, width / 2f - 80, y, 160, st - 4);
            hover[i] = Col.approach(hover[i], h ? 1 : 0, 14, dt);
            float w = 160 + hover[i] * 10, x = (width - w) / 2;
            R2.round(c, x, y, w, st - 4, 7, Col.alpha(0xB0121520, in));
            R2.round(c, x, y, w, st - 4, 7, Col.alpha(Theme.at(0), hover[i] * .6f * in), Col.alpha(Theme.at(.4f), hover[i] * .6f * in));
            String s = items.get(i).text;
            R2.text(c, s, (width - R2.width(s)) / 2, y + st / 2 - 6, Col.alpha(-1, in));
        }
        R2.small(c, "Обычное меню", 8, height - 14, R2.in(mx, my, 4, height - 18, 70, 16) ? -1 : 0xA0FFFFFF);
        String cr = "Copyright Mojang AB";
        R2.small(c, cr, width - 8 - R2.width(cr) * .8f, height - 14, 0xA0FFFFFF);
        Modules.FESTIVE.garland(c, 0, 0, width);
    }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (R2.in(mx, my, 4, height - 18, 70, 16)) { Modules.MAIN_MENU.enabled = false; Config.save(); client.setScreen(new TitleScreen()); return true; }
        for (int i = 0; i < items.size(); i++) if (R2.in(mx, my, width / 2f - 80, top() + i * step(), 160, step() - 4)) {
            dev.lumen.modules.Client.play(net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK.value(), 1, .4f);
            items.get(i).run.run();
            return true;
        }
        return false;
    }
    @Override public boolean shouldCloseOnEsc() { return false; }
}
