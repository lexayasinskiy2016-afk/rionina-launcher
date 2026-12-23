package dev.lumen.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import org.joml.Matrix4f;

/** Размытие в движении: подмешивает прошлый кадр мира к текущему. HUD не затрагивает. Копия для 1.21.5. */
public final class Blur {
    private Blur() {}
    private static Framebuffer prev;
    private static boolean valid;
    private static long last;

    public static void reset() { valid = false; }

    public static void apply(float power) {
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        long now = System.nanoTime();
        float dt = (now - last) / 1e9f;
        last = now;
        if (prev == null || prev.textureWidth != main.textureWidth || prev.textureHeight != main.textureHeight) {
            if (prev != null) prev.delete();
            prev = new SimpleFramebuffer("lumen_blur", main.textureWidth, main.textureHeight, false);
            valid = false;
        }
        if (valid && dt < .25f) {
            // одинаковая сила при любом FPS
            int a = Math.round(255 * Math.min(.93f, (float) Math.pow(power, dt * 60)));
            int c = a << 24 | 0xFFFFFF;
            RenderPipeline p = G.pipeline(Mode.QUADS, true, false, false, false, false);
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(), ProjectionType.ORTHOGRAPHIC);
            G.pushView();
            G.color(1, 1, 1, 1);
            G.draw(p, prev.getColorAttachment(), b -> {
                b.vertex(-1, -1, 0).texture(0, 0).color(c);
                b.vertex(1, -1, 0).texture(1, 0).color(c);
                b.vertex(1, 1, 0).texture(1, 1).color(c);
                b.vertex(-1, 1, 0).texture(0, 1).color(c);
            });
            G.popView();
            RenderSystem.restoreProjectionMatrix();
        }
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getColorAttachment(), prev.getColorAttachment(), 0, 0, 0, 0, 0, main.textureWidth, main.textureHeight);
        valid = true;
    }
}
