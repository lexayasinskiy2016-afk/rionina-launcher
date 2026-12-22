package dev.lumen.core;

import net.minecraft.client.gui.DrawContext;

/** Перетаскиваемый элемент HUD. Позиция хранится долей свободного места экрана. */
public abstract class HudModule extends Module {
    public float fx, fy, w = 60, h = 18;

    protected HudModule(String name, String desc, float fx, float fy) {
        this(name, desc, fx, fy, Category.HUD);
    }

    protected HudModule(String name, String desc, float fx, float fy, Category category) {
        super(name, category, desc);
        this.fx = fx; this.fy = fy;
    }

    public float x() { return fx * (mc.getWindow().getScaledWidth() - w); }
    public float y() { return fy * (mc.getWindow().getScaledHeight() - h); }

    public void moveTo(float x, float y) {
        float fw = mc.getWindow().getScaledWidth() - w, fh = mc.getWindow().getScaledHeight() - h;
        fx = fw <= 0 ? 0 : Math.max(0, Math.min(1, x / fw));
        fy = fh <= 0 ? 0 : Math.max(0, Math.min(1, y / fh));
    }

    /** Рисует элемент и обновляет w/h. edit = открыт редактор, нужно показать пример. */
    public abstract void draw(DrawContext c, float x, float y, float dt, boolean edit);
}
