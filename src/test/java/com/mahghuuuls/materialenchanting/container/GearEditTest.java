package com.mahghuuuls.materialenchanting.container;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GearEditTest {
    @Test void plainBookRoundTripStacksWithOrdinaryBooks() {
        Bootstrap.register();
        ItemStack plain = new ItemStack(Items.BOOK);
        ItemStack enchanted = GearEdit.output(plain, Enchantments.MENDING, 1, false);
        assertEquals(Items.ENCHANTED_BOOK, enchanted.getItem());
        ItemStack restored = GearEdit.output(enchanted, Enchantments.MENDING, 1, true);
        assertTrue(ItemStack.areItemStacksEqual(plain, restored));
    }

    @Test void changingOneEnchantmentKeepsUnrelatedRawEntriesAndTags() {
        Bootstrap.register();
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.setStackDisplayName("Miner");
        pick.setItemDamage(37);
        pick.addEnchantment(Enchantments.EFFICIENCY, 2);
        NBTTagCompound legacy = new NBTTagCompound();
        legacy.setShort("id", (short) 31000);
        legacy.setShort("lvl", (short) 4);
        legacy.setString("extra", "keep");
        pick.getEnchantmentTagList().appendTag(legacy);
        ItemStack result = GearEdit.output(pick, Enchantments.EFFICIENCY, 2, true);
        assertEquals(legacy, result.getEnchantmentTagList().getCompoundTagAt(0));
        assertEquals(1, result.getEnchantmentTagList().tagCount());
        assertEquals(37, result.getItemDamage());
        assertEquals("Miner", result.getDisplayName());
        assertEquals(2, pick.getEnchantmentTagList().tagCount());
    }
}
