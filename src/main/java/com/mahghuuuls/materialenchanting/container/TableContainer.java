package com.mahghuuuls.materialenchanting.container;

import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;

public final class TableContainer extends Container {
    private final InventoryBasic work = new InventoryBasic("materialenchanting.work", false, 1);
    private final TileEntity tile;
    private final EntityPlayer owner;
    public static final int WORK = TableStock.SIZE;
    private static final int PLAYER = WORK + 1;

    public TableContainer(EntityPlayer owner, TileEntity tile, IInventory stock) {
        this.tile = tile;
        this.owner = owner;
        for (int i = 0; i < TableStock.SIZE; i++)
            addSlotToContainer(new Slot(stock, i, 8 + 18 * (i % 9), 18 + 18 * (i / 9)));
        addSlotToContainer(new Slot(work, 0, 186, 18));
        for (int i = 0; i < 27; i++)
            addSlotToContainer(new Slot(owner.inventory, 9 + i, 8 + 18 * (i % 9), 140 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(owner.inventory, i, 8 + 18 * i, 198));
    }

    public boolean canInteractWith(EntityPlayer player) {
        if (player != owner || tile.isInvalid() || player.world != tile.getWorld()) return false;
        BlockPos pos = tile.getPos();
        return player.world.getBlockState(pos).getBlock() == Blocks.ENCHANTING_TABLE
                && player.world.getTileEntity(pos) == tile
                && player.getDistanceSq(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5) <= 64
                && !TableStock.of(tile).isLocked();
    }

    @Override public ItemStack slotClick(int slot, int button, ClickType type, EntityPlayer player) {
        return canInteractWith(player) ? super.slotClick(slot, button, type, player) : ItemStack.EMPTY;
    }

    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (!canInteractWith(player) || index < 0 || index >= inventorySlots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        ItemStack stack = slot.getStack();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        boolean moved = index < PLAYER ? mergeItemStack(stack, PLAYER, inventorySlots.size(), true)
                : mergeItemStack(stack, 0, WORK, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.putStack(ItemStack.EMPTY);
        else slot.onSlotChanged();
        slot.onTake(player, stack);
        return before;
    }

    @Override public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        if (!player.world.isRemote) clearContainer(player, player.world, work);
    }
}
