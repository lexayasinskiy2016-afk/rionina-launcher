package dev.lumen.gui;

import dev.lumen.Lumen;
import dev.lumen.core.*;
import dev.lumen.core.Module;
import dev.lumen.modules.Modules;
import dev.lumen.render.R2;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

/** Главное меню: слева разделы, справа карточки функций или настройки выбранной. */
public class ClickGui extends Screen {
    private static final int W = 0xFFF1F3FA, G = 0xFF8D94A9, SIDE = 98;
    private static int BG = 0xFF10121B, CARD = 0xFF181B26, CARD_H = 0xFF20243A;
    private static Module.Category category = Module.Category.HUD;
    private static final Map<Module.Category, Float> tabAnim = new EnumMap<>(Module.Category.class);

    private Module open;
    private boolean binding, searching;
    private String query = "";
    private float scroll, target, content, appear, swap = 1;
    private float x, y, w, h;
    /** Ползунок, который сейчас тянут: строка setting + канал цвета. */
    private Setting drag;
    private int channel;
    private boolean touch;
    private float panelH;
    private float step = 23, tabH = 20, cardH = 40;
    /** Жест пальцем: что начато касанием и чем оно стало. */
    private enum Gesture { NONE, WAIT, SCROLL, SLIDE, DONE }
    private Gesture gesture = Gesture.NONE;
    private double px, py;
    private long pressed;

    private final Screen parent;

    public ClickGui() { this(null); }
    public ClickGui(Screen parent) { super(R2.t("Lumen")); this.parent = parent; Packs.rescan(); }

    private void layout() {
        touch = Modules.MOBILE.touch();
        w = Math.min(touch ? 560 : 430, width - 16); h = Math.min(touch ? 344 : 320, height - (touch ? 6 : 16));
        step = Math.min(touch ? 32 : 23, (h - 70) / Module.Category.values().length);
        tabH = step - 3;
        cardH = touch ? 48 : 40;
        x = (width - w) / 2; y = (height - h) / 2;
        BG = Theme.base(); CARD = Col.lerp(BG, 0xFF9AA8E8, .055f); CARD_H = Col.lerp(BG, 0xFF9AA8FF, .13f);
    }

    private float cx() { return x + SIDE + 8; }
    private float cw() { return w - SIDE - 16; }
    private float top() { return y + 34; }
    private float view() { return h - 42; }

    private List<Module> list() {
        List<Module> l = new ArrayList<>();
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (Module m : Modules.ALL)
            if (q.isEmpty() ? m.category == category : (m.name + " " + m.desc).toLowerCase(Locale.ROOT).contains(q)) l.add(m);
        return l;
    }

    // ---------- отрисовка ----------

    @Override public void render(DrawContext c, int mx, int my, float delta) {
        float dt = Lumen.frameTime();
        layout();
        longPress();
        appear = Col.approach(appear, 1, 14, dt);
        swap = Col.approach(swap, 1, 14, dt);
        target = Math.max(0, Math.min(target, Math.max(0, content - view())));
        scroll = Col.approach(scroll, target, 18, dt);

        if (client.world == null) Modules.MENU_BG.draw(c, width, height);
        R2.rect(c, 0, 0, width, height, Col.alpha(0x90060810, appear));
        float rise = (1 - appear) * 14;
        y += rise;
        R2.glow(c, x, y, w, h, 10, 12, Col.alpha(Theme.at(0), .3f * appear), Col.alpha(Theme.at(.4f), .3f * appear));
        R2.round(c, x, y, w, h, 10, BG);
        Modules.FESTIVE.garland(c, x + 8, y + 1, w - 16);
        sidebar(c, mx, my, dt);
        header(c, mx, my);

        c.enableScissor((int) cx() - 2, (int) top(), (int) (cx() + cw()) + 2, (int) (top() + view()));
        boolean inside = R2.in(mx, my, cx(), top(), cw(), view());
        float oy = top() + 2 - scroll + (1 - swap) * 10;
        if (open == null) {
            Panels p = panel();
            float up = p == null ? 0 : drawPanel(c, p, oy, inside ? mx : -1, my);
            panelH = up;
            cards(c, oy + up, inside ? mx : -1, my, dt);
            content += up;
        } else settings(c, oy, inside ? mx : -1, my, dt);
        c.disableScissor();
        if (content > view()) {
            float bh = Math.max(14, view() * view() / content);
            R2.round(c, x + w - 5, top() + (view() - bh) * scroll / (content - view()), 2, bh, 1, Theme.at(0));
        }
        y -= rise;
    }

    private void sidebar(DrawContext c, int mx, int my, float dt) {
        R2.round(c, x + 5, y + 5, SIDE - 5, h - 10, 7, Col.lerp(BG, CARD, .7f));
        c.getMatrices().push();
        c.getMatrices().translate(x + 18, y + 18, 0);
        c.getMatrices().multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(45));
        R2.round(c, -4, -4, 8, 8, 2, Theme.at(0), Theme.at(.4f));
        R2.round(c, -1.5f, -1.5f, 3, 3, 1, 0xFFFFFFFF);
        c.getMatrices().pop();
        R2.gradientText(c, "Lumen", x + 27, y + 14, 1);
        float ty = y + 36;
        for (Module.Category k : Module.Category.values()) {
            boolean sel = k == category && query.isEmpty();
            float a = Col.approach(tabAnim.getOrDefault(k, 0f), sel ? 1 : 0, 14, dt);
            tabAnim.put(k, a);
            if (a > .02f) {
                R2.round(c, x + 10, ty, SIDE - 15, tabH, 5, Col.alpha(Theme.at(0), a * .28f), Col.alpha(Theme.at(.4f), a * .1f));
                R2.round(c, x + 10, ty + tabH / 2 - 5, 2, 10, 1, Col.alpha(Theme.at(0), a));
            }
            boolean hov = R2.in(mx, my, x + 10, ty, SIDE - 15, tabH);
            R2.text(c, k.title, x + 18 + a * 3, ty + tabH / 2 - 4, sel || hov ? W : G);
            ty += step;
        }
        boolean hov = R2.in(mx, my, x + 10, y + h - 31, SIDE - 15, 20);
        R2.round(c, x + 10, y + h - 31, SIDE - 15, 20, 5, hov ? CARD_H : CARD);
        String s = "Двигать HUD";
        R2.scaled(c, s, x + 10 + (SIDE - 15 - R2.width(s) * .9f) / 2, y + h - 25, .9f, hov ? W : G);
    }

    private void header(DrawContext c, int mx, int my) {
        if (open != null) {
            boolean hov = R2.in(mx, my, cx(), y + 9, 20, 18);
            R2.round(c, cx(), y + 9, 20, 18, 5, hov ? CARD_H : CARD);
            R2.text(c, "<", cx() + 7, y + 14, W);
            R2.text(c, open.name, cx() + 27, y + 14, W);
            if (open.canToggle() && !(open instanceof dev.lumen.core.Action)) toggle(c, cx() + cw() - 22, y + 13, open.enabled, open.enabled ? 1 : 0);
            return;
        }
        float sw = 128, sx = cx() + cw() - sw;
        R2.text(c, query.isEmpty() ? category.title : "Поиск", cx() + 2, y + 14, W);
        R2.round(c, sx, y + 9, sw, 18, 5, searching ? CARD_H : CARD);
        boolean caret = searching && System.currentTimeMillis() / 500 % 2 == 0;
        if (query.isEmpty() && !searching) R2.text(c, "Найти функцию", sx + 7, y + 14, 0xFF666D82);
        else R2.text(c, query + (caret ? "|" : ""), sx + 7, y + 14, W);
    }

    private void cards(DrawContext c, float oy, int mx, int my, float dt) {
        List<Module> l = list();
        float bw = (cw() - 6) / 2, bh = cardH;
        for (int i = 0; i < l.size(); i++) {
            Module m = l.get(i);
            float bx = cx() + i % 2 * (bw + 6), by = oy + i / 2 * (bh + 6);
            if (by > top() + view() || by + bh < top()) continue;
            boolean hov = R2.in(mx, my, bx, by, bw, bh);
            m.hover = Col.approach(m.hover, hov ? 1 : 0, 14, dt);
            if (!isListOn()) m.anim = Col.approach(m.anim, m.enabled ? 1 : 0, 14, dt);
            if (m.anim > .02f) R2.round(c, bx - .7f, by - .7f, bw + 1.4f, bh + 1.4f, 6.7f, Col.alpha(Theme.at(i * .08f), m.anim * .8f), Col.alpha(Theme.at(i * .08f + .3f), m.anim * .25f));
            R2.round(c, bx, by, bw, bh, 6, Col.lerp(CARD, CARD_H, m.hover));
            R2.text(c, R2.trim(m.name, bw - 42), bx + 8, by + 7, Col.lerp(0xFFC3C8D8, W, m.anim));
            if (m instanceof dev.lumen.core.Action) R2.arrow(c, bx + bw - 14, by + 12, 4, 90, hov ? Theme.at(0) : G);
            else if (m.canToggle()) toggle(c, bx + bw - 28, by + 7, m.enabled, m.anim);
            for (int k = 0; k < 3; k++) R2.round(c, bx + bw - 23 + k * 5, by + bh - 11, 2.5f, 2.5f, 1.2f, hov ? W : G);
            String[] d = wrap(m.desc, (bw - 40) / .75f);
            R2.scaled(c, d[0], bx + 8, by + 20, .75f, G);
            R2.scaled(c, d[1], bx + 8, by + 28.5f, .75f, G);
        }
        if (l.isEmpty() && panel() == null) R2.text(c, "Ничего не найдено", cx() + 4, oy + 6, G);
        content = (l.size() + 1) / 2 * (bh + 6) + 2;
    }

    /** Список функций сам анимирует anim в HUD, не ускоряем его дважды. */
    private static boolean isListOn() { return Modules.ALL.stream().anyMatch(m -> m.enabled && m instanceof dev.lumen.modules.Hud.ModuleList); }

    private static String[] wrap(String s, float max) {
        if (R2.width(s) <= max) return new String[]{s, ""};
        StringBuilder a = new StringBuilder();
        String[] ws = s.split(" ");
        int i = 0;
        while (i < ws.length && R2.width(a + ws[i]) <= max) a.append(ws[i++]).append(' ');
        return new String[]{a.toString(), R2.trim(String.join(" ", Arrays.copyOfRange(ws, i, ws.length)), max)};
    }

    private static void toggle(DrawContext c, float x, float y, boolean on, float a) {
        R2.round(c, x, y, 20, 10, 5, Col.lerp(0xFF2C3145, Theme.at(0), a), Col.lerp(0xFF2C3145, Theme.at(.3f), a));
        R2.round(c, x + 1.5f + 10 * a, y + 1.5f, 7, 7, 3.5f, Col.lerp(0xFF8D94A9, 0xFFFFFFFF, a));
    }

    private float gap() { return touch ? 16 : 10; }
    private float rowHeight(Setting s) { return s instanceof Setting.Grid ? 24 + Setting.Grid.N * 9 : s instanceof Setting.Color k ? 26 + gap() * (k.theme ? 1 : 4) : s instanceof Setting.Num ? (touch ? 34 : 27) : touch ? 26 : 21; }

    private void settings(DrawContext c, float oy, int mx, int my, float dt) {
        float cy = oy, l = cx(), ww = cw();
        R2.scaled(c, open.desc, l + 2, cy + 1, .85f, G);
        cy += 14;
        R2.round(c, l, cy, ww, 18, 5, CARD);
        R2.text(c, open == Modules.ZOOM ? "Клавиша (удерживать)" : "Клавиша", l + 8, cy + 5, W);
        String b = binding ? "Нажми клавишу…" : Binds.name(open == Modules.ZOOM ? Modules.ZOOM.zoomKey() : open.key);
        if (!open.canToggle()) b = "—";
        R2.text(c, b, l + ww - 8 - R2.width(b), cy + 5, binding ? Theme.at(0) : G);
        cy += 21;
        for (Setting s : open.settings) {
            if (!s.visible()) continue;
            float rh = rowHeight(s);
            R2.round(c, l, cy, ww, rh - 3, 5, R2.in(mx, my, l, cy, ww, rh - 3) || drag == s ? CARD_H : CARD);
            R2.text(c, s.name, l + 8, cy + 5, W);
            if (s instanceof Setting.Bool v) {
                v.anim = Col.approach(v.anim, v.value ? 1 : 0, 16, dt);
                toggle(c, l + ww - 28, cy + 4, v.value, v.anim);
            } else if (s instanceof Setting.Mode v) {
                String t = "<  " + v.get() + "  >";
                R2.text(c, t, l + ww - 8 - R2.width(t), cy + 5, Theme.at(0));
            } else if (s instanceof Setting.Num v) {
                R2.text(c, v.text(), l + ww - 8 - R2.width(v.text()), cy + 5, Theme.at(0));
                float k = (float) ((v.value - v.min) / (v.max - v.min)), bw = ww - 16;
                R2.round(c, l + 8, cy + 17, bw, 3, 1.5f, 0xFF2C3145);
                R2.round(c, l + 8, cy + 17, Math.max(3, bw * k), 3, 1.5f, Theme.at(0), Theme.at(.3f));
                R2.round(c, l + 8 + bw * k - 3, cy + 15.5f, 6, 6, 3, 0xFFFFFFFF);
            } else if (s instanceof Setting.Sound v) {
                String st = v.status();
                String t = v.files().isEmpty() ? v.hint() : "<  " + R2.trim(v.value.isEmpty() ? "выбери файл" : v.value, ww - 130) + (st.isEmpty() ? "" : " (" + st + ")") + "  >";
                R2.text(c, t, l + ww - 8 - R2.width(t), cy + 5, st.startsWith("не") ? 0xFFFF6B7D : Theme.at(0));
            } else if (s instanceof Setting.Grid v) {
                for (int i = 0; i < v.cells.length; i++) {
                    int gx = i % Setting.Grid.N, gy = i / Setting.Grid.N;
                    boolean mid = gx == Setting.Grid.N / 2 || gy == Setting.Grid.N / 2;
                    R2.rect(c, gridX() + gx * 9, cy + 16 + gy * 9, 8, 8, v.cells[i] ? Theme.at((gx + gy) * .02f) : mid ? 0xFF343A52 : 0xFF262B3E);
                }
                String t = "очистить";
                R2.text(c, t, l + ww - 8 - R2.width(t), cy + 5, Theme.at(0));
            } else if (s instanceof Setting.Button v) {
                float bw = R2.width(v.label) + 14;
                R2.round(c, l + ww - 4 - bw, cy + 2, bw, rh - 7, 4, Col.alpha(Theme.at(0), .35f), Col.alpha(Theme.at(.3f), .35f));
                R2.text(c, v.label, l + ww + 3 - bw, cy + 5, W);
            } else if (s instanceof Setting.Color v) colorRow(c, v, l, cy, ww);
            cy += rh;
        }
        content = cy - oy + 2;
    }

    private float gridX() { return cx() + (cw() - Setting.Grid.N * 9) / 2; }
    private boolean paint;
    private float gridY;
    private int gridCell(double mx, double my) {
        int gx = (int) Math.floor((mx - gridX()) / 9), gy = (int) Math.floor((my - gridY) / 9);
        return gx < 0 || gy < 0 || gx >= Setting.Grid.N || gy >= Setting.Grid.N ? -1 : gy * Setting.Grid.N + gx;
    }

    private void colorRow(DrawContext c, Setting.Color v, float l, float cy, float ww) {
        R2.round(c, l + ww - 28, cy + 4, 20, 10, 3, v.get(0) | 0xFF000000, v.get(.3f) | 0xFF000000);
        String t = v.theme ? "цвет темы" : "свой цвет";
        R2.text(c, t, l + ww - 34 - R2.width(t), cy + 5, G);
        float bw = ww - 16;
        int row = 0;
        for (int ch = v.theme ? 3 : 0; ch < 4; ch++, row++) {
            float by = cy + 20 + row * gap(), bx = l + 8;
            if (ch == 0) for (int i = 0; i < 12; i++) R2.horiz(c, bx + bw * i / 12, by, bw / 12, 4, hsb(i / 12f, 1, 1), hsb((i + 1) / 12f, 1, 1));
            else {
                int base = v.get(0) | 0xFF000000;
                int a = ch == 1 ? hsb(v.hsba[0], 0, v.hsba[2]) : ch == 2 ? 0xFF000000 : 0xFF2C3145;
                int z = ch == 1 ? hsb(v.hsba[0], 1, v.hsba[2]) : ch == 2 ? hsb(v.hsba[0], v.hsba[1], 1) : base;
                R2.round(c, bx, by, bw, 4, 2, a, z);
            }
            R2.round(c, bx + bw * v.hsba[ch] - 3, by - 1, 6, 6, 3, 0xFFFFFFFF);
        }
    }

    private static int hsb(float h, float s, float b) { return Col.hsb(h, s, b) | 0xFF000000; }

    // ---------- списки с полями ввода ----------

    /** Номер активного поля, 0 = нет. */
    private int field;
    private static final float ROW = 24;
    /** Нажимаемые места последнего кадра: рисование и клики не расходятся. */
    public record Spot(String label, float x, float y, float w, float h, Runnable run) {}
    private final List<Spot> spots = new ArrayList<>();

    public Spot spot(String label, int n) { return spots.stream().filter(q -> q.label.equals(label)).skip(n).findFirst().orElseThrow(); }
    public double tabY(Module.Category k) { layout(); return y + 36 + k.ordinal() * step + 5; }
    public double tabX() { layout(); return x + 30; }

    private Panels panel() { return query.isEmpty() && open == null ? Panels.of(category) : null; }
    private String clean(String s) { int max = panel() == null ? 32 : panel().max; s = s.replaceAll("[\\p{Cntrl}§]", " "); return s.length() > max ? s.substring(0, max) : s; }

    private float button(DrawContext c, Panels.Btn b, float right, float by, float bh, int mx, int my) {
        float bw = R2.width(b.label()) + 12, bx = right - bw;
        boolean hov = R2.in(mx, my, bx, by, bw, bh);
        if (b.accent()) R2.round(c, bx, by, bw, bh, 5, Col.alpha(Theme.at(0), hov ? .8f : .5f), Col.alpha(Theme.at(.3f), hov ? .8f : .5f));
        else R2.round(c, bx, by, bw, bh, 5, hov ? 0xFF343A52 : 0xFF262B3E);
        R2.text(c, b.label(), bx + 6, by + bh / 2 - 4, W);
        spots.add(new Spot(b.label(), bx, by, bw, bh, b.run()));
        return bx - 5;
    }

    /** Рисует панель и возвращает её высоту. */
    private float drawPanel(DrawContext c, Panels p, float oy, int mx, int my) {
        spots.clear();
        float l = cx(), ww = cw(), top = oy;
        int n = p.hints.length;
        float iw = (ww - 6 * (n + 1)) / n, fh = 56 + (p.error.isEmpty() ? 0 : 12);
        R2.round(c, l, oy, ww, fh, 6, CARD);
        for (int i = 0; i < n; i++) {
            float bx = l + 6 + i * (iw + 6);
            int id = i + 1;
            boolean act = field == id;
            R2.round(c, bx, oy + 6, iw, 20, 5, act ? 0xFF2C3145 : CARD_H);
            String t = p.values[i];
            while (R2.width(t) > iw - 14) t = t.substring(1);
            boolean hint = p.values[i].isEmpty() && !act;
            R2.text(c, hint ? R2.trim(p.hints[i], iw - 10) : t + (act && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), bx + 6, oy + 12, hint ? 0xFF666D82 : W);
            spots.add(new Spot("поле " + id, bx, oy + 6, iw, 20, () -> field = id));
        }
        float right = l + ww - 6;
        List<Panels.Btn> bs = p.buttons();
        for (int i = bs.size() - 1; i >= 0; i--) right = button(c, bs.get(i), right, oy + 31, 19, mx, my);
        if (!p.error.isEmpty()) R2.small(c, R2.trim(p.error, (ww - 16) / .8f), l + 8, oy + 55, 0xFFFFC14D);
        oy += fh + 6;
        List<Panels.Row> rows = p.rows();
        if (rows.isEmpty()) { R2.small(c, R2.trim(p.empty, ww / .8f), l + 4, oy + 6, G); oy += ROW; }
        for (Panels.Row r : rows) {
            if (oy > top() + view() || oy + ROW < top()) { oy += ROW; continue; }
            R2.round(c, l, oy, ww, ROW - 4, 5, R2.in(mx, my, l, oy, ww, ROW - 4) ? CARD_H : CARD);
            R2.round(c, l + 7, oy + 7, 6, 6, 3, r.color());
            float rx = l + ww - 3;
            for (int i = r.buttons().size() - 1; i >= 0; i--) rx = button(c, r.buttons().get(i), rx, oy + 2, ROW - 8, mx, my) + 2;
            float room = rx - l - 24, sw = R2.width(r.sub()) * .8f;
            if (sw > room * .65f) sw = room * .65f;
            String t = R2.trim(r.title(), room - sw);
            R2.text(c, t, l + 18, oy + 6, W);
            R2.small(c, R2.trim(r.sub(), sw / .8f + 1), l + 24 + R2.width(t), oy + 7, G);
            if (r.click() != null) spots.add(new Spot("строка", l, oy, ww, ROW - 4, r.click()));
            oy += ROW;
        }
        return oy + 6 - top;
    }

    private boolean clickPanel(double mx, double my) {
        for (Spot s : List.copyOf(spots)) if (R2.in(mx, my, s.x, s.y, s.w, s.h)) { s.run.run(); return true; }
        return false;
    }

    private Setting.Sound soundOf(Module m) {
        Setting.Sound r = null;
        if (m != null) for (Setting s : m.settings) if (s instanceof Setting.Sound v && !(s instanceof Setting.Image) && (r == null || !r.value.isEmpty() && v.value.isEmpty())) r = v;
        return r;
    }

    private Setting.Image imageOf(Module m) {
        if (m != null) for (Setting s : m.settings) if (s instanceof Setting.Image i) return i;
        return null;
    }

    /** Перетащенный файл: звук и картинка идут в открытую функцию, профиль добавляется в список. */
    /** Старое имя того же метода (Minecraft 1.21.3 и раньше). */
    public void filesDragged(List<java.nio.file.Path> paths) { onFilesDropped(paths); }

    public void onFilesDropped(List<java.nio.file.Path> paths) {
        String msg = "Сначала открой настройки функции со звуком или картинкой, потом перетащи файл";
        try {
            for (var p : paths) {
                String n = p.getFileName().toString();
                if (Files2.has(n, ".json")) { String name = Profiles.add(p); category = Module.Category.CLIENT; query = ""; show(null); Panels.PROFILES.error = "Добавлен профиль «" + name + "»"; return; }
                if (Files2.has(n, ".zip")) {
                    var k = Packs.install(p);
                    category = Module.Category.PACKS; query = ""; show(null); Packs.found = List.of(); Packs.rescan();
                    Packs.status = Packs.set(k, true);
                    msg = "";
                    continue;
                }
                Setting.Image img = imageOf(open);
                if (img != null && Files2.has(n, CustomImages.EXT)) { img.value = CustomImages.add(p); open.onFile(); msg = ""; }
                else if (open instanceof dev.lumen.modules.Pvp.SoundModule m && CustomSounds.supported(n)) { m.use(CustomSounds.add(p)); m.enabled = true; msg = ""; }
                else if (soundOf(open) != null && CustomSounds.supported(n)) { soundOf(open).value = CustomSounds.add(p); open.onFile(); msg = ""; }
                else if (img != null) msg = "Нужна картинка png, jpg или bmp";
                else if (open instanceof dev.lumen.modules.Pvp.SoundModule) msg = "Нужен звук mp3, ogg или wav";
            }
        } catch (Exception e) { msg = e.getMessage(); }
        if (!msg.isEmpty()) net.minecraft.client.toast.SystemToast.show(client.getToastManager(), net.minecraft.client.toast.SystemToast.Type.PERIODIC_NOTIFICATION, R2.t("Lumen"), R2.t(msg));
    }

    // ---------- ввод ----------

    /** Открывает настройки функции. */
    public void open(Module m) { show(m); }
    private void show(Module m) { if (soundOf(m) != null) CustomSounds.rescan(); if (imageOf(m) != null) CustomImages.rescan(); open = m; field = 0; binding = false; searching = false; drag = null; scroll = target = 0; swap = 0; }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        layout();
        if (!touch || b != 0) return click(mx, my, b);
        gesture = Gesture.WAIT;
        px = mx; py = my;
        pressed = System.currentTimeMillis();
        return true;
    }

    /** Долгое нажатие на карточку открывает настройки. */
    private void longPress() {
        if (gesture != Gesture.WAIT || open != null || binding || System.currentTimeMillis() - pressed < 400) return;
        gesture = Gesture.DONE;
        if (R2.in(px, py, cx(), top(), cw(), view())) click(px, py, 1);
    }

    private boolean onSlider() {
        if (open == null || !R2.in(px, py, cx(), top(), cw(), view())) return false;
        float cy = top() + 2 - scroll + 35;
        for (Setting s : open.settings) {
            if (!s.visible()) continue;
            if (R2.in(px, py, cx(), cy, cw(), rowHeight(s) - 3)) return s instanceof Setting.Num || s instanceof Setting.Grid && py >= cy + 16 || s instanceof Setting.Color && py >= cy + 17;
            cy += rowHeight(s);
        }
        return false;
    }

    private boolean click(double mx, double my, int b) {
        if (binding) { binding = false; return true; }
        searching = false;
        field = 0;
        float ty = y + 36;
        for (Module.Category k : Module.Category.values()) {
            if (R2.in(mx, my, x + 10, ty, SIDE - 15, tabH)) { category = k; query = ""; show(null); if (panel() != null) panel().opened(); return true; }
            ty += step;
        }
        if (R2.in(mx, my, x + 10, y + h - 31, SIDE - 15, 20)) { if (client.player != null) { Config.save(); client.setScreen(new HudEditor()); } return true; }
        if (open != null) {
            if (b == 3 || R2.in(mx, my, cx(), y + 9, 20, 18)) { show(null); return true; }
            if (R2.in(mx, my, cx() + cw() - 26, y + 9, 26, 18)) { flip(open); return true; }
        } else if (R2.in(mx, my, cx() + cw() - 128, y + 9, 128, 18)) { searching = true; if (b == 1) query = ""; return true; }
        if (!R2.in(mx, my, cx(), top(), cw(), view())) return false;
        float oy = top() + 2 - scroll;
        if (open == null) {
            if (panel() != null) {
                if (clickPanel(mx, my)) return true;
                oy += panelH;
            }
            List<Module> l = list();
            float bw = (cw() - 6) / 2;
            for (int i = 0; i < l.size(); i++)
                if (R2.in(mx, my, cx() + i % 2 * (bw + 6), oy + i / 2 * (cardH + 6), bw, cardH)) {
                    boolean dots = mx > cx() + i % 2 * (bw + 6) + bw - 32 && my > oy + i / 2 * (cardH + 6) + cardH / 2;
                    if (b == 0 && !dots && l.get(i).canToggle()) flip(l.get(i)); else show(l.get(i));
                    return true;
                }
            return false;
        }
        float cy = oy + 14;
        if (R2.in(mx, my, cx(), cy, cw(), 18) && open.canToggle()) { if (b == 1) open.key = -1; else binding = true; return true; }
        cy += 21;
        for (Setting s : open.settings) {
            if (!s.visible()) continue;
            float rh = rowHeight(s);
            if (R2.in(mx, my, cx(), cy, cw(), rh - 3)) {
                if (s instanceof Setting.Bool v) v.value = !v.value;
                else if (s instanceof Setting.Mode v) v.cycle(b == 1 || mx < cx() + cw() - 8 - R2.width("<  " + v.get() + "  >") / 2 && mx > cx() + cw() - 12 - R2.width("<  " + v.get() + "  >") ? -1 : 1);
                else if (s instanceof Setting.Sound v) v.cycle(b == 1 ? -1 : 1);
                else if (s instanceof Setting.Button v) v.action.run();
                else if (s instanceof Setting.Grid v) {
                    gridY = cy + 16;
                    int i = gridCell(mx, my);
                    if (i >= 0) { paint = b != 1 && !v.cells[i]; v.cells[i] = paint; drag = s; }
                    else if (my < gridY && mx > cx() + cw() - 60) Arrays.fill(v.cells, false);
                }
                else if (s instanceof Setting.Num) { drag = s; slide(mx); }
                else if (s instanceof Setting.Color v) {
                    if (my < cy + 17) v.theme = !v.theme;
                    else { drag = s; channel = v.theme ? 3 : Math.max(0, Math.min(3, (int) ((my - cy - 17) / gap()))); slide(mx); }
                }
                return true;
            }
            cy += rh;
        }
        return false;
    }

    private void flip(Module m) { if (m.canToggle()) { m.toggle(); Modules.SOUNDS.toggle(m.enabled); } }

    private void slide(double mx) {
        double k = Math.max(0, Math.min(1, (mx - cx() - 8) / (cw() - 16)));
        if (drag instanceof Setting.Num n) n.set(n.min + (n.max - n.min) * k);
        else if (drag instanceof Setting.Color v) v.hsba[channel] = (float) k;
    }

    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (gesture == Gesture.WAIT && Math.hypot(mx - px, my - py) > 5) {
            if (Math.abs(mx - px) > Math.abs(my - py) && onSlider()) { gesture = Gesture.SLIDE; click(px, py, 0); }
            else { gesture = Gesture.SCROLL; target += (float) (py - my); return true; }
        }
        if (gesture == Gesture.SCROLL) { target -= (float) dy; return true; }
        if (drag == null) return false;
        if (drag instanceof Setting.Grid v) { int i = gridCell(mx, my); if (i >= 0) v.cells[i] = paint; return true; }
        slide(mx);
        return true;
    }
    @Override public boolean mouseReleased(double mx, double my, int b) {
        boolean tap = gesture == Gesture.WAIT;
        gesture = Gesture.NONE;
        if (tap) click(px, py, 0);
        drag = null;
        return true;
    }
    @Override public boolean mouseScrolled(double mx, double my, double hx, double vy) { target -= (float) vy * 32; return true; }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (binding) {
            open.key = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_UNKNOWN ? -1 : key;
            binding = false;
            return true;
        }
        if (field != 0) {
            Panels p = panel();
            if (p == null) { field = 0; return true; }
            String v = p.values[field - 1];
            if (key == GLFW.GLFW_KEY_BACKSPACE) v = hasControlDown() || v.isEmpty() ? "" : v.substring(0, v.length() - 1);
            else if (isPaste(key)) v = clean(v + client.keyboard.getClipboard());
            else if (key == GLFW.GLFW_KEY_TAB) { field = field % p.values.length + 1; return true; }
            else if (key == GLFW.GLFW_KEY_ENTER) { if (field < p.values.length) field++; else { p.submit(); if (p.error.isEmpty()) field = 0; } return true; }
            else if (key == GLFW.GLFW_KEY_ESCAPE) { field = 0; return true; }
            p.values[field - 1] = v;
            return true;
        }
        if (searching) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) query = query.substring(0, query.length() - 1);
            else if (key == GLFW.GLFW_KEY_ESCAPE) { searching = false; query = ""; }
            else if (key == GLFW.GLFW_KEY_ENTER) searching = false;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && open != null) { show(null); return true; }
        if (key == GLFW.GLFW_KEY_F && hasControlDown() && open == null) { searching = true; return true; }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean charTyped(char ch, int mods) {
        Panels p = panel();
        if (field != 0 && p != null) { p.values[field - 1] = clean(p.values[field - 1] + ch); return true; }
        if (searching && query.length() < 18) { query += ch; target = 0; return true; }
        return false;
    }

    @Override public void close() { Config.save(); client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
