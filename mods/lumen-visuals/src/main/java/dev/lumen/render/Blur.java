package dev.lumen.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.*;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

/** Размытие в движении: подмешивает прошлый кадр мира к текущему. HUD не затрагивает. */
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
            prev = new SimpleFramebuffer(main.textureWidth, main.textureHeight, false);
            valid = false;
        }
        main.beginWrite(false);
        if (valid && dt < .25f) {
            // одинаковая сила при любом FPS
            int a = Math.round(255 * Math.min(.93f, (float) Math.pow(power, dt * 60)));
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(), ProjectionType.ORTHOGRAPHIC);
            RenderSystem.getModelViewStack().pushMatrix().identity();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.colorMask(true, true, true, false);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            RenderSystem.setShaderTexture(0, prev.getColorAttachment());
            BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            int c = a << 24 | 0xFFFFFF;
            b.vertex(-1, -1, 0).texture(0, 0).color(c);
            b.vertex(1, -1, 0).texture(1, 0).color(c);
            b.vertex(1, 1, 0).texture(1, 1).color(c);
            b.vertex(-1, 1, 0).texture(0, 1).color(c);
            BufferRenderer.drawWithGlobalProgram(b.end());
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prev.fbo);
        GlStateManager._glBlitFrameBuffer(0, 0, main.textureWidth, main.textureHeight, 0, 0, prev.textureWidth, prev.textureHeight, GL30.GL_COLOR_BUFFER_BIT, GL30.GL_NEAREST);
        valid = true;
        main.beginWrite(false);
    }
}
