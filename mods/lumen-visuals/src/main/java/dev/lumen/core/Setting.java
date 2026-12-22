package dev.lumen.core;

import com.google.gson.*;
import java.util.function.BooleanSupplier;

/** Базовая настройка модуля. */
public abstract class Setting {
    public final String name;
    private BooleanSupplier visible = () -> true;

    protected Setting(String name) { this.name = name; }

    public boolean visible() { return visible.getAsBoolean(); }
    protected void setVisible(BooleanSupplier s) { visible = s; }
    public abstract JsonElement save();
    public abstract void load(JsonElement e);

    public static class Bool extends Setting {
        public boolean value;
        public float anim;
        public Bool(String name, boolean def) { super(name); value = def; }
        public Bool when(BooleanSupplier s) { setVisible(s); return this; }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) { value = e.getAsBoolean(); }
    }

    public static class Num extends Setting {
        public final double min, max, step;
        public double value;
        public Num(String name, double def, double min, double max, double step) {
            super(name); value = def; this.min = min; this.max = max; this.step = step;
        }
        public Num when(BooleanSupplier s) { setVisible(s); return this; }
        public float f() { return (float) value; }
        public int i() { return (int) Math.round(value); }
        public void set(double v) {
            v = Math.round(v / step) * step;
            value = Math.max(min, Math.min(max, v));
        }
        public String text() { return step >= 1 ? String.valueOf(i()) : String.format(java.util.Locale.ROOT, step < 0.1 ? "%.2f" : "%.1f", value); }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) { double v = e.getAsDouble(); if (Double.isFinite(v)) set(v); }
    }

    public static class Mode extends Setting {
        public final String[] modes;
        public int index;
        public Mode(String name, String... modes) { super(name); this.modes = modes; }
        public Mode def(int i) { index = i; return this; }
        public Mode when(BooleanSupplier s) { setVisible(s); return this; }
        public boolean is(int i) { return index == i; }
        public String get() { return modes[index]; }
        public void cycle(int d) { index = Math.floorMod(index + d, modes.length); }
        public JsonElement save() { return new JsonPrimitive(index); }
        public void load(JsonElement e) { index = Math.floorMod(e.getAsInt(), modes.length); }
    }

    /** Цвет в HSB + прозрачность; может следовать теме. */
    public static class Color extends Setting {
        public final float[] hsba = new float[4];
        public boolean theme;
        public Color(String name, int argb, boolean theme) {
            super(name);
            float[] h = Col.toHsb(argb);
            System.arraycopy(h, 0, hsba, 0, 3);
            hsba[3] = (argb >>> 24) / 255f;
            this.theme = theme;
        }
        public Color when(BooleanSupplier s) { setVisible(s); return this; }
        public int own() { return Col.alpha(Col.hsb(hsba[0], hsba[1], hsba[2]) | 0xFF000000, hsba[3]); }
        public int get() { return get(0); }
        /** offset сдвигает фазу градиента темы. */
        public int get(float offset) { return theme ? Col.alpha(Theme.at(offset), hsba[3]) : own(); }
        public JsonElement save() {
            JsonArray a = new JsonArray();
            for (float f : hsba) a.add(f);
            a.add(theme);
            return a;
        }
        public void load(JsonElement e) {
            JsonArray a = e.getAsJsonArray();
            for (int i = 0; i < 4; i++) hsba[i] = Math.max(0, Math.min(1, a.get(i).getAsFloat()));
            theme = a.get(4).getAsBoolean();
        }
    }

    /** Имя файла из папки своих звуков. */
    public static class Sound extends Setting {
        public String value = "";
        public Sound(String name) { super(name); }
        public Sound when(BooleanSupplier s) { setVisible(s); return this; }
        public void cycle(int d) {
            var f = files();
            if (!f.isEmpty()) value = f.get(Math.floorMod(f.indexOf(value) + (f.contains(value) || d > 0 ? d : 0), f.size()));
        }
        public java.util.List<String> files() { return CustomSounds.files(); }
        public String status() { return CustomSounds.status(value); }
        public String hint() { return "перетащи звук в это окно"; }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) { value = e.getAsString(); }
    }

    /** Имя файла из папки своих картинок. */
    public static class Image extends Sound {
        public Image(String name) { super(name); }
        @Override public Image when(BooleanSupplier s) { setVisible(s); return this; }
        @Override public java.util.List<String> files() { return CustomImages.files(); }
        @Override public String status() { return value.isEmpty() || CustomImages.get(value) != null ? "" : "не читается"; }
        @Override public String hint() { return "перетащи картинку в это окно"; }
    }

    /** Рисунок по клеточкам. */
    public static class Grid extends Setting {
        public static final int N = 15;
        public final boolean[] cells = new boolean[N * N];
        public Grid(String name, String... rows) {
            super(name);
            for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) cells[(y + (N - rows.length) / 2) * N + x + (N - rows[y].length()) / 2] = rows[y].charAt(x) == '#';
        }
        public Grid when(BooleanSupplier s) { setVisible(s); return this; }
        public JsonElement save() { StringBuilder b = new StringBuilder(); for (boolean c : cells) b.append(c ? '#' : '.'); return new JsonPrimitive(b.toString()); }
        public void load(JsonElement e) { String s = e.getAsString(); if (s.length() == cells.length) for (int i = 0; i < cells.length; i++) cells[i] = s.charAt(i) == '#'; }
    }

    public static class Button extends Setting {
        public final String label;
        public final Runnable action;
        public Button(String name, String label, Runnable action) { super(name); this.label = label; this.action = action; }
        public JsonElement save() { return JsonNull.INSTANCE; }
        public void load(JsonElement e) {}
    }
}
