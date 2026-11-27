package com.mahghuuuls.materialenchanting.catalog;

import com.mahghuuuls.materialenchanting.container.PackPolicy;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.internal.Streams;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CatalogLoader {
    interface Registry {
        boolean registered(ResourceLocation id);
        int maximum(ResourceLocation id);
        default PackPolicy.Availability availability(ResourceLocation id) { return PackPolicy.Availability.ENABLED; }
        Item item(ResourceLocation id);
        int ore(String name);
    }

    private static final Registry FORGE = new Registry() {
        public boolean registered(ResourceLocation id) { return ForgeRegistries.ENCHANTMENTS.containsKey(id); }

        public int maximum(ResourceLocation id) {
            Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(id);
            return PackPolicy.maximum(enchantment);
        }

        public PackPolicy.Availability availability(ResourceLocation id) {
            return PackPolicy.availability(ForgeRegistries.ENCHANTMENTS.getValue(id));
        }

        public Item item(ResourceLocation id) {
            Item item = ForgeRegistries.ITEMS.getValue(id);
            return item == Items.AIR ? null : item;
        }

        public int ore(String name) {
            return OreDictionary.doesOreNameExist(name) && !OreDictionary.getOres(name, false).isEmpty()
                    ? OreDictionary.getOreID(name) : -1;
        }
    };

    public static RecipeCatalog load(Path file) {
        return load(file, FORGE);
    }

    static RecipeCatalog load(Path file, Registry registry) {
        try {
            Files.createDirectories(file.getParent());
            try {
                Files.write(file, Collections.singletonList("[]"), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException existing) {
                // A pack owns its catalog, including an intentionally empty or malformed one.
            }
            try (Reader input = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonReader reader = new JsonReader(input);
                JsonElement root = Streams.parse(reader);
                if (!root.isJsonArray() || reader.peek() != JsonToken.END_DOCUMENT) {
                    throw new JsonParseException("expected one JSON array of recipes");
                }
                return resolve(root.getAsJsonArray(), registry);
            }
        } catch (IOException | JsonParseException ex) {
            return new RecipeCatalog(Collections.emptyMap(), Collections.emptyList(), diagnosticText(ex.toString()));
        }
    }

    private static RecipeCatalog resolve(JsonArray entries, Registry registry) {
        Map<String, RecipeCatalog.Recipe> recipes = new LinkedHashMap<>();
        Map<String, Integer> firstEntry = new HashMap<>();
        List<String> rejected = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            String label = "entry " + (i + 1);
            try {
                JsonObject entry = object(entries.get(i), "recipe");
                ResourceLocation id = id(string(entry, "enchantment"));
                int rank = integer(entry, "rank", 1);
                String key = id + "#" + rank;
                label += " (" + diagnosticText(key) + ")";
                Integer first = firstEntry.putIfAbsent(key, i + 1);
                if (first != null) {
                    if (recipes.remove(key) != null) {
                        rejected.add("entry " + first + " (" + diagnosticText(key) + "): duplicated by entry " + (i + 1) + "; keep one definition");
                    }
                    throw new IllegalArgumentException("duplicate enchantment and rank; keep one definition");
                }
                if (!registry.registered(id)) throw new IllegalArgumentException("unknown enchantment; check its registry name");
                PackPolicy.Availability policy = registry.availability(id);
                if (policy != PackPolicy.Availability.ENABLED) throw new IllegalArgumentException(policy.diagnostic);
                int maximum = registry.maximum(id);
                if (maximum < 0) throw new IllegalArgumentException(PackPolicy.Availability.UNAVAILABLE.diagnostic);
                if (rank > maximum) throw new IllegalArgumentException("requested rank " + rank + " exceeds maximum " + maximum);
                JsonElement cost = entry.get("ingredients");
                if (cost == null || !cost.isJsonArray() || cost.getAsJsonArray().size() == 0) {
                    throw new IllegalArgumentException("ingredients must be a nonempty array");
                }
                List<RecipeCatalog.Ingredient> ingredients = new ArrayList<>();
                for (JsonElement value : cost.getAsJsonArray()) ingredients.add(ingredient(object(value, "ingredient"), registry));
                recipes.put(key, new RecipeCatalog.Recipe(id, rank, ingredients, displayIcon(entry, registry)));
            } catch (IllegalArgumentException ex) {
                rejected.add(label + ": " + ex.getMessage());
            }
        }
        return new RecipeCatalog(recipes, rejected, null);
    }

    private static ResourceLocation displayIcon(JsonObject recipe, Registry registry) {
        if (!recipe.has("icon")) return null;
        try {
            ResourceLocation icon = id(string(recipe, "icon"));
            return registry.item(icon) == null ? null : icon;
        } catch (IllegalArgumentException invalidName) {
            return null;
        }
    }

    private static RecipeCatalog.Ingredient ingredient(JsonObject obj, Registry registry) {
        int count = integer(obj, "count", 1);
        if (obj.has("ore") == obj.has("item")) throw new IllegalArgumentException("specify exactly one of item or ore");
        if (obj.has("ore")) {
            String ore = string(obj, "ore");
            if (obj.has("meta")) throw new IllegalArgumentException("meta is only valid with item");
            int oreId = registry.ore(ore);
            if (oreId < 0) throw new IllegalArgumentException("no items registered for ore " + diagnosticText(ore));
            return new RecipeCatalog.Ingredient(ore, count, 0, null, oreId);
        }
        ResourceLocation id = id(string(obj, "item"));
        Item item = registry.item(id);
        if (item == null) throw new IllegalArgumentException("unknown item " + diagnosticText(id.toString()) + "; check its registry name");
        int meta = 0;
        if (obj.has("meta")) {
            JsonElement value = obj.get("meta");
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() && "*".equals(value.getAsString())) {
                meta = OreDictionary.WILDCARD_VALUE;
            } else {
                meta = integer(obj, "meta", 0);
                if (meta >= OreDictionary.WILDCARD_VALUE) throw new IllegalArgumentException("use a specific metadata value below 32767 or the wildcard string");
            }
        }
        return new RecipeCatalog.Ingredient(id.toString(), count, meta, item, -1);
    }

    private static String string(JsonObject obj, String field) {
        JsonElement value = obj.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().trim().isEmpty()) throw new IllegalArgumentException("expected a nonempty string for " + field);
        return value.getAsString();
    }

    private static int integer(JsonObject obj, String field, int min) {
        JsonElement value = obj.get(field);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            try {
                int n = value.getAsBigDecimal().intValueExact();
                if (n >= min) return n;
            } catch (ArithmeticException | NumberFormatException invalid) {
                // Report the same field-specific error for fractions and overflow.
            }
        }
        throw new IllegalArgumentException(field + " must be a whole number >= " + min);
    }

    private static JsonObject object(JsonElement value, String label) {
        if (value == null || !value.isJsonObject()) throw new IllegalArgumentException(label + " must be an object");
        return value.getAsJsonObject();
    }

    private static ResourceLocation id(String text) {
        if (!text.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) throw new IllegalArgumentException("invalid registry name " + diagnosticText(text) + "; use namespace:path");
        return new ResourceLocation(text);
    }

    private static String diagnosticText(String value) {
        int limit = 120;
        String excerpt = value.length() > limit ? value.substring(0, limit) + "..." : value;
        return excerpt.replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}]", "?");
    }

    private CatalogLoader() {}
}
