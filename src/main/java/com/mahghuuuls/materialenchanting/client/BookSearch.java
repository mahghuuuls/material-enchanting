package com.mahghuuuls.materialenchanting.client;

import java.util.Locale;
import java.util.function.IntPredicate;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

final class BookSearch {
    static int[] matchingSlots(int size, IntPredicate matches) {
        return java.util.stream.IntStream.range(0, size).filter(matches)
                .toArray();
    }

    static boolean matches(ItemStack stack, String query) {
        if (query.isEmpty()) return true;
        if (stack.isEmpty()) return false;
        NBTTagList tags = ItemEnchantedBook.getEnchantments(stack);
        for (int i = 0; i < tags.tagCount(); i++) {
            NBTTagCompound tag = tags.getCompoundTagAt(i);
            Enchantment enchant = Enchantment.getEnchantmentByID(tag.getShort("id"));
            if (enchant != null && enchant.getTranslatedName(tag.getShort("lvl")).toLowerCase(Locale.ROOT).contains(query))
                return true;
        }
        return false;
    }

    private BookSearch() {}
}
