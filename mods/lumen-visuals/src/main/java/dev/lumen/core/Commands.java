package dev.lumen.core;

import static com.mojang.brigadier.arguments.IntegerArgumentType.*;
import static com.mojang.brigadier.arguments.StringArgumentType.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;

/** Команды выполняются только у игрока и на сервер не уходят. */
public final class Commands {
    private Commands() {}
    public static void register(CommandDispatcher<FabricClientCommandSource> d) {
        d.register(literal("lumen")
            .then(literal("point").then(argument("x", integer()).then(argument("y", integer()).then(argument("z", integer())
                .executes(c -> point(c.getSource(), getInteger(c, "x"), getInteger(c, "y"), getInteger(c, "z"), ""))
                .then(argument("name", greedyString()).executes(c -> point(c.getSource(), getInteger(c, "x"), getInteger(c, "y"), getInteger(c, "z"), getString(c, "name"))))))))
            .then(literal("find").then(argument("item", greedyString()).executes(c -> {
                var l = ChestMemory.find(getString(c, "item"));
                if (l.isEmpty()) c.getSource().sendError(Text.literal("В открытых тобой сундуках этого нет"));
                for (var h : l.subList(0, Math.min(5, l.size()))) c.getSource().sendFeedback(Text.literal(h.name() + " x" + h.count() + ": " + ChestMemory.where(h.chest())));
                if (!l.isEmpty()) ChestMemory.go(l.get(0));
                return l.size();
            })))
            .then(literal("timer").then(argument("text", greedyString()).executes(c -> timer(c.getSource(), getString(c, "text"))))));
    }
    private static int point(FabricClientCommandSource s, int x, int y, int z, String n) {
        if (Math.abs((long) x) > 30_000_000 || Math.abs((long) z) > 30_000_000) { s.sendError(Text.literal("Таких координат в мире нет")); return 0; }
        var p = Waypoints.add(n, x, y, z);
        Waypoints.active = p;
        s.sendFeedback(Text.literal("Метка «" + p.name + "» поставлена, стрелка ведёт к ней").withColor(Friends.COLOR & 0xFFFFFF));
        return 1;
    }
    /** «10м Босс», «1ч 30м Босс»: время это самое длинное понятное начало строки. */
    private static int timer(FabricClientCommandSource s, String text) {
        String[] w = text.trim().split("\\s+");
        long v = -1;
        String n = "";
        for (int i = w.length; i > 0 && v < 0; i--) {
            v = Timers.parse(String.join(" ", java.util.Arrays.copyOf(w, i)));
            n = String.join(" ", java.util.Arrays.copyOfRange(w, i, w.length));
        }
        if (v < 0) { s.sendError(Text.literal("Не понял время. Примеры: 10м, 90с, 1ч")); return 0; }
        Timers.add(n, v);
        s.sendFeedback(Text.literal("Таймер запущен").withColor(Friends.COLOR & 0xFFFFFF));
        return 1;
    }
}
