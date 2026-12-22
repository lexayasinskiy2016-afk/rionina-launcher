package dev.lumen.core;

import java.util.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

/** Поиск предметов по русскому или английскому названию, даже если язык игры другой. */
public final class Items2 {
    private Items2() {}
    private static final String[][] ALIAS = {{"алмаз", "diamond"}, {"незер", "nether"}, {"желез", "iron"}, {"золот", "gold"}, {"изумруд", "emerald"}, {"тотем", "totem"}, {"яблок", "apple"}, {"жемчуг", "pearl"},
        {"уголь", "coal"}, {"угол", "coal"}, {"меч", "sword"}, {"кирк", "pickaxe"}, {"топор", "_axe"}, {"лопат", "shovel"}, {"мотыг", "hoe"}, {"шалкер", "shulker"}, {"книг", "book"}, {"зель", "potion"}, {"стрел", "arrow"}, {"лук", "bow"},
        {"арбалет", "crossbow"}, {"элитр", "elytra"}, {"фейерверк", "firework"}, {"ракет", "firework"}, {"щит", "shield"}, {"шлем", "helmet"}, {"нагрудник", "chestplate"}, {"понож", "leggings"}, {"ботин", "boots"}, {"хлеб", "bread"},
        {"дерев", "log"}, {"доск", "planks"}, {"камен", "stone"}, {"булыж", "cobblestone"}, {"земл", "dirt"}, {"редстоун", "redstone"}, {"лазурит", "lapis"}, {"медь", "copper"}, {"медн", "copper"}, {"кварц", "quartz"}, {"обсидиан", "obsidian"},
        {"палк", "stick"}, {"факел", "torch"}, {"сундук", "chest"}, {"кристал", "crystal"}, {"опыт", "experience"}, {"динамит", "tnt"}, {"порох", "gunpowder"}, {"звезд", "star"}, {"морков", "carrot"}, {"стейк", "cooked_beef"}, {"кровать", "bed"}, {"ведр", "bucket"}, {"трезуб", "trident"}, {"булав", "mace"}};

    public static String id(ItemStack s) { return Registries.ITEM.getId(s.getItem()).getPath(); }

    public static boolean matches(String query, String id, String name) {
        String q = query.toLowerCase(Locale.ROOT).trim().replace('ё', 'е');
        if (q.isEmpty()) return false;
        if (name.toLowerCase(Locale.ROOT).replace('ё', 'е').contains(q) || id.contains(q.replace(' ', '_'))) return true;
        for (String[] a : ALIAS) if (q.startsWith(a[0]) || q.length() >= 3 && a[0].startsWith(q)) { if (id.contains(a[1])) return true; }
        return false;
    }
    /** Проверяет сам предмет и то, что лежит внутри шалкера. */
    public static boolean matches(String q, ItemStack s) {
        if (s.isEmpty()) return false;
        if (matches(q, id(s), s.getName().getString())) return true;
        var c = s.get(DataComponentTypes.CONTAINER);
        return c != null && c.streamNonEmpty().anyMatch(i -> matches(q, id(i), i.getName().getString()));
    }
}
