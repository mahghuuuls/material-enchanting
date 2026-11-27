package com.mahghuuuls.materialenchanting.catalog;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import net.minecraft.inventory.IInventory;

/** Assign physical units to ingredient lines. An augmenting path can move an earlier
 * ore match to a different slot to make room for a later, more specific line. */
public final class IngredientAllocation {
    public static int[] counts(List<RecipeCatalog.Ingredient> ingredients, IInventory stock) {
        return allocate(ingredients, stock, null);
    }

    /** Returns a complete slot debit, or null when the full price cannot be paid. */
    public static int[] debit(List<RecipeCatalog.Ingredient> ingredients, IInventory stock) {
        int[] debit = new int[stock.getSizeInventory()];
        int[] counts = allocate(ingredients, stock, debit);
        for (int i = 0; i < counts.length; i++)
            if (counts[i] != ingredients.get(i).count) return null;
        return debit;
    }

    private static int[] allocate(List<RecipeCatalog.Ingredient> ingredients, IInventory stock, int[] debit) {
        int lines = ingredients.size(), slots = stock.getSizeInventory();
        int[] counts = new int[lines], free = new int[slots];
        int[][] assigned = new int[lines][slots];
        boolean[][] matches = new boolean[lines][slots];
        for (int slot = 0; slot < slots; slot++) {
            free[slot] = stock.getStackInSlot(slot).getCount();
            for (int line = 0; line < lines; line++)
                matches[line][slot] = ingredients.get(line).matchesType(stock.getStackInSlot(slot));
        }
        for (int line = 0; line < lines; line++) {
            int required = ingredients.get(line).count;
            while (counts[line] < required) {
                int added = augment(line, required - counts[line], matches, free, assigned);
                if (added == 0) break;
                counts[line] += added;
            }
        }
        if (debit != null)
            for (int slot = 0; slot < slots; slot++) debit[slot] = stock.getStackInSlot(slot).getCount() - free[slot];
        return counts;
    }

    private static int augment(int start, int limit, boolean[][] matches, int[] free, int[][] assigned) {
        int[] viaSlot = new int[assigned.length], viaLine = new int[free.length];
        Arrays.fill(viaSlot, -1);
        Arrays.fill(viaLine, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            int line = queue.remove();
            for (int slot = 0; slot < free.length; slot++) {
                if (!matches[line][slot] || viaLine[slot] >= 0) continue;
                viaLine[slot] = line;
                if (free[slot] > 0) {
                    int amount = Math.min(limit, free[slot]);
                    for (int l = line; l != start; l = viaLine[viaSlot[l]])
                        amount = Math.min(amount, assigned[l][viaSlot[l]]);
                    free[slot] -= amount;
                    while (true) {
                        assigned[line][slot] += amount;
                        if (line == start) return amount;
                        slot = viaSlot[line];
                        assigned[line][slot] -= amount;
                        line = viaLine[slot];
                    }
                }
                for (int other = 0; other < start; other++) {
                    if (assigned[other][slot] > 0 && viaSlot[other] < 0) {
                        viaSlot[other] = slot;
                        queue.add(other);
                    }
                }
            }
        }
        return 0;
    }

    private IngredientAllocation() {}
}
