package com.mahghuuuls.materialenchanting.table;

import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TableStockTest {
    @Test void upgradesOldStockAndRoundTripsTheLastArchiveSlot() {
        Bootstrap.register();
        TableStock original = new TableStock(null);
        original.setInventorySlotContents(53, new ItemStack(Blocks.WOOL, 3, 14));
        NBTTagCompound old = (NBTTagCompound) original.serializeNBT();
        old.setInteger("Version", 1);
        old.removeTag("Books");
        TableStock stock = new TableStock(null);
        stock.deserializeNBT(old);
        assertFalse(stock.isLocked());
        assertEquals(54, stock.getSizeInventory());
        assertEquals(216, stock.books().getSizeInventory());
        assertTrue(stock.books().isEmpty());
        ItemStack book = new ItemStack(net.minecraft.init.Items.ENCHANTED_BOOK);
        book.setStackDisplayName("Sentinel");
        assertTrue(stock.books().isItemValidForSlot(215, book));
        assertFalse(stock.books().isItemValidForSlot(215, new ItemStack(net.minecraft.init.Items.BOOK)));
        stock.books().setInventorySlotContents(215, book);
        NBTTagCompound saved = (NBTTagCompound) stock.serializeNBT();
        TableStock loaded = new TableStock(null);
        loaded.deserializeNBT(saved);
        assertFalse(loaded.isLocked());
        assertTrue(ItemStack.areItemStacksEqual(book, loaded.books().getStackInSlot(215)));
        assertTrue(ItemStack.areItemStacksEqual(original.getStackInSlot(53), loaded.getStackInSlot(53)));
        saved.getTagList("Books", 10).getCompoundTagAt(0).setString("id", "minecraft:book");
        loaded.deserializeNBT(saved);
        assertTrue(loaded.isLocked());
        assertEquals(saved, loaded.serializeNBT());
    }

    @Test void preservesFullStacksAndRejectsMalformedSlotListsAtomically() {
        Bootstrap.register();
        TableStock stock = new TableStock(null);
        ItemStack named = new ItemStack(Blocks.WOOL, 17, 14);
        named.setStackDisplayName("Sentinel");
        stock.setInventorySlotContents(53, named);
        NBTTagCompound valid = (NBTTagCompound)stock.serializeNBT();
        TableStock decoded = new TableStock(null);
        decoded.deserializeNBT(valid);
        assertFalse(decoded.isLocked());
        assertTrue(ItemStack.areItemStacksEqual(named, decoded.getStackInSlot(53)));
        for (int slot : new int[]{-1, 53, 54}) {
            NBTTagCompound malformed = valid.copy();
            NBTTagList list = malformed.getTagList("Items", 10);
            NBTTagCompound duplicate = list.getCompoundTagAt(0).copy();
            duplicate.setInteger("Slot", slot);
            list.appendTag(duplicate);
            decoded.deserializeNBT(malformed);
            assertTrue(decoded.isLocked());
            assertEquals(malformed, decoded.serializeNBT());
        }
        NBTTagCompound loss = valid.copy();
        NBTTagCompound entry = loss.getTagList("Items", 10).getCompoundTagAt(0);
        entry.setShort("Damage", (short)-1);
        decoded.deserializeNBT(loss);
        assertTrue(decoded.isLocked());
        assertEquals(loss, decoded.serializeNBT());
        entry.setShort("Damage", (short)14);
        NBTTagCompound missingProvider = new NBTTagCompound();
        missingProvider.setString("missing:cap", "keep this");
        entry.setTag("ForgeCaps", missingProvider);
        decoded.deserializeNBT(loss);
        assertTrue(decoded.isLocked());
        assertEquals(loss, decoded.serializeNBT());
        NBTTagString opaque = new NBTTagString("unknown");
        decoded.deserializeNBT(opaque);
        assertEquals(opaque, decoded.serializeNBT());
    }
}
