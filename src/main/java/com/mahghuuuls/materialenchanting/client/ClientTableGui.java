package com.mahghuuuls.materialenchanting.client;

import com.mahghuuuls.materialenchanting.container.TableContainer;
import com.mahghuuuls.materialenchanting.container.TableGui;
import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class ClientTableGui extends TableGui {
    @Override public void receiveRecipeView(int window, net.minecraft.nbt.NBTTagCompound data) {
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.currentScreen instanceof StockScreen && client.player != null
                    && client.player.openContainer.windowId == window)
                ((StockScreen) client.currentScreen).receiveRecipeView(data);
        });
    }

    @Override public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(new BlockPos(x,y,z));
        if (id != TABLE || TableStock.of(tile) == null) return null;
        return new StockScreen(new TableContainer(player, tile, new InventoryBasic("materialenchanting.stock", false, TableStock.SIZE),
                new InventoryBasic("materialenchanting.books", false, TableStock.BOOK_SLOTS)));
    }
}
