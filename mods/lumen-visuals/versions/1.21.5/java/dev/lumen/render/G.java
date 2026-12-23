package dev.lumen.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Всё, что напрямую трогает движок отрисовки. Эта копия — для 1.21.5: здесь у игры новый движок,
 * состояние (смешивание, глубина) задаётся «конвейерами», а не переключателями.
 */
public final class G {
    private G() {}
    private static final Map<String, RenderPipeline> PIPES = new HashMap<>();

    private static VertexFormat.DrawMode dm(Mode m) {
        return switch (m) {
            case QUADS -> VertexFormat.DrawMode.QUADS;
            case TRIANGLES -> VertexFormat.DrawMode.TRIANGLES;
            case TRIANGLE_STRIP -> VertexFormat.DrawMode.TRIANGLE_STRIP;
            case TRIANGLE_FAN -> VertexFormat.DrawMode.TRIANGLE_FAN;
            case LINES -> VertexFormat.DrawMode.DEBUG_LINES;
            case LINE_STRIP -> VertexFormat.DrawMode.DEBUG_LINE_STRIP;
        };
    }

    /** Конвейер под сочетание настроек; создаётся один раз. */
    public static RenderPipeline pipeline(Mode mode, boolean tex, boolean additive, boolean depthWrite, boolean depthTest, boolean writeAlpha) {
        String key = (mode + "_" + (tex ? "tex" : "col") + (additive ? "_add" : "") + (depthWrite ? "_dw" : "") + (depthTest ? "_dt" : "") + (writeAlpha ? "" : "_noa")).toLowerCase();
        return PIPES.computeIfAbsent(key, k -> {
            String shader = tex ? "core/position_tex_color" : "core/position_color";
            RenderPipeline.Builder b = RenderPipeline.builder()
                .withLocation(Identifier.of("lumen", "pipeline/" + k))
                .withVertexShader(shader).withFragmentShader(shader)
                .withUniform("ModelViewMat", UniformType.MATRIX4X4)
                .withUniform("ProjMat", UniformType.MATRIX4X4)
                .withUniform("ColorModulator", UniformType.VEC4)
                .withBlend(additive ? BlendFunction.LIGHTNING : BlendFunction.TRANSLUCENT)
                .withCull(false)
                .withColorWrite(true, writeAlpha)
                .withDepthWrite(depthWrite)
                .withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
                .withVertexFormat(tex ? VertexFormats.POSITION_TEXTURE_COLOR : VertexFormats.POSITION_COLOR, dm(mode));
            if (tex) b.withSampler("Sampler0");
            return b.build();
        });
    }

    public static void pushView() { RenderSystem.getModelViewStack().pushMatrix().identity(); }
    public static void popView() { RenderSystem.getModelViewStack().popMatrix(); }

    public static void draw(Mode mode, Identifier tex, boolean additive, boolean depthWrite, boolean depthTest, Consumer<BufferBuilder> f) {
        GpuTexture t = tex == null ? null : MinecraftClient.getInstance().getTextureManager().getTexture(tex).getGlTexture();
        draw(pipeline(mode, tex != null, additive, depthWrite, depthTest, true), t, f);
    }

    /** Рисует вершины конвейером p в основной кадр (с текстурой t, если она есть). */
    public static void draw(RenderPipeline p, GpuTexture t, Consumer<BufferBuilder> f) {
        BufferBuilder b = Tessellator.getInstance().begin(p.getVertexFormatMode(), p.getVertexFormat());
        f.accept(b);
        BuiltBuffer built = b.endNullable();
        if (built == null) return;
        try (built) {
            BuiltBuffer.DrawParameters dp = built.getDrawParameters();
            GpuBuffer vb = p.getVertexFormat().uploadImmediateVertexBuffer(built.getBuffer());
            GpuBuffer ib;
            VertexFormat.IndexType it;
            if (built.getSortedBuffer() == null) {
                RenderSystem.ShapeIndexBuffer seq = RenderSystem.getSequentialBuffer(dp.mode());
                ib = seq.getIndexBuffer(dp.indexCount());
                it = seq.getIndexType();
            } else {
                ib = p.getVertexFormat().uploadImmediateIndexBuffer(built.getSortedBuffer());
                it = dp.indexType();
            }
            Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    fb.getColorAttachment(), OptionalInt.empty(), fb.useDepthAttachment ? fb.getDepthAttachment() : null, OptionalDouble.empty())) {
                pass.setPipeline(p);
                pass.setVertexBuffer(0, vb);
                if (RenderSystem.SCISSOR_STATE.isEnabled()) pass.enableScissor(RenderSystem.SCISSOR_STATE);
                if (t != null) pass.bindSampler("Sampler0", t);
                pass.setIndexBuffer(ib, it);
                pass.drawIndexed(0, dp.indexCount());
            }
        }
    }

    public static NativeImageBackedTexture imageTexture(String name, net.minecraft.client.texture.NativeImage img) { return new NativeImageBackedTexture(() -> name, img); }

    /** Делает кадр источником для glReadPixels. */
    public static void bindForRead(Framebuffer fb) {
        var fm = ((net.minecraft.client.gl.GlBackend) RenderSystem.getDevice()).getFramebufferManager();
        int id = ((net.minecraft.client.texture.GlTexture) fb.getColorAttachment()).getOrCreateFramebuffer(fm, fb.useDepthAttachment ? fb.getDepthAttachment() : null);
        com.mojang.blaze3d.opengl.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER, id);
    }

    public static void color(float r, float g, float b, float a) { RenderSystem.setShaderColor(r, g, b, a); }

    public static void glintTexture(Identifier tex) {
        RenderSystem.setShaderTexture(0, MinecraftClient.getInstance().getTextureManager().getTexture(tex).getGlTexture());
    }

    public static NativeImageBackedTexture dynamicTexture(String name, int w, int h) { return new NativeImageBackedTexture(() -> name, w, h, true); }

    public static void uploadOverlay(NativeImageBackedTexture tex) { tex.upload(); }
}
