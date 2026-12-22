package dev.lumen.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.*;

/** 3D-примитивы. Всё рисуется с проверкой глубины, сквозь стены ничего не видно. */
public final class R3 {
    public static Identifier tex(String n) { return Identifier.of("lumen", "textures/fx/" + n + ".png"); }

    public final Vec3d cam;
    public final Quaternionf rot;
    private final Matrix4f mat;

    public R3(Camera camera) {
        cam = camera.getPos();
        rot = new Quaternionf(camera.getRotation());
        mat = new Matrix4f().rotation(new Quaternionf(rot).conjugate());
    }

    private static Matrix4f view = new Matrix4f();
    private static Vec3d eye = Vec3d.ZERO;

    /** Запоминает камеру кадра, чтобы HUD мог найти точку мира на экране. */
    public void capture(Matrix4f projection) { view = new Matrix4f(projection).mul(mat); eye = cam; }

    /** Экранные координаты точки или null, если она позади. */
    public static float[] project(Vec3d p, float sw, float sh) {
        Vector4f v = view.transform(new Vector4f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z), 1));
        return v.w <= .01f ? null : new float[]{(v.x / v.w + 1) / 2 * sw, (1 - v.y / v.w) / 2 * sh};
    }

    public void begin() {
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    public void end() {
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.getModelViewStack().popMatrix();
    }

    private static void blend(boolean additive) {
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
    }

    public void shape(VertexFormat.DrawMode mode, boolean additive, Consumer<BufferBuilder> f) {
        blend(additive);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferBuilder b = Tessellator.getInstance().begin(mode, VertexFormats.POSITION_COLOR);
        f.accept(b);
        BuiltBuffer built = b.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
    }

    public void sprites(Identifier texture, boolean additive, Consumer<BufferBuilder> f) {
        blend(additive);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        f.accept(b);
        BuiltBuffer built = b.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
    }

    public void v(BufferBuilder b, double x, double y, double z, int color) {
        b.vertex(mat, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).color(color);
    }

    public void vt(BufferBuilder b, double x, double y, double z, float u, float v, int color) {
        b.vertex(mat, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).texture(u, v).color(color);
    }

    /** Спрайт, повёрнутый к камере. */
    public void sprite(BufferBuilder b, double x, double y, double z, float size, float angle, int color) {
        float cs = (float) java.lang.Math.cos(angle) * size, sn = (float) java.lang.Math.sin(angle) * size;
        Vector3f r = new Vector3f(1, 0, 0).rotate(rot), u = new Vector3f(0, 1, 0).rotate(rot);
        for (int i = 0; i < 4; i++) {
            int sx = i == 0 || i == 1 ? -1 : 1, sy = i == 0 || i == 3 ? -1 : 1;
            float px = sx * cs - sy * sn, py = sx * sn + sy * cs;
            b.vertex(mat, (float) (x - cam.x) + r.x * px + u.x * py, (float) (y - cam.y) + r.y * px + u.y * py, (float) (z - cam.z) + r.z * px + u.z * py)
                .texture((sx + 1) / 2f, (1 - sy) / 2f).color(color);
        }
    }

    public void text(String s, double x, double y, double z, float scale, int color) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Matrix4f m = new Matrix4f(mat).translate((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).rotate(rot).scale(scale, -scale, scale);
        var vc = mc.getBufferBuilders().getEntityVertexConsumers();
        mc.textRenderer.draw(R2.t(s), -R2.width(s) / 2, -4, color, false, m, vc, TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
        vc.draw();
        begin2();
    }

    /** Возврат состояния после чужого слоя рендера. */
    private void begin2() {
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
    }
}
