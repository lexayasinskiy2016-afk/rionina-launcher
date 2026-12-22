package dev.lumen.render;

import dev.lumen.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.text.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/** 2D-примитивы: скруглённые панели со сглаживанием, градиенты, текст. */
public final class R2 {
    private R2() {}
    private static final Style FONT = Style.EMPTY.withFont(Identifier.of("lumen", "main"));
    private static int seg() { return dev.lumen.modules.Modules.MOBILE.eco() ? 3 : 6; }

    public static Text t(String s) { return dev.lumen.modules.Modules.THEME != null && dev.lumen.modules.Modules.THEME.font.is(1) ? Text.literal(s) : Text.literal(s).setStyle(FONT); }
    public static float width(String s) { return MinecraftClient.getInstance().textRenderer.getWidth(t(s)); }

    public static void text(DrawContext c, String s, float x, float y, int color) {
        if ((color >>> 24) < 8) return;
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.drawText(MinecraftClient.getInstance().textRenderer, t(s), 0, 0, color, false);
        c.getMatrices().pop();
    }

    public static void small(DrawContext c, String s, float x, float y, int color) { scaled(c, s, x, y, 0.8f, color); }

    public static void scaled(DrawContext c, String s, float x, float y, float k, int color) {
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().scale(k, k, 1);
        text(c, s, 0, 0, color);
        c.getMatrices().pop();
    }

    /** Текст с переливом темы по буквам. */
    public static void gradientText(DrawContext c, String s, float x, float y, float a) {
        for (int i = 0; i < s.length(); i++) {
            String ch = s.substring(i, i + 1);
            text(c, ch, x, y, Col.alpha(Theme.at(i * 0.05f), a));
            x += width(ch);
        }
    }

    public static String trim(String s, float max) {
        if (width(s) <= max) return s;
        while (!s.isEmpty() && width(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    public static void rect(DrawContext c, float x, float y, float w, float h, int col) { quad(c, x, y, w, h, col, col, col, col); }
    public static void horiz(DrawContext c, float x, float y, float w, float h, int l, int r) { quad(c, x, y, w, h, l, l, r, r); }

    public static void quad(DrawContext c, float x, float y, float w, float h, int tl, int bl, int br, int tr) {
        Matrix4f m = c.getMatrices().peek().getPositionMatrix();
        c.draw(p -> {
            VertexConsumer v = p.getBuffer(RenderLayer.getGui());
            v.vertex(m, x, y, 0).color(tl);
            v.vertex(m, x, y + h, 0).color(bl);
            v.vertex(m, x + w, y + h, 0).color(br);
            v.vertex(m, x + w, y, 0).color(tr);
        });
    }

    /** Стрелка-указатель, deg = 0 смотрит вверх, по часовой. */
    public static void arrow(DrawContext c, float x, float y, float s, float deg, int col) {
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(deg));
        Matrix4f m = c.getMatrices().peek().getPositionMatrix();
        int dark = Col.lerp(col, 0xFF000000, .3f);
        c.draw(p -> {
            VertexConsumer v = p.getBuffer(RenderLayer.getGui());
            v.vertex(m, 0, -s, 0).color(col); v.vertex(m, -s * .75f, s * .85f, 0).color(col); v.vertex(m, 0, s * .4f, 0).color(col); v.vertex(m, 0, -s, 0).color(col);
            v.vertex(m, 0, -s, 0).color(dark); v.vertex(m, 0, s * .4f, 0).color(dark); v.vertex(m, s * .75f, s * .85f, 0).color(dark); v.vertex(m, 0, -s, 0).color(dark);
        });
        c.getMatrices().pop();
    }

    public static void round(DrawContext c, float x, float y, float w, float h, float r, int col) { round(c, x, y, w, h, r, col, col); }

    /** Скруглённый прямоугольник с горизонтальным градиентом и сглаженным краем. */
    public static void round(DrawContext c, float x, float y, float w, float h, float rad, int left, int right) {
        if (w <= 0 || h <= 0) return;
        float r = Math.min(rad, Math.min(w, h) / 2);
        feather(c, x, y, w, h, r, 0.5f, left, right, 1f, true);
    }

    /** Мягкое свечение / тень вокруг панели. */
    public static void glow(DrawContext c, float x, float y, float w, float h, float r, float size, int left, int right) {
        if (w <= 0 || h <= 0) return;
        for (int i = 1; i <= 3; i++) feather(c, x, y, w, h, Math.min(r, Math.min(w, h) / 2), size * i / 3f, left, right, 0.33f, false);
    }

    private static void feather(DrawContext c, float x, float y, float w, float h, float r, float f, int left, int right, float a, boolean fill) {
        int SEG = seg(), n = (SEG + 1) * 4;
        float[] ix = new float[n], iy = new float[n], ox = new float[n], oy = new float[n];
        float[] cx = {x + w - r, x + r, x + r, x + w - r}, cy = {y + r, y + r, y + h - r, y + h - r};
        // против часовой стрелки на экране: ПВ, ЛВ, ЛН, ПН
        for (int q = 0, k = 0; q < 4; q++) for (int s = 0; s <= SEG; s++, k++) {
            double an = Math.PI / 2 * (q + s / (double) SEG);
            float dx = (float) Math.cos(an), dy = -(float) Math.sin(an);
            ix[k] = cx[q] + dx * r; iy[k] = cy[q] + dy * r;
            ox[k] = ix[k] + dx * f; oy[k] = iy[k] + dy * f;
        }
        Matrix4f m = c.getMatrices().peek().getPositionMatrix();
        float mx = x + w / 2, my = y + h / 2;
        int mid = Col.alpha(Col.lerp(left, right, 0.5f), a);
        c.draw(p -> {
            VertexConsumer v = p.getBuffer(RenderLayer.getGui());
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                int ci = Col.alpha(Col.lerp(left, right, (ix[i] - x) / w), a), cj = Col.alpha(Col.lerp(left, right, (ix[j] - x) / w), a);
                if (fill) {
                    v.vertex(m, mx, my, 0).color(mid);
                    v.vertex(m, ix[i], iy[i], 0).color(ci);
                    v.vertex(m, ix[j], iy[j], 0).color(cj);
                    v.vertex(m, mx, my, 0).color(mid);
                }
                v.vertex(m, ix[i], iy[i], 0).color(ci);
                v.vertex(m, ox[i], oy[i], 0).color(ci & 0xFFFFFF);
                v.vertex(m, ox[j], oy[j], 0).color(cj & 0xFFFFFF);
                v.vertex(m, ix[j], iy[j], 0).color(cj);
            }
        });
    }

    /** Стандартная подложка элемента HUD. */
    public static void panel(DrawContext c, float x, float y, float w, float h) {
        var t = dev.lumen.modules.Modules.THEME;
        if (t.glow.value && !dev.lumen.modules.Modules.MOBILE.eco()) glow(c, x, y, w, h, t.radius.f(), 5, Col.alpha(Theme.at(0), 0.35f), Col.alpha(Theme.at(0.4f), 0.35f));
        round(c, x, y, w, h, t.radius.f(), Theme.bg());
    }

    public static boolean in(double mx, double my, float x, float y, float w, float h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
}
