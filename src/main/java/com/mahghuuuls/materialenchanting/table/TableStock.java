package com.mahghuuuls.materialenchanting.table;

import com.mahghuuuls.materialenchanting.Tags;
import javax.annotation.Nullable;

import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class TableStock extends InventoryBasic implements ICapabilitySerializable<NBTBase> {
    public static final int SIZE = 54;
    public static final int BOOK_SLOTS = 4 * SIZE;
    public static final ResourceLocation KEY = new ResourceLocation(Tags.MOD_ID, "stock");
    @CapabilityInject(TableStock.class)
    private static Capability<TableStock> capability;
    private final TileEntity owner;
    private NBTBase unreadable;
    private final InventoryBasic books = new InventoryBasic("materialenchanting.books", false, BOOK_SLOTS) {
        @Override public boolean isItemValidForSlot(int index, ItemStack stack) {
            return isArchiveBook(stack);
        }

        @Override public void markDirty() {
            TableStock.this.markDirty();
        }
    };

    private long equipmentRevision;
    private ItemStack displayStack = ItemStack.EMPTY;

    /** Client mirror for the world renderer, separate from the editable inventory. */
    public ItemStack displayStack() {
        return displayStack;
    }

    public NBTTagCompound displayTag() {
        NBTTagCompound tag = new NBTTagCompound();
        ItemStack stack = equipment.getStackInSlot(0);
        if (isLocked() || stack.isEmpty()) return tag;
        net.minecraft.item.Item item = stack.getItem();
        tag.setString("id", item.getRegistryName().toString());
        tag.setInteger("damage", stack.getMetadata());
        if (item.isDamageable() || item.getShareTag()) {
            NBTTagCompound shared = item.getNBTShareTag(stack);
            if (shared != null) tag.setTag("share", shared.copy());
        }
        return tag;
    }

    public void readDisplayTag(NBTTagCompound tag) {
        displayStack = ItemStack.EMPTY;
        if (!tag.hasKey("id", NBT.TAG_STRING)) return;
        net.minecraft.item.Item item = net.minecraft.item.Item.getByNameOrId(tag.getString("id"));
        if (item == null) return;
        ItemStack stack = new ItemStack(item, 1, tag.getInteger("damage"));
        item.readNBTShareTag(stack, tag.hasKey("share", NBT.TAG_COMPOUND) ? tag.getCompoundTag("share") : null);
        displayStack = stack;
    }

    private final InventoryBasic equipment = new InventoryBasic("materialenchanting.work", false, 1) {
        private ItemStack previousStack = ItemStack.EMPTY;
        private ItemStack previousContents = ItemStack.EMPTY;

        @Override public int getInventoryStackLimit() { return 1; }

        @Override public void markDirty() {
            ItemStack stack = getStackInSlot(0);
            // Slot clicks can signal dirty without moving anything. Identity detects equal replacements;
            // the copy detects edits made to the existing stack before the slot reports a change.
            if (stack == previousStack && ItemStack.areItemStacksEqual(stack, previousContents)) return;
            previousStack = stack;
            previousContents = stack.copy();
            equipmentRevision++;
            if (!isLocked() && owner != null && owner.hasWorld() && !owner.isInvalid() && !owner.getWorld().isRemote) {
                World world = owner.getWorld();
                BlockPos pos = owner.getPos();
                net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
                world.notifyBlockUpdate(pos, state, state, 2);
            }
            TableStock.this.markDirty();
        }

        @Override public ItemStack removeStackFromSlot(int slot) {
            ItemStack removed = super.removeStackFromSlot(slot);
            if (!removed.isEmpty()) markDirty();
            return removed;
        }

        @Override public void clear() {
            removeStackFromSlot(0);
        }
    };

    public InventoryBasic equipment() {
        return equipment;
    }

    public long equipmentRevision() {
        return equipmentRevision;
    }

    public InventoryBasic books() {
        return books;
    }

    public static boolean isArchiveBook(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof net.minecraft.item.ItemEnchantedBook;
    }

    TableStock(TileEntity owner) {
        super("materialenchanting.stock", false, SIZE);
        this.owner = owner;
    }

    public static void register() {
        CapabilityManager.INSTANCE.register(TableStock.class, new Capability.IStorage<TableStock>() {
            public NBTBase writeNBT(Capability<TableStock> cap, TableStock stock, EnumFacing face) {
                return stock.serializeNBT();
            }
            public void readNBT(Capability<TableStock> cap, TableStock stock, EnumFacing face, NBTBase data) {
                stock.deserializeNBT(data);
            }
        }, () -> new TableStock(null));
    }

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<TileEntity> event) {
        if (event.getObject() instanceof TileEntityEnchantmentTable)
            event.addCapability(KEY, new TableStock(event.getObject()));
    }

    public static TableStock of(@Nullable TileEntity tile) {
        return tile == null ? null : tile.getCapability(capability, null);
    }

    public boolean hasCapability(Capability<?> requested, @Nullable EnumFacing side) {
        return requested == capability;
    }

    public <T> T getCapability(Capability<T> requested, @Nullable EnumFacing side) {
        return requested == capability ? capability.cast(this) : null;
    }

    private boolean committing;

    public void commitBook(int slot, ItemStack remainder, ItemStack output) {
        committing = true;
        try {
            books.setInventorySlotContents(slot, remainder);
            equipment.setInventorySlotContents(0, output);
        } finally {
            committing = false;
            markDirty();
        }
    }

    /** Prepare all replacement stacks before publishing anything. Work-slot callbacks see the final stock. */
    public void commitPayment(int[] debit, ItemStack output) {
        ItemStack[] replacements = new ItemStack[debit.length];
        for (int i = 0; i < debit.length; i++) {
            if (debit[i] == 0) continue;
            ItemStack remaining = getStackInSlot(i).copy();
            remaining.shrink(debit[i]);
            replacements[i] = remaining.isEmpty() ? ItemStack.EMPTY : remaining;
        }
        committing = true;
        try {
            for (int i = 0; i < replacements.length; i++)
                if (replacements[i] != null) setInventorySlotContents(i, replacements[i]);
            equipment.setInventorySlotContents(0, output);
        } finally {
            committing = false;
            markDirty();
        }
    }

    @Override public void markDirty() {
        if (committing) return;
        super.markDirty();
        if (!isLocked() && owner != null && owner.hasWorld() && !owner.getWorld().isRemote && !owner.isInvalid()) owner.markDirty();
    }

    public boolean isLocked() {
        return unreadable != null;
    }

    public NBTBase serializeNBT() {
        if (isLocked()) return unreadable.copy();
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("Version", 3);
        data.setTag("Equipment", encode(equipment));
        data.setTag("Items", encode(this));
        data.setTag("Books", encode(books));
        return data;
    }

    private static NBTTagList encode(InventoryBasic inventory) {
        NBTTagList entries = new NBTTagList();
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                NBTTagCompound entry = stack.writeToNBT(new NBTTagCompound());
                entry.setInteger("Slot", slot);
                entries.appendTag(entry);
            }
        }
        return entries;
    }

    public void deserializeNBT(NBTBase raw) {
        // Keep the entire payload until every occupied slot has been decoded.
        unreadable = raw.copy();
        if (!(raw instanceof NBTTagCompound)) return;
        NBTTagCompound data = (NBTTagCompound) raw;
        int version = data.getInteger("Version");
        if (!data.hasKey("Version", NBT.TAG_INT) || (version < 1 || version > 3)) return;
        ItemStack[] items = decode(data, "Items", SIZE, false);
        ItemStack[] archive = version == 1 ? new ItemStack[BOOK_SLOTS] : decode(data, "Books", BOOK_SLOTS, true);
        ItemStack[] work = version < 3 ? new ItemStack[1] : decode(data, "Equipment", 1, false);
        if (work == null || (work[0] != null && work[0].getCount() != 1) || (version < 3 && data.hasKey("Equipment"))) return;
        if (items == null || archive == null || (version == 1 && data.hasKey("Books"))) return;
        restore(this, items);
        restore(books, archive);
        restore(equipment, work);
        unreadable = null;
    }

    private static void restore(InventoryBasic inventory, ItemStack[] stacks) {
        for (int i = 0; i < stacks.length; i++)
            inventory.setInventorySlotContents(i, stacks[i] == null ? ItemStack.EMPTY : stacks[i]);
    }

    private static ItemStack[] decode(NBTTagCompound data, String key, int size, boolean onlyBooks) {
        if (!data.hasKey(key, NBT.TAG_LIST)) return null;
        NBTTagList entries = (NBTTagList) data.getTag(key);
        if (entries.tagCount() > size || (entries.tagCount() > 0 && entries.getTagType() != NBT.TAG_COMPOUND)) return null;
        ItemStack[] decoded = new ItemStack[size];
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            int slot = entry.getInteger("Slot");
            if (!entry.hasKey("Slot", NBT.TAG_INT) || slot < 0 || slot >= size || decoded[slot] != null
                    || !entry.hasKey("id", NBT.TAG_STRING) || !entry.hasKey("Damage", NBT.TAG_SHORT)
                    || !entry.hasKey("Count", NBT.TAG_BYTE)
                    || (entry.hasKey("tag") && !entry.hasKey("tag", NBT.TAG_COMPOUND))
                    || (entry.hasKey("ForgeCaps") && !entry.hasKey("ForgeCaps", NBT.TAG_COMPOUND))) return null;
            ItemStack stack;
            NBTTagCompound restored;
            try {
                stack = new ItemStack(entry.copy());
                restored = stack.writeToNBT(new NBTTagCompound());
            } catch (RuntimeException invalidStack) {
                return null;
            }
            if (stack.isEmpty() || stack.getCount() > 64 || (onlyBooks && (!isArchiveBook(stack) || stack.getCount() > 1))) return null;
            // Some Forge readers silently discard data (for example, an absent item capability).
            // Allow new defaults, but preserve every saved field before accepting the decoded stack.
            NBTTagCompound required = entry.copy();
            required.removeTag("Slot");
            if (!net.minecraft.nbt.NBTUtil.areNBTEquals(required, restored, false)) return null;
            decoded[slot] = stack;
        }
        return decoded;
    }

    public void dropAt(World world, BlockPos pos) {
        dropEquipment(world, pos);
        dropInventory(this, world, pos);
        dropInventory(books, world, pos);
    }

    public void dropEquipment(World world, BlockPos pos) {
        dropInventory(equipment, world, pos);
    }

    private static void dropInventory(InventoryBasic inventory, World world, BlockPos pos) {
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack stack = inventory.removeStackFromSlot(i);
            if (!stack.isEmpty()) InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), stack);
        }
    }
}
