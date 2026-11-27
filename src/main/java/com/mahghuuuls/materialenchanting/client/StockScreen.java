package com.mahghuuuls.materialenchanting.client;

import com.mahghuuuls.materialenchanting.container.TableContainer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

final class StockScreen extends GuiContainer {
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");

    StockScreen(TableContainer container) {
        super(container);
        xSize = 212;
        ySize = 222;
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        fontRenderer.drawString(I18n.format("materialenchanting.stock"), 8, 6, 0x404040);
        fontRenderer.drawString(I18n.format("container.inventory"), 8, 128, 0x404040);
        fontRenderer.drawString(I18n.format("materialenchanting.work"), 181, 6, 0x404040);
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1,1,1,1);
        mc.getTextureManager().bindTexture(CHEST);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, 176, 125);
        drawTexturedModalRect(guiLeft, guiTop + 125, 0, 126, 176, 97);
        // Join the two outside edges of the vanilla panel around one personal slot.
        drawTexturedModalRect(guiLeft + 178, guiTop, 0, 0, 25, 35);
        drawTexturedModalRect(guiLeft + 203, guiTop, 167, 0, 9, 35);
        drawTexturedModalRect(guiLeft + 178, guiTop + 35, 0, 216, 25, 6);
        drawTexturedModalRect(guiLeft + 203, guiTop + 35, 167, 216, 9, 6);
    }
}
