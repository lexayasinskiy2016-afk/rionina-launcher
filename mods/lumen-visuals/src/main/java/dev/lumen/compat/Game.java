package dev.lumen.compat;

import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Поля и методы игры, которые переименовывались между версиями. Эта копия — для 1.21.2–1.21.4. */
public final class Game {
    private Game() {}
    public static double prevX(Entity e) { return e.prevX; }
    public static double prevY(Entity e) { return e.prevY; }
    public static double prevZ(Entity e) { return e.prevZ; }
    public static float prevBodyYaw(LivingEntity e) { return e.prevBodyYaw; }
    public static float tickDelta(RenderTickCounter t) { return t.getTickDelta(false); }
    public static void moveY(net.minecraft.client.model.ModelPart p, float d) { p.pivotY += d; }
    public static net.minecraft.text.ClickEvent runCommand(String c) { return new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.RUN_COMMAND, c); }
    public static net.minecraft.text.ClickEvent openFile(String f) { return new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.OPEN_FILE, f); }
    public static net.minecraft.text.HoverEvent showText(net.minecraft.text.Text t) { return new net.minecraft.text.HoverEvent(net.minecraft.text.HoverEvent.Action.SHOW_TEXT, t); }
    public static void narrate(String s) { com.mojang.text2speech.Narrator.getNarrator().say(s, true); }
}
