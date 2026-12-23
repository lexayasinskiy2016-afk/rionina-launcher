package dev.lumen.compat;

import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Поля и методы игры, которые переименовывались между версиями. Эта копия — для 1.21.5+. */
public final class Game {
    private Game() {}
    public static double prevX(Entity e) { return e.lastX; }
    public static double prevY(Entity e) { return e.lastY; }
    public static double prevZ(Entity e) { return e.lastZ; }
    public static float prevBodyYaw(LivingEntity e) { return e.lastBodyYaw; }
    public static float tickDelta(RenderTickCounter t) { return t.getTickProgress(false); }
    public static void moveY(net.minecraft.client.model.ModelPart p, float d) { p.originY += d; }
    public static net.minecraft.text.ClickEvent runCommand(String c) { return new net.minecraft.text.ClickEvent.RunCommand(c); }
    public static net.minecraft.text.ClickEvent openFile(String f) { return new net.minecraft.text.ClickEvent.OpenFile(f); }
    public static net.minecraft.text.HoverEvent showText(net.minecraft.text.Text t) { return new net.minecraft.text.HoverEvent.ShowText(t); }
    public static void narrate(String s) { com.mojang.text2speech.Narrator.getNarrator().say(s, true, 1f); }
}
