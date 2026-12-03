package com.mahghuuuls.materialenchanting.container;

import com.mahghuuuls.materialenchanting.MaterialEnchantingMod;
import java.util.Map;
import net.minecraft.enchantment.*;
import net.minecraft.init.Items;
import net.minecraft.item.*;
import net.minecraft.nbt.*;

final class GearEdit {
    static Map<Enchantment,Integer> applied(ItemStack gear) {
        Map<Enchantment,Integer> applied = new java.util.LinkedHashMap<>();
        NBTTagList list = gear.getItem() instanceof ItemEnchantedBook
                ? ItemEnchantedBook.getEnchantments(gear) : gear.getEnchantmentTagList();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            applied.put(Enchantment.getEnchantmentByID(tag.getShort("id")), (int) tag.getShort("lvl"));
        }
        return applied;
    }

    static String reason(ItemStack gear, Enchantment enchant, int rank, boolean remove) {
        if (gear.isEmpty()) return "insert";
        if (gear.getCount() != 1) return "single_item";
        Map<Enchantment,Integer> applied = applied(gear);
        int current = applied.getOrDefault(enchant, 0);
        if (remove) {
            if (current != rank) return "stale";
            return enchant.isCurse() && !MaterialEnchantingMod.instance.allowCurseRemoval() ? "curse_locked" : "";
        }
        String rankReason = rankReason(enchant, rank);
        if (!rankReason.isEmpty()) return rankReason;
        if (current >= rank) return "applied";
        if (!applicable(gear, enchant, applied)) return "ineligible";
        return PackPolicy.capReason(gear, current > 0);
    }

    static String rankReason(Enchantment enchant, int rank) {
        PackPolicy.Availability policy = PackPolicy.availability(enchant);
        if (policy == PackPolicy.Availability.UNAVAILABLE) return "policy_error";
        if (policy == PackPolicy.Availability.DISABLED) return "ineligible";
        int maximum = PackPolicy.maximum(enchant);
        if (maximum < 0) return "policy_error";
        if (rank > maximum || rank > Short.MAX_VALUE) return "ineligible";
        return "";
    }

    static final class Edit {
        final ItemStack stack;
        final String reason;

        Edit(ItemStack stack, String reason) {
            this.stack = stack;
            this.reason = reason;
        }
    }

    static Edit evaluate(ItemStack gear, Enchantment enchant, int rank, boolean remove) {
        String reason = reason(gear, enchant, rank, remove);
        if (!reason.isEmpty()) return new Edit(ItemStack.EMPTY, reason);
        ItemStack result = output(gear, enchant, rank, remove);
        if (result.isEmpty()) return new Edit(result, "ineligible");
        return new Edit(result, remove ? "" : PackPolicy.capReason(result, true));
    }

    static boolean applicable(ItemStack gear, Enchantment enchant, Map<Enchantment,Integer> applied) {
        boolean book = gear.getItem() == Items.BOOK || gear.getItem() instanceof ItemEnchantedBook;
        if (book ? !enchant.isAllowedOnBooks() : !enchant.canApply(gear)) return false;
        for (Enchantment other : applied.keySet())
            if (other == null || (other != enchant && !enchant.isCompatibleWith(other))) return false;
        return true;
    }

    /** Edit only the selected raw entry; preserve other tags including unknown enchantments. */
    static ItemStack output(ItemStack input, Enchantment enchant, int rank, boolean remove) {
        ItemStack result = input.copy();
        if (!remove && input.getItem() == Items.BOOK) result = convert(input, Items.ENCHANTED_BOOK);
        String key = result.getItem() instanceof ItemEnchantedBook ? "StoredEnchantments" : "ench";
        NBTTagCompound tag = result.getTagCompound();
        if (tag == null) { tag = new NBTTagCompound(); result.setTagCompound(tag); }
        if (tag.hasKey(key) && !(tag.getTag(key) instanceof NBTTagList)) return ItemStack.EMPTY;
        NBTTagList list = tag.getTagList(key, 10);
        if (tag.hasKey(key) && list != tag.getTag(key)) return ItemStack.EMPTY;
        int id = Enchantment.getEnchantmentID(enchant);
        boolean found = false;
        for (int i = list.tagCount() - 1; i >= 0; i--) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            if (entry.getShort("id") != id) continue;
            if (found) return ItemStack.EMPTY;
            found = true;
            if (remove) list.removeTag(i);
            else entry.setShort("lvl", (short) rank);
        }
        if (!found) {
            if (remove) return ItemStack.EMPTY;
            NBTTagCompound entry = new NBTTagCompound();
            entry.setShort("id", (short) id);
            entry.setShort("lvl", (short) rank);
            list.appendTag(entry);
        }
        if (list.tagCount() > 0) tag.setTag(key, list);
        else {
            tag.removeTag(key);
            if (tag.isEmpty()) result.setTagCompound(null);
            if (result.getItem() instanceof ItemEnchantedBook) result = convert(result, Items.BOOK);
        }
        return result;
    }

    private static ItemStack convert(ItemStack stack, Item item) {
        NBTTagCompound serialized = stack.writeToNBT(new NBTTagCompound());
        serialized.setString("id", item.getRegistryName().toString());
        return new ItemStack(serialized);
    }

    private GearEdit() {}
}
