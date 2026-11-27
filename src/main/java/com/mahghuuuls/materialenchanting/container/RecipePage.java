package com.mahghuuuls.materialenchanting.container;

import java.util.*;
import com.mahghuuuls.materialenchanting.catalog.*;
import net.minecraft.enchantment.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.*;
import net.minecraft.nbt.*;



final class RecipePage {
    static final int ROWS = 5;
    private final List<RecipeCatalog.Recipe> entries = new ArrayList<>();
    private int page;
    private final Map<net.minecraft.util.ResourceLocation,List<RecipeCatalog.Recipe>> levels = new LinkedHashMap<>();

    boolean changeRank(int index, int direction) {
        RecipeCatalog.Recipe current = row(index);
        if (current == null) return false;
        List<RecipeCatalog.Recipe> choices = levels.get(current.enchantment);
        if (choices == null) return false;
        int target = choices.indexOf(current) + direction;
        if (target < 0 || target >= choices.size()) return false;
        entries.set(page * ROWS + index, choices.get(target));
        return true;
    }

    RecipeCatalog.Recipe row(int index) {
        int i = page * ROWS + index;
        return index >= 0 && index < ROWS && i < entries.size() ? entries.get(i) : null;
    }

    void filter(RecipeCatalog catalog, ItemStack gear, boolean removal, BitSet matches) {
        entries.clear();
        levels.clear();
        page = 0;
        Map<Enchantment,Integer> applied = GearEdit.applied(gear);
        if (removal) {
            for (Map.Entry<Enchantment,Integer> entry : applied.entrySet()) {
                Enchantment enchant = entry.getKey();
                if (enchant == null || (matches != null && !matches.get(Enchantment.getEnchantmentID(enchant)))) continue;
                RecipeCatalog.Recipe recipe = catalog.find(enchant.getRegistryName(), entry.getValue());
                entries.add(recipe == null ? RecipeCatalog.Recipe.applied(enchant.getRegistryName(), entry.getValue()) : recipe);
            }
            return;
        }
        for (RecipeCatalog.Recipe recipe : catalog.entries()) {
            Enchantment enchant = Enchantment.getEnchantmentByLocation(recipe.enchantment.toString());
            if (PackPolicy.availability(enchant) != PackPolicy.Availability.ENABLED || (matches != null && !matches.get(Enchantment.getEnchantmentID(enchant)))) continue;
            int current = applied.getOrDefault(enchant, 0);
            if (current > recipe.rank) continue;
            if (!gear.isEmpty() && current != recipe.rank && !GearEdit.applicable(gear, enchant, applied)) continue;
            levels.computeIfAbsent(recipe.enchantment, key -> new ArrayList<>()).add(recipe);
        }
        for (List<RecipeCatalog.Recipe> choices : levels.values()) {
            choices.sort(Comparator.comparingInt(r -> r.rank));
            RecipeCatalog.Recipe first = choices.get(0);
            Enchantment enchant = Enchantment.getEnchantmentByLocation(first.enchantment.toString());
            entries.add(choices.size() > 1 && applied.getOrDefault(enchant, 0) == first.rank ? choices.get(1) : first);
        }
    }

    private int pages() { return Math.max(1, (entries.size() + ROWS - 1) / ROWS); }

    boolean move(int direction) {
        int next = Math.max(0, Math.min(page + direction, pages() - 1));
        if (next == page) return false;
        page = next;
        return true;
    }

    void send(EntityPlayerMP player, int window, RecipeCatalog catalog, IInventory stock, ItemStack gear, long ticket, long epoch, boolean removal, boolean searching) {
        NBTTagCompound header = new NBTTagCompound();
        header.setLong("ticket", ticket);
        header.setLong("epoch", epoch);
        header.setBoolean("removal", removal);
        header.setInteger("page", page);
        header.setInteger("pages", pages());
        String empty = removal ? "no_applied" : "no_recipes";
        if (!removal && catalog.fileError != null) empty = "catalog_error";
        else if (!removal && catalog.size() == 0) empty = "catalog_empty";
        else if (searching) empty = "no_matching_enchants";
        header.setString("empty", empty);
        NBTTagList rows = new NBTTagList();
        int start = page * ROWS;
        int end = Math.min(entries.size(), start + ROWS);
        Map<Enchantment,Integer> applied = GearEdit.applied(gear);
        for (int i = start; i < end; i++) {
            RecipeCatalog.Recipe recipe = entries.get(i);
            Enchantment enchant = Enchantment.getEnchantmentByLocation(recipe.enchantment.toString());
            NBTTagCompound row = new NBTTagCompound();
            row.setInteger("enchant", Enchantment.getEnchantmentID(enchant));
            row.setInteger("rank", recipe.rank);
            if (!removal) {
                List<RecipeCatalog.Recipe> choices = levels.get(recipe.enchantment);
                int selected = choices.indexOf(recipe);
                row.setBoolean("lower", selected > 0);
                row.setBoolean("higher", selected + 1 < choices.size());
            }
            row.setInteger("lines", removal ? 0 : recipe.ingredients.size());
            row.setString("reason", GearEdit.reason(gear, enchant, recipe.rank, removal));
            row.setBoolean("applied", applied.getOrDefault(enchant, 0) == recipe.rank);
            if (recipe.icon != null) row.setString("icon", recipe.icon.toString());
            rows.appendTag(row);
        }
        header.setTag("rows", rows);
        RecipeViewMessage.send(player, window, header);
        if (removal) return;
        for (int i = start; i < end; i++) {
            RecipeCatalog.Recipe recipe = entries.get(i);
            int[] counts = IngredientAllocation.counts(recipe.ingredients, stock);
            for (int offset = 0; offset < counts.length; offset += 8) {
                NBTTagList costs = new NBTTagList();
                for (int n = offset; n < Math.min(offset + 8, counts.length); n++) {
                    RecipeCatalog.Ingredient ingredient = recipe.ingredients.get(n);
                    NBTTagCompound line = new NBTTagCompound();
                    line.setString("selector", ingredient.selector);
                    line.setBoolean("ore", ingredient.isOre());
                    line.setInteger("meta", ingredient.metadata);
                    line.setInteger("have", counts[n]);
                    line.setInteger("need", ingredient.count);
                    costs.appendTag(line);
                }
                NBTTagCompound part = new NBTTagCompound();
                part.setInteger("row", i - start);
                part.setTag("costs", costs);
                RecipeViewMessage.send(player, window, part);
            }
        }
    }
}



