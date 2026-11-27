package com.mahghuuuls.materialenchanting.client;

import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BookSearchTest {
    @Test void findsLastSlotBySecondEnchantment() {
        Bootstrap.register();
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantedBook.addEnchantment(book, new EnchantmentData(Enchantments.UNBREAKING, 3));
        ItemEnchantedBook.addEnchantment(book, new EnchantmentData(Enchantments.MENDING, 1));
        int[] matches = BookSearch.matchingSlots(216, slot ->
                BookSearch.matches(slot == 215 ? book : ItemStack.EMPTY, "mending"));
        assertArrayEquals(new int[]{215}, matches);
        assertFalse(BookSearch.matches(book, "sharpness"));
        assertTrue(BookSearch.matches(ItemStack.EMPTY, ""));
    }
}
