package com.mahghuuuls.materialenchanting.container;

import com.mahghuuuls.materialenchanting.MaterialEnchantingMod;
import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

public class TableGui implements IGuiHandler {
    protected static final int TABLE = 0;

    public static void open(EntityPlayer player, TileEntity tile) {
        TableStock stock = TableStock.of(tile);
        if (stock == null || stock.isLocked()) {
            player.sendStatusMessage(new TextComponentTranslation("materialenchanting.stock.unreadable"), false);
            return;
        }
        BlockPos pos = tile.getPos();
        player.openGui(MaterialEnchantingMod.instance, TABLE, tile.getWorld(), pos.getX(), pos.getY(), pos.getZ());
    }
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(new BlockPos(x, y, z));
        TableStock stock = TableStock.of(tile);
        if (id != TABLE || stock == null || stock.isLocked()) return null;
        return new TableContainer(player, tile, stock);
    }

    public void receiveRecipeView(int window, net.minecraft.nbt.NBTTagCompound data) {}

    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return null;
    }
}
