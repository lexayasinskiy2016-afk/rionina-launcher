package dev.lumen.core;

import java.io.IOException;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.*;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.*;

/** Картинки игрока из config/lumen/images: png, jpg, bmp. Вызывать из потока рендера. */
public final class CustomImages {
    private CustomImages() {}
    public static final Path DIR = Files2.ROOT.resolve("images");
    public static final String[] EXT = {".png", ".jpg", ".jpeg", ".bmp"};
    private static final int MAX_SIDE = 4096;

    public record Img(Identifier id, int w, int h) {}

    private static final Map<String, Optional<Img>> CACHE = new HashMap<>();
    private static List<String> files = List.of();
    private static int next;

    public static List<String> files() { return files; }

    public static void rescan() {
        files = Files2.list(DIR, EXT);
        CACHE.values().forEach(i -> i.ifPresent(x -> MinecraftClient.getInstance().getTextureManager().destroyTexture(x.id)));
        CACHE.clear();
    }

    public static String add(Path src) throws IOException {
        String n = Files2.copyInto(src, DIR, 20L << 20);
        rescan();
        return n;
    }

    public static Img get(String name) { return load(name, false); }
    /** Картинка, разложенная по развёртке плаща. */
    public static Img cape(String name) { return load(name, true); }

    private static Img load(String name, boolean cape) {
        if (name.isEmpty()) return null;
        return CACHE.computeIfAbsent((cape ? "cape/" : "img/") + name, k -> {
            try {
                Path p = DIR.resolve(name).normalize();
                if (!p.startsWith(DIR)) return Optional.empty();
                NativeImage img = read(p);
                if (cape) img = toCape(img);
                Identifier id = Identifier.of("lumen", "custom/" + next++);
                int w = img.getWidth(), h = img.getHeight();
                var tex = dev.lumen.render.G.imageTexture("lumen_custom", img);
                tex.setFilter(!cape || w > 64, false);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
                return Optional.of(new Img(id, w, h));
            } catch (Exception e) {
                dev.lumen.Lumen.LOG.warn("Картинка {} не читается: {}", name, e.getMessage());
                return Optional.empty();
            }
        }).orElse(null);
    }

    static NativeImage read(Path p) throws IOException {
        byte[] raw = Files.readAllBytes(p);
        ByteBuffer in = MemoryUtil.memAlloc(raw.length).put(raw).flip();
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer w = st.mallocInt(1), h = st.mallocInt(1), c = st.mallocInt(1);
            if (!STBImage.stbi_info_from_memory(in, w, h, c)) throw new IOException("это не картинка");
            if (w.get(0) > MAX_SIDE || h.get(0) > MAX_SIDE) throw new IOException("картинка больше " + MAX_SIDE + " пикселей");
            ByteBuffer px = STBImage.stbi_load_from_memory(in, w, h, c, 4);
            if (px == null) throw new IOException("это не картинка");
            try {
                NativeImage out = new NativeImage(w.get(0), h.get(0), false);
                for (int y = 0, i = 0; y < h.get(0); y++) for (int x = 0; x < w.get(0); x++, i += 4)
                    out.setColorArgb(x, y, (px.get(i + 3) & 255) << 24 | (px.get(i) & 255) << 16 | (px.get(i + 1) & 255) << 8 | px.get(i + 2) & 255);
                return out;
            } finally { STBImage.stbi_image_free(px); }
        } finally { MemoryUtil.memFree(in); }
    }

    /** Готовая развёртка 2:1 остаётся как есть, обычная картинка вписывается в спинку плаща. */
    private static NativeImage toCape(NativeImage src) {
        int w = src.getWidth(), h = src.getHeight();
        if (w == h * 2 && w % 64 == 0) return src;
        int k = 16;
        NativeImage out = new NativeImage(64 * k, 32 * k, true);
        // обрезаем по центру до 10:16
        double cw = Math.min(w, h * 10 / 16.0), ch = cw * 16 / 10, ox = (w - cw) / 2, oy = (h - ch) / 2;
        long r = 0, g = 0, b = 0;
        int n = 10 * k * 16 * k;
        for (int y = 0; y < 16 * k; y++) for (int x = 0; x < 10 * k; x++) {
            int c = area(src, ox + cw * x / (10 * k), oy + ch * y / (16 * k), cw / (10 * k), ch / (16 * k));
            out.setColorArgb(k + x, k + y, c | 0xFF000000);
            r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255;
        }
        int avg = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n), edge = Col.lerp(avg, 0xFF000000, .35f);
        for (int y = 0; y < 17 * k; y++) for (int x = 0; x < 22 * k; x++) {
            boolean front = x >= k && x < 11 * k && y >= k;
            if (!front) out.setColorArgb(x, y, x >= 12 * k && y >= k ? avg : edge);
        }
        src.close();
        return out;
    }

    private static int area(NativeImage s, double x, double y, double w, double h) {
        int x0 = (int) x, y0 = (int) y, x1 = Math.min(s.getWidth(), Math.max(x0 + 1, (int) (x + w))), y1 = Math.min(s.getHeight(), Math.max(y0 + 1, (int) (y + h)));
        long r = 0, g = 0, b = 0, n = 0;
        for (int j = Math.max(0, y0); j < y1; j++) for (int i = Math.max(0, x0); i < x1; i++) {
            int c = s.getColorArgb(i, j);
            r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255; n++;
        }
        return n == 0 ? 0 : (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }
}
