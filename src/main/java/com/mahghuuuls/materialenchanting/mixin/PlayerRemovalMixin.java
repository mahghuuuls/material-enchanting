package com.mahghuuuls.materialenchanting.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.util.text.TextComponentTranslation;

@Mixin(PlayerInteractionManager.class)
public abstract class PlayerRemovalMixin {
    @WrapOperation(method="removeBlock(Lnet/minecraft/util/math/BlockPos;Z)Z", remap=false,
            at=@At(value="INVOKE", target="Lnet/minecraft/block/Block;removedByPlayer(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;Z)Z",remap=false))
    private boolean observeRemoval(Block block, IBlockState state, World world, BlockPos pos,
            EntityPlayer player, boolean harvest, Operation<Boolean> original) {
        TileEntity before = block == Blocks.ENCHANTING_TABLE ? world.getTileEntity(pos) : null;
        TableStock stock = TableStock.of(before);
        if (stock != null && stock.isLocked()) {
            player.sendStatusMessage(new TextComponentTranslation("materialenchanting.stock.unreadable"), false);
            return false;
        }
        boolean removed = original.call(block, state, world, pos, player, harvest);
        if (removed && stock != null && world.getTileEntity(pos) != before) stock.dropAt(world, pos);
        return removed;
    }
}
