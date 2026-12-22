package dev.lumen.render;

import java.nio.*;
import java.nio.file.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.text.*;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

/** Снимок мира без интерфейса с размытым фоном. Считается в фоне, игра не подвисает. */
public final class Photo {
    private Photo() {}
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static Path dir() { return mc.runDirectory.toPath().resolve("screenshots"); }
    public static volatile Path last;

    static float linear(float z, float near, float far) { return 2 * near * far / (far + near - (z * 2 - 1) * (far - near)); }

    /** Вызывать сразу после мира, пока глубина ещё не очищена. focus меньше нуля = по центру экрана. */
    public static void take(float focus, float blur, float far, boolean vignette) {
        var fb = mc.getFramebuffer();
        int w = fb.textureWidth, h = fb.textureHeight;
        ByteBuffer px = MemoryUtil.memAlloc(w * h * 4);
        FloatBuffer dz = MemoryUtil.memAllocFloat(w * h);
        fb.beginWrite(false);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glReadPixels(0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
        GL11.glReadPixels(0, 0, w, h, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, dz);
        Path to = dir().resolve("lumen-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS")) + ".png");
        net.minecraft.util.Util.getIoWorkerExecutor().execute(() -> {
            try {
                NativeImage img = process(px, dz, w, h, focus, blur, far, vignette);
                save(img, to);
            } catch (Exception e) { dev.lumen.Lumen.LOG.error("Фото не сохранилось", e); }
            finally { MemoryUtil.memFree(px); MemoryUtil.memFree(dz); }
        });
    }

    private static NativeImage process(ByteBuffer px, FloatBuffer dz, int w, int h, float focus, float blur, float far, boolean vignette) {
        int n = w * h;
        float[] coc = new float[n];
        float f = focus > 0 ? focus : Math.min(far, linear(dz.get(h / 2 * w + w / 2), .05f, far));
        float edge = Math.max(.8f, f * .25f);
        for (int i = 0; i < n; i++) coc[i] = Math.max(0, Math.min(1, (linear(dz.get(i), .05f, far) - f - edge) / (f * .8f + 3)));
        float[][] src = new float[4][n];
        for (int i = 0; i < n; i++) {
            // передний план не подмешиваем, иначе вокруг персонажа будет ореол
            float k = coc[i] + .0001f;
            for (int c = 0; c < 3; c++) src[c][i] = (px.get(i * 4 + c) & 255) * k;
            src[3][i] = k;
        }
        int r = Math.max(1, Math.round(h * blur / 100f));
        float[] tmp = new float[n];
        for (float[] a : src) for (int p = 0; p < 3; p++) { box(a, tmp, w, h, r, 1, w); box(tmp, a, h, w, r, w, 1); }
        NativeImage out = new NativeImage(w, h, false);
        for (int i = 0; i < n; i++) {
            int x = i % w, y = i / w, v = 0;
            float k = Math.min(1, coc[i] * 2), dx = x * 2f / w - 1, dy = y * 2f / h - 1, vg = vignette ? 1 - .28f * Math.max(0, dx * dx + dy * dy - .5f) : 1;
            for (int c = 0; c < 3; c++) {
                float b = src[c][i] / src[3][i], q = px.get(i * 4 + c) & 255;
                v = v << 8 | Math.max(0, Math.min(255, Math.round((q + (b - q) * k) * vg)));
            }
            out.setColorArgb(x, h - 1 - y, 0xFF000000 | v);
        }
        return out;
    }
    /** Усреднение вдоль строк; step и row задают направление. */
    private static void box(float[] a, float[] out, int len, int lines, int r, int step, int row) {
        for (int l = 0; l < lines; l++) {
            int o = l * row;
            float sum = 0;
            for (int i = -r; i <= r; i++) sum += a[o + Math.max(0, Math.min(len - 1, i)) * step];
            for (int i = 0; i < len; i++) {
                out[o + i * step] = sum / (2 * r + 1);
                sum += a[o + Math.min(len - 1, i + r + 1) * step] - a[o + Math.max(0, i - r) * step];
            }
        }
    }

    /** Прямоугольник экрана в координатах интерфейса. */
    public static void card(float x, float y, float w, float h) {
        double k = mc.getWindow().getScaleFactor();
        int px = (int) (x * k), pw = (int) (w * k), ph = (int) (h * k), py = mc.getFramebuffer().textureHeight - (int) (y * k) - ph;
        ByteBuffer b = MemoryUtil.memAlloc(pw * ph * 4);
        mc.getFramebuffer().beginWrite(false);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glReadPixels(px, py, pw, ph, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
        NativeImage img = new NativeImage(pw, ph, false);
        for (int i = 0; i < pw * ph; i++) img.setColorArgb(i % pw, ph - 1 - i / pw, 0xFF000000 | (b.get(i * 4) & 255) << 16 | (b.get(i * 4 + 1) & 255) << 8 | b.get(i * 4 + 2) & 255);
        MemoryUtil.memFree(b);
        Path to = dir().resolve("lumen-card-" + System.currentTimeMillis() + ".png");
        net.minecraft.util.Util.getIoWorkerExecutor().execute(() -> { try { save(img, to); } catch (Exception e) { dev.lumen.Lumen.LOG.error("Карточка не сохранилась", e); } });
    }
    private static void save(NativeImage img, Path to) throws java.io.IOException {
        try (img) { Files.createDirectories(to.getParent()); img.writeTo(to); }
        last = to;
        mc.execute(() -> mc.inGameHud.getChatHud().addMessage(Text.literal("Картинка сохранена: ").append(Text.literal("открыть").setStyle(Style.EMPTY.withUnderline(true).withColor(0x5CF29A).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, to.toAbsolutePath().toString()))))));
    }
}
