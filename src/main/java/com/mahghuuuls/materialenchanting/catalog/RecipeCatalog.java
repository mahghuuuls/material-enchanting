package com.mahghuuuls.materialenchanting.catalog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;

/** One server catalog load. A valid empty catalog and an unreadable catalog have different outcomes. */
public final class RecipeCatalog {
    public static final class Ingredient {
        public final String selector;
        public final int count;
        public final int metadata;
        private final Item item;
        private final int oreId;

        Ingredient(String selector, int count, int metadata, Item item, int oreId) {
            this.selector = selector;
            this.count = count;
            this.metadata = metadata;
            this.item = item;
            this.oreId = oreId;
        }

        public boolean isOre() {
            return oreId >= 0;
        }

        public boolean matchesType(ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (isOre()) {
                for (int id : OreDictionary.getOreIDs(stack)) {
                    if (id == oreId) return true;
                }
                return false;
            }
            return stack.getItem() == item
                    && (metadata == OreDictionary.WILDCARD_VALUE || stack.getMetadata() == metadata);
        }
    }

    public static final class Recipe {
        public final ResourceLocation enchantment;
        public final int rank;
        public final List<Ingredient> ingredients;

        /** Optional display item; null selects the built-in spark. */
        public final ResourceLocation icon;

        public static Recipe applied(ResourceLocation enchantment, int rank) {
            return new Recipe(enchantment, rank, Collections.emptyList(), null);
        }

        Recipe(ResourceLocation enchantment, int rank, List<Ingredient> ingredients, ResourceLocation icon) {
            this.icon = icon;
            this.enchantment = enchantment;
            this.rank = rank;
            this.ingredients = Collections.unmodifiableList(new ArrayList<>(ingredients));
        }
    }

    private final Map<String, Recipe> recipes;
    public final List<String> rejected;
    public final String fileError;

    RecipeCatalog(Map<String, Recipe> recipes, List<String> rejected, String fileError) {
        this.recipes = Collections.unmodifiableMap(new LinkedHashMap<>(recipes));
        this.rejected = Collections.unmodifiableList(new ArrayList<>(rejected));
        this.fileError = fileError;
    }

    public Iterable<Recipe> entries() {
        return recipes.values();
    }

    public int size() {
        return recipes.size();
    }

    public Recipe find(ResourceLocation enchantment, int rank) {
        return recipes.get(enchantment + "#" + rank);
    }
}
