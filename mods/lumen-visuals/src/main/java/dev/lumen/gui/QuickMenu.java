package dev.lumen.gui;

import dev.lumen.core.*;
import dev.lumen.modules.*;
import dev.lumen.render.R2;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Быстрые фразы и эмоции: клик или цифра. */
public class QuickMenu extends Screen {
    private record Item(float x, float y, float w, float h, Runnable run) {}
    private final List<Item> items = new ArrayList<>();
    private float in;
    public QuickMenu() { super(R2.t("Lumen")); }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        in = Col.approach(in, 1, 16, dev.lumen.Lumen.frameTime());
        R2.rect(c, 0, 0, width, height, Col.alpha(0x70060810, in));
        items.clear();
        var ph = Notes.phrases();
        column(c, "Фразы в чат", width / 2f - 146, mx, my, ph.stream().limit(9).toList(), i -> Notes.say(ph.get(i)), true);
        column(c, "Эмоции", width / 2f + 6, mx, my, List.of(Scene.Emotes.NAMES), i -> Modules.EMOTES.play(i), false);
    }
    private void column(DrawContext c, String title, float x, int mx, int my, List<String> l, java.util.function.IntConsumer run, boolean digits) {
        float h = 24 + Math.max(1, l.size()) * 20 + 4, y = height / 2f - h / 2 + (1 - in) * 12;
        R2.panel(c, x, y, 140, h);
        R2.gradientText(c, title, x + 9, y + 8, 1);
        if (l.isEmpty()) R2.small(c, "Добавь во вкладке «Заметки»", x + 9, y + 28, Hud.G);
        for (int i = 0; i < l.size(); i++) {
            float iy = y + 24 + i * 20;
            int n = i;
            if (R2.in(mx, my, x + 4, iy, 132, 18)) R2.round(c, x + 4, iy, 132, 18, 5, Col.alpha(Theme.at(0), .35f), Col.alpha(Theme.at(.4f), .2f));
            if (digits) R2.text(c, String.valueOf(i + 1), x + 10, iy + 5, Theme.at(0));
            R2.text(c, R2.trim(l.get(i), 108), x + (digits ? 22 : 10), iy + 5, Hud.W);
            items.add(new Item(x + 4, iy, 132, 18, () -> { close(); run.accept(n); }));
        }
    }
    @Override public boolean mouseClicked(double mx, double my, int b) {
        for (Item i : List.copyOf(items)) if (R2.in(mx, my, i.x, i.y, i.w, i.h)) { i.run.run(); return true; }
        close();
        return true;
    }
    @Override public boolean keyPressed(int k, int s, int m) {
        int n = k - org.lwjgl.glfw.GLFW.GLFW_KEY_1;
        if (n >= 0 && n < Math.min(9, Notes.phrases().size())) { close(); Notes.say(Notes.phrases().get(n)); return true; }
        if (k == Modules.QUICK.key) { close(); return true; }
        return super.keyPressed(k, s, m);
    }
    @Override public boolean shouldPause() { return false; }
}
