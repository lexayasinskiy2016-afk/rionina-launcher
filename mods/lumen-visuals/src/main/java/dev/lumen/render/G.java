package dev.lumen.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Всё, что напрямую трогает движок отрисовки, — здесь. Движок сильно меняется между версиями
 * Minecraft, поэтому для них лежат свои копии этого файла (versions/&lt;mc&gt;/java).
 * Эта — для 1.21.2–1.21.4.
 */
public final class G {
    private G() {}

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

    /** Мировые координаты задаём сами (относительно камеры), поэтому матрица вида — единичная. */
    public static void pushView() { RenderSystem.getModelViewStack().pushMatrix().identity(); }
    public static void popView() { RenderSystem.getModelViewStack().popMatrix(); }

    /**
     * Рисует фигуру. tex == null — только цвет (вершины: позиция, цвет),
     * иначе текстура (позиция, uv, цвет). Состояние движка после вызова — обычное.
     */
    public static void draw(Mode mode, Identifier tex, boolean additive, boolean depthWrite, boolean depthTest, Consumer<BufferBuilder> f) {
        RenderSystem.enableBlend();
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(depthWrite);
        if (depthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        BufferBuilder b;
        if (tex == null) {
            RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            b = Tessellator.getInstance().begin(dm(mode), VertexFormats.POSITION_COLOR);
        } else {
            RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            RenderSystem.setShaderTexture(0, tex);
            b = Tessellator.getInstance().begin(dm(mode), VertexFormats.POSITION_TEXTURE_COLOR);
        }
        f.accept(b);
        BuiltBuffer built = b.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** Текстура из готовой картинки. */
    public static NativeImageBackedTexture imageTexture(String name, net.minecraft.client.texture.NativeImage img) { return new NativeImageBackedTexture(img); }

    /** Делает кадр источником для glReadPixels. */
    public static void bindForRead(net.minecraft.client.gl.Framebuffer fb) { fb.beginWrite(false); }

    public static void color(float r, float g, float b, float a) { RenderSystem.setShaderColor(r, g, b, a); }

    /** Своя текстура блеска зачарований вместо стандартной. */
    public static void glintTexture(Identifier tex) { RenderSystem.setShaderTexture(0, tex); }

    /** Текстура, которую мод сам рисует по пикселям (мини-карта и т. п.). */
    public static NativeImageBackedTexture dynamicTexture(String name, int w, int h) { return new NativeImageBackedTexture(w, h, true); }

    /** Загружает в видеокарту текстуру подсветки урона (она висит на втором текстурном слоте). */
    public static void uploadOverlay(NativeImageBackedTexture tex) {
        RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE1);
        tex.upload();
        RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
    }

}
