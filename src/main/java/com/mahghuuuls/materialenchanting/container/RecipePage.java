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

    static final class BookOffer {
        final int slot;
        final ItemStack original;
        BookOffer(int slot, ItemStack original) { this.slot = slot; this.original = original.copy(); }
    }
    private final Map<RecipeCatalog.Recipe,BookOffer> books = new HashMap<>();
    private final Set<RecipeCatalog.Recipe> materials = new HashSet<>();
    BookOffer book(RecipeCatalog.Recipe recipe) { return books.get(recipe); }

    boolean hasMaterials(RecipeCatalog.Recipe recipe) { return materials.contains(recipe); }

    private String unavailable = "";
    private final Set<RecipeCatalog.Recipe> retained = new HashSet<>();

    private boolean eligibleTarget(ItemStack gear, Enchantment enchant, int rank) {
        String reason = gear.isEmpty() ? GearEdit.rankReason(enchant, rank) : GearEdit.evaluate(gear, enchant, rank, false).reason;
        if ("cap".equals(reason) || "policy_error".equals(reason)) unavailable = reason;
        return reason.isEmpty();
    }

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

    void filter(RecipeCatalog catalog, ItemStack gear, int view, BitSet matches, IInventory stock, IInventory archive, boolean preserve) {
        Map<net.minecraft.util.ResourceLocation,RecipeCatalog.Recipe> previous = new HashMap<>();
        if (preserve) for (RecipeCatalog.Recipe recipe : entries) previous.put(recipe.enchantment, recipe);
        Map<RecipeCatalog.Recipe,BookOffer> oldBooks = new HashMap<>(books);
        Set<RecipeCatalog.Recipe> oldMaterials = new HashSet<>(materials);
        int previousPage = page;
        unavailable = "";
        retained.clear();
        entries.clear();
        levels.clear();
        books.clear();
        materials.clear();
        page = 0;
        Map<Enchantment,Integer> applied = GearEdit.applied(gear);
        if (view == TableContainer.DISENCHANT) {
            for (Map.Entry<Enchantment,Integer> entry : applied.entrySet()) {
                Enchantment enchant = entry.getKey();
                if (enchant == null || (matches != null && !matches.get(Enchantment.getEnchantmentID(enchant)))) continue;
                RecipeCatalog.Recipe recipe = catalog.find(enchant.getRegistryName(), entry.getValue());
                entries.add(recipe == null ? RecipeCatalog.Recipe.applied(enchant.getRegistryName(), entry.getValue()) : recipe);
            }
            return;
        }
        boolean apply = view == TableContainer.WORKSTATION;
        Set<RecipeCatalog.Recipe> candidates = new LinkedHashSet<>();
        for (RecipeCatalog.Recipe recipe : catalog.entries()) {
            Enchantment enchant = Enchantment.getEnchantmentByLocation(recipe.enchantment.toString());
            if (matches != null && !matches.get(Enchantment.getEnchantmentID(enchant))) continue;
            if (apply && IngredientAllocation.debit(recipe.ingredients, stock) == null) continue;
            if (!eligibleTarget(gear, enchant, recipe.rank)) continue;
            materials.add(recipe);
            candidates.add(recipe);
        }
        if (apply && catalog.fileError == null) {
            Map<String,RecipeCatalog.Recipe> bookOnly = new HashMap<>();
            for (int slot = 0; slot < archive.getSizeInventory(); slot++) {
                ItemStack book = archive.getStackInSlot(slot);
                if (!(book.getItem() instanceof ItemEnchantedBook) || book.getCount() != 1) continue;
                for (Map.Entry<Enchantment,Integer> stored : GearEdit.applied(book).entrySet()) {
                    Enchantment enchant = stored.getKey();
                    int rank = stored.getValue();
                    if (enchant == null || rank <= 0 || (matches != null && !matches.get(Enchantment.getEnchantmentID(enchant)))) continue;
                    if (!GearEdit.reason(book, enchant, rank, true).isEmpty() || !eligibleTarget(gear, enchant, rank)) continue;
                    RecipeCatalog.Recipe recipe = catalog.find(enchant.getRegistryName(), rank);
                    if (recipe == null) recipe = bookOnly.computeIfAbsent(enchant.getRegistryName() + "#" + rank,
                            k -> RecipeCatalog.Recipe.applied(enchant.getRegistryName(), rank));
                    if (books.containsKey(recipe) || GearEdit.output(book, enchant, rank, true).isEmpty()) continue;
                    books.put(recipe, new BookOffer(slot, book));
                    candidates.add(recipe);
                }
            }
        }
        for (RecipeCatalog.Recipe recipe : candidates)
            levels.computeIfAbsent(recipe.enchantment, key -> new ArrayList<>()).add(recipe);
        for (List<RecipeCatalog.Recipe> choices : levels.values()) {
            choices.sort(Comparator.comparingInt(r -> r.rank));
            RecipeCatalog.Recipe first = choices.get(0);
            RecipeCatalog.Recipe old = previous.get(first.enchantment);
            RecipeCatalog.Recipe selected = first;
            for (RecipeCatalog.Recipe candidate : choices) {
                if (old == null || candidate.rank != old.rank) continue;
                selected = candidate;
                BookOffer before = oldBooks.get(old), after = books.get(candidate);
                boolean sameBook = before == null ? after == null : after != null && before.slot == after.slot
                        && ItemStack.areItemStacksEqual(before.original, after.original);
                if (sameBook && oldMaterials.contains(old) == materials.contains(candidate)) retained.add(candidate);
                break;
            }
            entries.add(selected);
        }
        if (preserve) page = Math.min(previousPage, pages() - 1);
    }

    private int pages() { return Math.max(1, (entries.size() + ROWS - 1) / ROWS); }

    boolean move(int direction) {
        int next = Math.max(0, Math.min(page + direction, pages() - 1));
        if (next == page) return false;
        page = next;
        return true;
    }

    void send(EntityPlayerMP player, int window, RecipeCatalog catalog, IInventory stock, ItemStack gear, long ticket, long epoch, int view, boolean searching) {
        boolean removal = view == TableContainer.DISENCHANT;
        NBTTagCompound header = new NBTTagCompound();
        header.setLong("ticket", ticket);
        header.setLong("epoch", epoch);
        header.setBoolean("removal", removal);
        header.setInteger("page", page);
        header.setInteger("pages", pages());
        String empty = removal ? "no_applied" : "no_recipes";
        if (!removal && catalog.fileError != null) empty = "catalog_error";
        else if (!removal && !unavailable.isEmpty()) empty = unavailable;
        else if (searching && view == TableContainer.WORKSTATION) empty = "no_matching_enchants";
        else if (!removal && catalog.size() == 0 && books.isEmpty()) empty = "catalog_empty";
        else if (searching) empty = "no_matching_enchants";
        else if (view == TableContainer.WORKSTATION) empty = "no_funded";
        header.setString("empty", empty);
        header.setString("status", "cap".equals(unavailable) ? "cap_filtered" : unavailable);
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
            row.setBoolean("retained", retained.contains(recipe));
            if (!removal) {
                List<RecipeCatalog.Recipe> choices = levels.get(recipe.enchantment);
                int selected = choices.indexOf(recipe);
                row.setBoolean("lower", selected > 0);
                row.setBoolean("higher", selected + 1 < choices.size());
            }
            boolean material = materials.contains(recipe);
            row.setBoolean("material", material);
            row.setBoolean("book", books.containsKey(recipe));
            row.setInteger("lines", material ? recipe.ingredients.size() : 0);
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
            if (!materials.contains(recipe)) continue;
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



