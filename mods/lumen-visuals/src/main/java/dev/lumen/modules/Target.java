package dev.lumen.modules;

import java.util.*;
import dev.lumen.core.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.*;

/** Последняя цель, по которой ударил игрок, плюс счётчики боя. */
public final class Target {
    private Target() {}
    private static final long HOLD = 3500;
    public static LivingEntity entity;
    public static long lastHit;
    public static int combo, kills;
    private static final Deque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();

    public static void attack(Entity e) {
        if (!(e instanceof LivingEntity l)) return;
        long now = System.currentTimeMillis();
        combo = l == entity && now - lastHit < HOLD ? combo + 1 : 1;
        entity = l;
        lastHit = now;
    }

    public static boolean active() {
        var p = MinecraftClient.getInstance().player;
        return entity != null && p != null && System.currentTimeMillis() - lastHit < HOLD && !entity.isRemoved() && !entity.isInvisibleTo(p);
    }

    private static boolean dead;

    public static void tick() {
        var me = MinecraftClient.getInstance().player;
        if (me.isDead() && !dead) for (Module m : Modules.ALL) if (m.enabled) m.onDeath();
        dead = me.isDead();
        if (entity == null) return;
        if (entity.isDead()) {
            if (System.currentTimeMillis() - lastHit < HOLD) {
                kills++;
                for (Module m : Modules.ALL) if (m.enabled) m.onKill(entity);
            }
            entity = null;
            combo = 0;
        } else if (System.currentTimeMillis() - lastHit > HOLD || entity.isRemoved()) {
            entity = null;
            combo = 0;
        }
        var p = MinecraftClient.getInstance().player;
        if (p != null && p.hurtTime == 9) combo = 0;
    }

    public static void click(int button) { (button == 0 ? LEFT : RIGHT).add(System.currentTimeMillis()); }

    public static int cps(int button) {
        var q = button == 0 ? LEFT : RIGHT;
        while (!q.isEmpty() && System.currentTimeMillis() - q.peek() > 1000) q.poll();
        return q.size();
    }
}
