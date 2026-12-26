package com.chaosrework;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Butin bonus, lu dans config/betterchaosguardian/loot.json (créé avec les valeurs par défaut s'il n'existe pas).
 * Une entrée est soit un objet {"item", "count", "weight"}, soit un tirage dans une réserve {"pool", "count", "weight"}.
 */
public final class LootTable {
    public enum Rarity { common, rare, epic, legendary }

    public enum Duration { long_fight, medium_fight, short_fight }

    record Entry(String item, String pool, int count, double weight) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<Duration, EnumMap<Rarity, Double>> CHANCES = new EnumMap<>(Duration.class);
    private static final Map<Rarity, List<Entry>> RARITIES = new EnumMap<>(Rarity.class);
    private static final Map<String, List<Entry>> POOLS = new HashMap<>();
    private static List<Entry> guaranteed = List.of();

    private LootTable() {}

    public static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("betterchaosguardian").resolve("loot.json");
    }

    /** Charge loot.json ; renvoie un message à afficher (erreurs comprises). */
    public static synchronized Component load() {
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                    GSON.toJson(defaults(), w);
                }
            }
            JsonObject root;
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(r).getAsJsonObject();
            }
            parse(root);
            return Component.translatable("commands.betterchaosguardian.loot.loaded");
        } catch (Exception e) {
            ChaosRework.LOGGER.error("[Better Chaos Guardian] loot.json illisible, valeurs par défaut utilisées", e);
            parse(defaults());
            return Component.translatable("commands.betterchaosguardian.loot.unreadable", String.valueOf(e.getMessage()));
        }
    }

    private static void parse(JsonObject root) {
        CHANCES.clear();
        RARITIES.clear();
        POOLS.clear();
        JsonObject defaults = defaults();
        JsonObject chances = root.has("rarity_chances") ? root.getAsJsonObject("rarity_chances") : defaults.getAsJsonObject("rarity_chances");
        for (Duration d : Duration.values()) {
            JsonObject table = chances.has(d.name()) ? chances.getAsJsonObject(d.name()) : defaults.getAsJsonObject("rarity_chances").getAsJsonObject(d.name());
            EnumMap<Rarity, Double> map = new EnumMap<>(Rarity.class);
            double total = 0;
            for (Rarity r : Rarity.values()) {
                double v = table.has(r.name()) ? Math.max(0, table.get(r.name()).getAsDouble()) : 0;
                map.put(r, v);
                total += v;
            }
            if (Math.abs(total - 100) > 0.001) {
                Warnings.once("loot-total:" + d, "loot.json : les chances de « " + d.name() + " » font " + total + " % au lieu de 100 % (elles sont utilisées en proportion)");
            }
            CHANCES.put(d, map);
        }
        // Absent d'un fichier plus ancien ou retiré exprès : rien de garanti.
        guaranteed = root.has("guaranteed") ? entries(root.getAsJsonArray("guaranteed"), "garanti") : List.of();
        JsonObject rarities = root.has("rarities") ? root.getAsJsonObject("rarities") : defaults.getAsJsonObject("rarities");
        for (Rarity r : Rarity.values()) {
            JsonArray arr = rarities.has(r.name()) ? rarities.getAsJsonArray(r.name()) : new JsonArray();
            RARITIES.put(r, entries(arr, "rareté " + r.name()));
        }
        JsonObject pools = root.has("pools") ? root.getAsJsonObject("pools") : defaults.getAsJsonObject("pools");
        for (Map.Entry<String, JsonElement> e : pools.entrySet()) {
            POOLS.put(e.getKey(), entries(e.getValue().getAsJsonArray(), "réserve " + e.getKey()));
        }
    }

    private static List<Entry> entries(JsonArray arr, String where) {
        List<Entry> list = new ArrayList<>();
        double total = 0;
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            String item = o.has("item") ? o.get("item").getAsString() : null;
            String pool = o.has("pool") ? o.get("pool").getAsString() : null;
            int count = o.has("count") ? Math.max(1, o.get("count").getAsInt()) : 1;
            double weight = o.has("weight") ? Math.max(0, o.get("weight").getAsDouble()) : 1;
            if (item != null && !itemExists(item)) {
                Warnings.once("loot-item:" + item, "loot.json : l'objet « " + item + " » n'existe pas dans cette version, il est ignoré (" + where + ")");
                continue;
            }
            if (item == null && pool == null) continue;
            list.add(new Entry(item, pool, count, weight));
            total += weight;
        }
        if (where.startsWith("rareté") && !list.isEmpty() && Math.abs(total - 100) > 0.001) {
            Warnings.once("loot-parts:" + where, "loot.json : les parts de la " + where + " font " + total + " % au lieu de 100 % (utilisées en proportion)");
        }
        return list;
    }

    private static boolean itemExists(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.containsKey(rl);
    }

    public static synchronized Rarity rollRarity(Duration duration, RandomSource random) {
        EnumMap<Rarity, Double> map = CHANCES.get(duration);
        double total = map.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total <= 0) return Rarity.common;
        double roll = random.nextDouble() * total;
        for (Rarity r : Rarity.values()) {
            roll -= map.get(r);
            if (roll < 0) return r;
        }
        return Rarity.legendary;
    }

    /** Ce que chaque participant reçoit à coup sûr, en plus de ses tirages. */
    public static synchronized List<ItemStack> rollGuaranteed(RandomSource random) {
        List<ItemStack> items = new ArrayList<>();
        for (Entry e : guaranteed) {
            ItemStack stack = rollFrom(List.of(e), random, 1, 0);
            if (!stack.isEmpty()) items.add(stack);
        }
        return items;
    }

    /** Tire un objet de la rareté donnée ; vide si la rareté n'a aucun objet valide. */
    public static synchronized ItemStack rollItem(Rarity rarity, RandomSource random) {
        return rollFrom(RARITIES.getOrDefault(rarity, List.of()), random, 1, 0);
    }

    private static ItemStack rollFrom(List<Entry> list, RandomSource random, int countMultiplier, int depth) {
        if (list.isEmpty() || depth > 8) return ItemStack.EMPTY;
        double total = list.stream().mapToDouble(Entry::weight).sum();
        if (total <= 0) return ItemStack.EMPTY;
        double roll = random.nextDouble() * total;
        Entry chosen = list.get(list.size() - 1);
        for (Entry e : list) {
            roll -= e.weight();
            if (roll < 0) {
                chosen = e;
                break;
            }
        }
        if (chosen.pool() != null) {
            return rollFrom(POOLS.getOrDefault(chosen.pool(), List.of()), random, countMultiplier * chosen.count(), depth + 1);
        }
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(chosen.item()));
        return new ItemStack(item, chosen.count() * countMultiplier);
    }

    // ---------------- Valeurs par défaut (section 4.10) ----------------

    private static JsonObject defaults() {
        JsonObject root = new JsonObject();
        root.addProperty("_comment", "Better Chaos Guardian bonus loot. Chances in %, shares in % within each rarity. “guaranteed” is given to every participant on top of the rolls. Reload with: /bcg reload");
        JsonObject chances = new JsonObject();
        chances.add("long_fight", chances(45, 33, 17, 5));
        chances.add("medium_fight", chances(32, 35, 23, 10));
        chances.add("short_fight", chances(20, 34, 30, 16));
        root.add("rarity_chances", chances);

        root.add("guaranteed", array(item("draconicevolution:awakened_draconium_ingot", 16, 1)));

        JsonObject rarities = new JsonObject();
        rarities.add("common", array(
                item("draconicevolution:awakened_draconium_ingot", 16, 40),
                item("draconicevolution:dragon_heart", 1, 30),
                item("draconicevolution:awakened_core", 1, 30)));
        rarities.add("rare", array(
                item("draconicevolution:awakened_draconium_block", 4, 35),
                item("draconicevolution:awakened_core", 3, 35),
                item("draconicevolution:large_chaos_frag", 6, 30)));
        rarities.add("epic", array(
                item("draconicevolution:chaotic_core", 1, 40),
                item("draconicevolution:chaos_shard", 1, 35),
                item("draconicevolution:awakened_draconium_block", 8, 25)));
        rarities.add("legendary", array(
                item("draconicevolution:chaotic_core", 2, 30),
                item("draconicevolution:chaos_shard", 3, 30),
                pool("random_chaotic_gear", 1, 40)));
        root.add("rarities", rarities);

        JsonObject pools = new JsonObject();
        pools.add("random_chaotic_gear", array(
                item("draconicevolution:chaotic_sword", 1, 1),
                item("draconicevolution:chaotic_chestpiece", 1, 1),
                item("draconicevolution:chaotic_pickaxe", 1, 1),
                item("draconicevolution:chaotic_axe", 1, 1),
                item("draconicevolution:chaotic_shovel", 1, 1),
                item("draconicevolution:chaotic_bow", 1, 1),
                item("draconicevolution:chaotic_staff", 1, 1),
                pool("chaotic_module", 1, 1)));
        String[] modules = {"aoe", "damage", "energy", "flight", "jump", "large_shield_capacity", "proj_accuracy", "proj_damage",
                "proj_grav_comp", "proj_penetration", "proj_velocity", "shield_capacity", "shield_control", "shield_recovery",
                "speed", "tree_harvest", "undying"};
        JsonArray mods = new JsonArray();
        for (String m : modules) mods.add(item("draconicevolution:item_chaotic_" + m, 1, 1));
        pools.add("chaotic_module", mods);
        root.add("pools", pools);
        return root;
    }

    private static JsonObject chances(double c, double r, double e, double l) {
        JsonObject o = new JsonObject();
        o.addProperty("common", c);
        o.addProperty("rare", r);
        o.addProperty("epic", e);
        o.addProperty("legendary", l);
        return o;
    }

    private static JsonObject item(String id, int count, double weight) {
        JsonObject o = new JsonObject();
        o.addProperty("item", id);
        o.addProperty("count", count);
        o.addProperty("weight", weight);
        return o;
    }

    private static JsonObject pool(String name, int count, double weight) {
        JsonObject o = new JsonObject();
        o.addProperty("pool", name);
        o.addProperty("count", count);
        o.addProperty("weight", weight);
        return o;
    }

    private static JsonArray array(JsonObject... objects) {
        JsonArray a = new JsonArray();
        for (JsonObject o : objects) a.add(o);
        return a;
    }
}
