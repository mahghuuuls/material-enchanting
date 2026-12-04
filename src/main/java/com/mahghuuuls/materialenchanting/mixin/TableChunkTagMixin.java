package com.mahghuuuls.materialenchanting.mixin;

import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TileEntityEnchantmentTable.class)
public abstract class TableChunkTagMixin extends TileEntity {
    private static final String DISPLAY = "materialenchanting:display";

    @Override public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.getUpdateTag();
        // Container synchronization sends stock to viewers. Preserve other mods' chunk data.
        tag.getCompoundTag("ForgeCaps").removeTag(TableStock.KEY.toString());
        tag.setTag(DISPLAY, TableStock.of(this).displayTag());
        return tag;
    }

    @Override public void handleUpdateTag(NBTTagCompound tag) {
        super.handleUpdateTag(tag);
        TableStock.of(this).readDisplayTag(tag.getCompoundTag(DISPLAY));
    }

    @Override public net.minecraft.network.play.server.SPacketUpdateTileEntity getUpdatePacket() {
        NBTTagCompound update = new NBTTagCompound();
        update.setTag(DISPLAY, TableStock.of(this).displayTag());
        return new net.minecraft.network.play.server.SPacketUpdateTileEntity(getPos(), 0, update);
    }

    @Override public void onDataPacket(net.minecraft.network.NetworkManager network,
            net.minecraft.network.play.server.SPacketUpdateTileEntity packet) {
        NBTTagCompound update = packet.getNbtCompound();
        if (update.hasKey(DISPLAY)) TableStock.of(this).readDisplayTag(update.getCompoundTag(DISPLAY));
        else super.onDataPacket(network, packet);
    }
}
