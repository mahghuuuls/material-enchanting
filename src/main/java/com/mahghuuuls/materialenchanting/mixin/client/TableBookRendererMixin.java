package com.mahghuuuls.materialenchanting.mixin.client;

import com.mahghuuuls.materialenchanting.table.TableStock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityEnchantmentTableRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileEntityEnchantmentTableRenderer.class)
public abstract class TableBookRendererMixin {
    @Inject(method = "render(Lnet/minecraft/tileentity/TileEntityEnchantmentTable;DDDFIF)V", at = @At("RETURN"))
    private void renderEquipment(TileEntityEnchantmentTable table, double x, double y, double z,
            float partialTicks, int destroyStage, float alpha, CallbackInfo callback) {
        ItemStack stack = TableStock.of(table).displayStack();
        if (stack.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        RenderItem renderer = mc.getRenderItem();
        IBakedModel model = renderer.getItemModelWithOverrides(stack, table.getWorld(), null);
        float rotation = table.bookRotationPrev * 180F / (float)Math.PI
                + MathHelper.wrapDegrees((table.bookRotation - table.bookRotationPrev) * 180F / (float)Math.PI)
                * partialTicks;
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean rescale = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + 0.5, y + 1.42, z + 0.5);
            GlStateManager.rotate(-rotation, 0, 1, 0);
            GlStateManager.translate(-0.20, 0, 0);
            GlStateManager.rotate(90F, 0, 1, 0);
            GlStateManager.scale(0.54F, 0.54F, 0.54F);
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            renderer.renderItem(stack, ForgeHooksClient.handleCameraTransforms(model, TransformType.FIXED, false));
        } finally {
            GlStateManager.depthMask(depthWrite);
            GlStateManager.depthFunc(depthFunc);
            if (lighting) GlStateManager.enableLighting(); else GlStateManager.disableLighting();
            GlStateManager.tryBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            // Vanilla glint uses blendFunc, which changes GL alpha factors without updating
            // GlStateManager's separate-alpha cache. Restore the driver even on a cache hit.
            OpenGlHelper.glBlendFunc(srcRgb, dstRgb, srcAlpha, dstAlpha);
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            GlStateManager.bindTexture(texture);
            if (!rescale) GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
        }
    }
}

