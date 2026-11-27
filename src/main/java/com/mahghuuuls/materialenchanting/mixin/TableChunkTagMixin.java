package com.mahghuuuls.materialenchanting.mixin;

import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TileEntityEnchantmentTable.class)
public abstract class TableChunkTagMixin extends TileEntity {
    @Override public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.getUpdateTag();
        // Container synchronization sends stock to viewers. Preserve other mods' chunk data.
        tag.getCompoundTag("ForgeCaps").removeTag(TableStock.KEY.toString());
        return tag;
    }
}
