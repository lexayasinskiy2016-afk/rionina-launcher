package dev.lumen.core;

import java.util.regex.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.*;

/** Обработка строк чата: время, повторы, координаты, упоминания. */
public final class ChatTools {
    private ChatTools() {}
    private static final Pattern LABELED = Pattern.compile("(?i)\\bx\\s*[:=]?\\s*(-?\\d{1,8})(?:\\.\\d+)?[\\s,;|]+y\\s*[:=]?\\s*(-?\\d{1,4})(?:\\.\\d+)?[\\s,;|]+z\\s*[:=]?\\s*(-?\\d{1,8})");
    private static final Pattern PLAIN = Pattern.compile("(?<![\\d.:/-])(-?\\d{1,8})[\\s,;]+(-?\\d{1,3})[\\s,;]+(-?\\d{1,8})(?![\\d.:/])");

    private static String last = "";
    private static int repeat = 1;
    public static long shownAt;

    /** {x, y, z, название} или null. */
    public static String[] coords(String s) {
        Matcher m = LABELED.matcher(s);
        if (!m.find()) {
            m = PLAIN.matcher(s);
            if (!m.find() || Math.abs(Long.parseLong(m.group(1))) < 20 && Math.abs(Long.parseLong(m.group(3))) < 20) return null;
        }
        String n = s.substring(0, m.start());
        n = n.substring(n.lastIndexOf('>') + 1).replaceAll("[^\\p{L}\\p{N} _-]", " ").replaceAll("\\s+", " ").replaceAll("[ _-]+$", "").trim();
        if (n.length() > 24) n = n.substring(n.length() - 24).trim();
        return new String[]{m.group(1), m.group(2), m.group(3), n.isEmpty() ? "Из чата" : n};
    }

    /** Возвращает новую строку; remove вызывается, если предыдущую надо заменить счётчиком. */
    public static Text process(Text in, Runnable remove) {
        shownAt = System.nanoTime();
        var o = dev.lumen.modules.Modules.CHAT;
        if (!o.enabled) return in;
        String raw = in.getString();
        MutableText out = Text.empty();
        if (o.time.value) out.append(Text.literal(java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm "))).withColor(0x7A8194));
        var mc = MinecraftClient.getInstance();
        String me = mc.getSession().getUsername();
        boolean mention = o.mention.value && Pattern.compile("(?i)(?<![\\w])" + Pattern.quote(me) + "(?![\\w])").matcher(raw).find() && !raw.startsWith("<" + me + ">") && mc.player != null;
        if (mention) {
            out.append(Text.literal("● ").withColor(Theme.at(0) & 0xFFFFFF));
            dev.lumen.modules.Client.play(net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f, .4f);
        }
        out.append(in);
        String[] c = o.coords.value ? coords(raw) : null;
        if (c != null) out.append(Text.literal(" [+ метка]").setStyle(Style.EMPTY.withColor(Friends.COLOR & 0xFFFFFF)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lumen point " + c[0] + " " + c[1] + " " + c[2] + " " + c[3]))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal("Нажми, чтобы поставить метку «" + c[3] + "»")))));
        if (o.stack.value && raw.equals(last) && !raw.isBlank()) {
            repeat++;
            remove.run();
            out.append(Text.literal(" (x" + repeat + ")").withColor(0xFFC14D));
        } else repeat = 1;
        last = raw;
        return out;
    }

    public static void reset() { last = ""; repeat = 1; }
}
