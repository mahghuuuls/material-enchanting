package com.mahghuuuls.materialenchanting.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Explosion.class)
public abstract class ExplosionRemovalMixin {
    @WrapOperation(method = "doExplosionB", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/block/Block;onBlockExploded(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/Explosion;)V"))
    private void recoverEquipment(Block block, World world, BlockPos pos, Explosion explosion, Operation<Void> original) {
        TileEntity before = !world.isRemote && block == Blocks.ENCHANTING_TABLE ? world.getTileEntity(pos) : null;
        TableStock stock = TableStock.of(before);
        original.call(block, world, pos, explosion);
        if (stock != null && !stock.isLocked() && world.getTileEntity(pos) != before) stock.dropEquipment(world, pos);
    }
}
