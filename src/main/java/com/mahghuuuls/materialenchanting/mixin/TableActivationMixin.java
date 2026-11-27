package com.mahghuuuls.materialenchanting.mixin;

import com.mahghuuuls.materialenchanting.container.TableGui;
import net.minecraft.block.BlockEnchantmentTable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import net.minecraft.world.IInteractionObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BlockEnchantmentTable.class)
public abstract class TableActivationMixin {
    // The normal activation path has already honored protection, sneak handling and item use.
    @Redirect(method = "onBlockActivated", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayer;displayGui(Lnet/minecraft/world/IInteractionObject;)V"))
    private void openTable(EntityPlayer player, IInteractionObject table) {
        TableGui.open(player, (TileEntityEnchantmentTable) table);
    }
}
