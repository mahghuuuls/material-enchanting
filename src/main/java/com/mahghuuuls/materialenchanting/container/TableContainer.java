package com.mahghuuuls.materialenchanting.container;

import com.mahghuuuls.materialenchanting.table.TableStock;
import com.mahghuuuls.materialenchanting.MaterialEnchantingMod;
import com.mahghuuuls.materialenchanting.catalog.*;
import java.util.BitSet;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;

public final class TableContainer extends Container {
    private final InventoryBasic work = new InventoryBasic("materialenchanting.work", false, 1) {
        @Override public void markDirty() {
            ticket = 0;
            refilter = true;
            super.markDirty();
        }
    };
    private final TileEntity tile;
    private final EntityPlayer owner;
    public static final int WORK = TableStock.SIZE;
    private static final int PLAYER = WORK + 1;

    public static final int BOOK_START = PLAYER + 36;
    public static final int WORKSTATION = 0, ITEMS = 1, BOOKS = 2, DISENCHANT = 6, GUIDE = 10;
    private int view = WORKSTATION;

    private static class ViewSlot extends Slot {
        ViewSlot(IInventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }
        @Override public boolean isEnabled() {
            return xPos >= 0;
        }
    }

    public TableContainer(EntityPlayer owner, TileEntity tile, IInventory stock) {
        this(owner, tile, stock, TableStock.of(tile).books());
    }

    public TableContainer(EntityPlayer owner, TileEntity tile, IInventory stock, IInventory books) {
        this.tile = tile;
        this.owner = owner;
        for (int i = 0; i < TableStock.SIZE; i++)
            addSlotToContainer(new ViewSlot(stock, i, 8 + 18 * (i % 9), 18 + 18 * (i / 9)));
        addSlotToContainer(new ViewSlot(work, 0, 8, 18) {
            @Override public int getSlotStackLimit() { return 1; }
        });
        for (int i = 0; i < 27; i++)
            addSlotToContainer(new Slot(owner.inventory, 9 + i, 8 + 18 * (i % 9), 140 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(owner.inventory, i, 8 + 18 * i, 198));
        for (int i = 0; i < TableStock.BOOK_SLOTS; i++) {
            addSlotToContainer(new ViewSlot(books, i, -10000, -10000) {
                @Override public int getSlotStackLimit() { return 1; }
                @Override public boolean isItemValid(ItemStack stack) {
                    return TableStock.isArchiveBook(stack);
                }
            });
        }
    }

    public static final int REQUEST_RECIPES = 3, PREVIOUS_RECIPES = 4, NEXT_RECIPES = 5;
    private static final AtomicLong NEXT_TICKET = new AtomicLong();
    private long ticket, epoch;
    private ItemStack offeredGear = ItemStack.EMPTY;
    private BitSet matches;
    int searchRevision;
    private final RecipePage recipePage = new RecipePage();
    private boolean watchingRecipes, refilter = true, refresh = true;

    @Override public void detectAndSendChanges() {
        if (watchingRecipes) {
            refilter |= !ItemStack.areItemStacksEqual(getSlot(WORK).getStack(), inventoryItemStacks.get(WORK));
            boolean preserveSelection = !refilter;
            boolean stockChanged = false;
            for (int i = 0; !stockChanged && i < WORK; i++)
                stockChanged = !ItemStack.areItemStacksEqual(getSlot(i).getStack(), inventoryItemStacks.get(i));
            if (view == WORKSTATION && !getSlot(WORK).getStack().isEmpty()) {
                for (int i = BOOK_START; !stockChanged && i < inventorySlots.size(); i++)
                    stockChanged = !ItemStack.areItemStacksEqual(getSlot(i).getStack(), inventoryItemStacks.get(i));
                refilter |= stockChanged;
            }
            refresh |= stockChanged;
            if ((refilter || refresh) && showsRecipes() && canInteractWith(owner)) {
                com.mahghuuuls.materialenchanting.catalog.RecipeCatalog catalog =
                        com.mahghuuuls.materialenchanting.MaterialEnchantingMod.instance.getCatalog();
                ItemStack gear = view == GUIDE ? ItemStack.EMPTY : getSlot(WORK).getStack();
                if (refilter) {
                    recipePage.filter(catalog, gear, view == DISENCHANT, matches, getSlot(0).inventory, getSlot(BOOK_START).inventory, preserveSelection);
                    epoch++;
                }
                ticket = NEXT_TICKET.incrementAndGet();
                offeredGear = gear.copy();
                recipePage.send((net.minecraft.entity.player.EntityPlayerMP) owner, windowId, catalog, getSlot(0).inventory, gear, ticket, epoch, view == DISENCHANT, matches != null);
                refresh = false;
                refilter = false;
            }
        }
        super.detectAndSendChanges();
    }

    public boolean isEditing() { return view == WORKSTATION || view == DISENCHANT; }

    public boolean showsRecipes() { return isEditing() || view == GUIDE; }

    void filterRecipes(BitSet ids) {
        ticket = 0;
        matches = ids;
        refilter = true;
    }

    void changeRank(long expected, int row, int direction) {
        if ((view == WORKSTATION || view == GUIDE) && ticket != 0 && ticket == expected && recipePage.changeRank(row, direction)) {
            ticket = 0;
            refresh = true;
        }
        detectAndSendChanges();
    }

    void confirm(EntityPlayerMP player, long expected, int index) {
        confirm(player, expected, index, false);
    }

    void confirm(EntityPlayerMP player, long expected, int index, boolean useBook) {
        String reason = commit(expected, index, useBook);
        if (reason.isEmpty() && view == WORKSTATION) {
            player.world.playSound(null, tile.getPos(), SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE,
                SoundCategory.BLOCKS, 1.0F, 0.9F + player.world.rand.nextFloat() * 0.1F);
        }
        ticket = 0;
        refilter = true;
        String message = reason.isEmpty() ? (view == DISENCHANT ? "removed_ok" : "applied_ok") : reason;
        player.sendStatusMessage(new TextComponentTranslation("materialenchanting." + message), true);
        detectAndSendChanges();
    }

    private String commit(long expected, int index, boolean useBook) {
        ItemStack gear = work.getStackInSlot(0);
        if (expected == 0 || expected != ticket || !ItemStack.areItemStacksEqual(offeredGear, gear)) return "stale";
        RecipeCatalog.Recipe recipe = recipePage.row(index);
        if (recipe == null) return "stale";
        boolean remove = view == DISENCHANT;
        if (!isEditing() || (useBook && remove)) return "stale";
        if (!useBook && !remove && (!recipePage.hasMaterials(recipe)
                || MaterialEnchantingMod.instance.getCatalog().find(recipe.enchantment, recipe.rank) != recipe))
            return "stale";
        Enchantment enchant = Enchantment.getEnchantmentByLocation(recipe.enchantment.toString());
        GearEdit.Edit edit = GearEdit.evaluate(gear, enchant, recipe.rank, remove);
        if (!edit.reason.isEmpty()) return edit.reason;
        IInventory stock = getSlot(0).inventory;
        int[] debit = remove || useBook ? new int[0] : IngredientAllocation.debit(recipe.ingredients, stock);
        if (debit == null) return "shortfall";
        ItemStack output = edit.stack;
        if (useBook) {
            RecipePage.BookOffer offer = recipePage.book(recipe);
            if (offer == null || MaterialEnchantingMod.instance.getCatalog().fileError != null) return "stale";
            IInventory archive = getSlot(BOOK_START).inventory;
            ItemStack book = archive.getStackInSlot(offer.slot);
            if (!ItemStack.areItemStacksEqual(book, offer.original)) return "stale";
            String lock = GearEdit.reason(book, enchant, recipe.rank, true);
            if (!lock.isEmpty()) return lock;
            ItemStack remainder = GearEdit.output(book, enchant, recipe.rank, true);
            if (remainder.isEmpty()) return "stale";
            boolean plain = remainder.getItem() == net.minecraft.init.Items.BOOK;
            ticket = 0;
            TableStock.of(tile).commitBook(offer.slot, plain ? ItemStack.EMPTY : remainder,
                    () -> work.setInventorySlotContents(0, output));
            if (plain) owner.inventory.placeItemBackInInventory(owner.world, remainder);
            return "";
        }
        ticket = 0;
        if (remove) work.setInventorySlotContents(0, output);
        else TableStock.of(tile).commitPayment(debit, () -> work.setInventorySlotContents(0, output));
        return "";
    }

    public int view() { return view; }

    @Override public boolean enchantItem(EntityPlayer player, int requestedView) {
        if (!canInteractWith(player)) return false;
        if (requestedView >= REQUEST_RECIPES && requestedView <= NEXT_RECIPES) {
            if (!showsRecipes() || !(player instanceof net.minecraft.entity.player.EntityPlayerMP)) return false;
            if (requestedView == REQUEST_RECIPES) watchingRecipes = true;
            else if (watchingRecipes && recipePage.move(requestedView == NEXT_RECIPES ? 1 : -1)) { ticket = 0; epoch++; refresh = true; }
            return true;
        }
        if (requestedView < WORKSTATION || (requestedView > BOOKS && requestedView != DISENCHANT && requestedView != GUIDE)) return false;
        filterRecipes(null);
        view = requestedView;
        return true;
    }

    private boolean accessible(int index) {
        if (index < WORK) return view == ITEMS;
        if (index == WORK) return isEditing();
        return index < BOOK_START || view == BOOKS;
    }

    @Override public boolean canDragIntoSlot(Slot slot) {
        return accessible(slot.slotNumber) && super.canDragIntoSlot(slot);
    }

    @Override public boolean canMergeSlot(ItemStack stack, Slot slot) {
        return accessible(slot.slotNumber) && super.canMergeSlot(stack, slot);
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
        return canInteractWith(player) && (slot < 0 || accessible(slot)) ? super.slotClick(slot, button, type, player) : ItemStack.EMPTY;
    }

    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (!canInteractWith(player) || index < 0 || index >= inventorySlots.size() || !accessible(index)) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        ItemStack stack = slot.getStack();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        boolean moved;
        if (index < PLAYER || index >= BOOK_START) {
            moved = mergeItemStack(stack, PLAYER, BOOK_START, true);
        } else if (view == BOOKS) {
            moved = TableStock.isArchiveBook(stack) && mergeItemStack(stack, BOOK_START, inventorySlots.size(), false);
        } else if (view == ITEMS) {
            moved = mergeItemStack(stack, 0, WORK, false);
        } else if (isEditing()) {
            moved = !getSlot(WORK).getHasStack() && mergeItemStack(stack, WORK, WORK + 1, false);
        } else return ItemStack.EMPTY;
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
