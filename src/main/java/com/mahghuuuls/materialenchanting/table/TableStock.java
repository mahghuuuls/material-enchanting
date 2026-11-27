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
    public static final ResourceLocation KEY = new ResourceLocation(Tags.MOD_ID, "stock");
    @CapabilityInject(TableStock.class)
    private static Capability<TableStock> capability;
    private final TileEntity owner;
    private NBTBase unreadable;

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

    @Override public void markDirty() {
        super.markDirty();
        if (!isLocked() && owner != null && owner.hasWorld() && !owner.getWorld().isRemote && !owner.isInvalid()) owner.markDirty();
    }

    public boolean isLocked() {
        return unreadable != null;
    }

    public NBTBase serializeNBT() {
        if (isLocked()) return unreadable.copy();
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("Version", 1);
        NBTTagList entries = new NBTTagList();
        for (int slot = 0; slot < SIZE; slot++) {
            ItemStack stack = getStackInSlot(slot);
            if (!stack.isEmpty()) {
                NBTTagCompound entry = stack.writeToNBT(new NBTTagCompound());
                entry.setInteger("Slot", slot);
                entries.appendTag(entry);
            }
        }
        data.setTag("Items", entries);
        return data;
    }

    public void deserializeNBT(NBTBase raw) {
        // Keep the entire payload until every occupied slot has been decoded.
        unreadable = raw.copy();
        if (!(raw instanceof NBTTagCompound)) return;
        NBTTagCompound data = (NBTTagCompound) raw;
        if (!data.hasKey("Version", NBT.TAG_INT) || data.getInteger("Version") != 1 || !data.hasKey("Items", NBT.TAG_LIST)) return;
        NBTTagList entries = (NBTTagList) data.getTag("Items");
        if (entries.tagCount() > SIZE || (entries.tagCount() > 0 && entries.getTagType() != NBT.TAG_COMPOUND)) return;
        ItemStack[] decoded = new ItemStack[SIZE];
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            int slot = entry.getInteger("Slot");
            if (!entry.hasKey("Slot", NBT.TAG_INT) || slot < 0 || slot >= SIZE || decoded[slot] != null
                    || !entry.hasKey("id", NBT.TAG_STRING) || !entry.hasKey("Damage", NBT.TAG_SHORT)
                    || !entry.hasKey("Count", NBT.TAG_BYTE)
                    || (entry.hasKey("tag") && !entry.hasKey("tag", NBT.TAG_COMPOUND))
                    || (entry.hasKey("ForgeCaps") && !entry.hasKey("ForgeCaps", NBT.TAG_COMPOUND))) return;
            ItemStack stack;
            NBTTagCompound restored;
            try {
                stack = new ItemStack(entry.copy());
                restored = stack.writeToNBT(new NBTTagCompound());
            } catch (RuntimeException invalidStack) {
                return;
            }
            if (stack.isEmpty() || stack.getCount() > getInventoryStackLimit()) return;
            // Some Forge readers silently discard data (for example, an absent item capability).
            // Allow new defaults, but preserve every saved field before accepting the decoded stack.
            NBTTagCompound required = entry.copy();
            required.removeTag("Slot");
            if (!net.minecraft.nbt.NBTUtil.areNBTEquals(required, restored, false)) return;
            decoded[slot] = stack;
        }
        for (int i = 0; i < SIZE; i++) setInventorySlotContents(i, decoded[i] == null ? ItemStack.EMPTY : decoded[i]);
        unreadable = null;
    }

    public void dropAt(World world, BlockPos pos) {
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = removeStackFromSlot(i);
            if (!stack.isEmpty()) InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), stack);
        }
    }
}
