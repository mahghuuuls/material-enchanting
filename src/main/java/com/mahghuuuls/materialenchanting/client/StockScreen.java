package com.mahghuuuls.materialenchanting.client;

import com.mahghuuuls.materialenchanting.container.TableContainer;
import com.mahghuuuls.materialenchanting.table.TableStock;
import java.io.IOException;
import java.util.Locale;
import java.util.List;
import java.util.BitSet;
import net.minecraft.enchantment.Enchantment;
import com.mahghuuuls.materialenchanting.container.TableRequest;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.inventory.Slot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;

final class StockScreen extends GuiContainer {
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");
    private static final ResourceLocation SPARK = new ResourceLocation("materialenchanting:textures/gui/spark.png");
    private static final ResourceLocation CROSSED_SPARK = new ResourceLocation("materialenchanting:textures/gui/crossed_spark.png");
    private static final ResourceLocation GUIDE_BOOK = new ResourceLocation("materialenchanting:textures/gui/recipe_book.png");
    private final TableContainer table;
    private GuiTextField search;
    private FontRenderer searchFont;
    private GuiButton previous, next, recipePrevious, recipeNext;
    private GuiTextField enchantSearch;
    private String enchantQuery = "", guideQuery = "";
    private GuiButton confirm, lowerRank, higherRank;
    private int page, pages, visible, searchRevision;
    private GuiButton source;
    private boolean clickedControl, requestedRecipes;
    private final EnchantList enchantList = new EnchantList();

    void receiveRecipeView(net.minecraft.nbt.NBTTagCompound data) {
        if (!table.showsRecipes() || table.view() != data.getInteger("view")
                || searchRevision != data.getInteger("searchRevision")) return;
        enchantList.receive(data);
        updateRecipeButtons();
    }

    private void updateRecipeButtons() {
        if (recipePrevious == null) return;
        if (lowerRank != null) {
            lowerRank.visible = higherRank.visible = table.view() != TableContainer.DISENCHANT && table.showsRecipes() && enchantList.hasRankChoices();
            lowerRank.x = guiLeft + enchantList.lowerArrowX();
            lowerRank.y = higherRank.y = guiTop + enchantList.rankY() + 2;
            lowerRank.enabled = enchantList.canStep(false);
            higherRank.enabled = enchantList.canStep(true);
        }
        if (source != null) {
            source.visible = enchantList.hasBook();
            source.enabled = enchantList.dualSource();
        }
        if (confirm != null) confirm.enabled = enchantList.reason().isEmpty();
        recipePrevious.visible = recipeNext.visible = table.showsRecipes() && enchantList.pages() > 1;
        recipePrevious.enabled = enchantList.page() > 0;
        recipeNext.enabled = enchantList.page() + 1 < enchantList.pages();
    }

    private String query = "";

    StockScreen(TableContainer container) {
        super(container);
        table = container;
        ySize = 222;
    }

    @Override public void initGui() {
        xSize = 202;
        super.initGui();
        buttonList.clear();
        if (searchFont == null) searchFont = new SearchFont(mc);
        addButton(new ViewTab(TableContainer.WORKSTATION, label("apply"), ItemStack.EMPTY));
        addButton(new ViewTab(TableContainer.ITEMS, label("items"), new ItemStack(Blocks.CHEST)));
        addButton(new ViewTab(TableContainer.BOOKS, label("books"), new ItemStack(Items.ENCHANTED_BOOK)));
        addButton(new ViewTab(TableContainer.DISENCHANT, label("disenchant"), ItemStack.EMPTY));
        addButton(new ViewTab(TableContainer.GUIDE, label("guide"), ItemStack.EMPTY));
        search = null;
        enchantSearch = null;
        confirm = null;
        source = table.view() == TableContainer.WORKSTATION ? addButton(new PaymentButton()) : null;
        if (table.showsRecipes()) {
            if (table.isEditing()) confirm = addButton(new ConfirmButton(table.view() == TableContainer.DISENCHANT));
            if (table.view() != TableContainer.DISENCHANT) {
                enchantSearch = new GuiTextField(1, searchFont, guiLeft + 92, guiTop + 5, 73, 10);
                enchantSearch.setEnableBackgroundDrawing(false);
                enchantSearch.setTextColor(0x706876);
                enchantSearch.setMaxStringLength(80);
                enchantSearch.setText(table.view() == TableContainer.GUIDE ? guideQuery : enchantQuery);
            }
        }
        recipePrevious = addButton(new PageArrow(5, guiLeft + 32, guiTop + 109, -1));
        recipeNext = addButton(new PageArrow(6, guiLeft + 152, guiTop + 109, 1));
        lowerRank = addButton(new PageArrow(8, guiLeft + 117, guiTop + 20, -1));
        higherRank = addButton(new PageArrow(9, guiLeft + EnchantList.HIGHER_X, guiTop + 20, 1));
        updateRecipeButtons();
        if (table.view() == TableContainer.BOOKS) {
            search = new GuiTextField(0, searchFont, guiLeft + 11, guiTop + 5, 79, 10);
            search.setEnableBackgroundDrawing(false);
            search.setTextColor(0x706876);
            search.setMaxStringLength(80);
            search.setText(query);
            previous = addButton(new PageArrow(3, guiLeft + 108, guiTop + 3, -1));
            next = addButton(new PageArrow(4, guiLeft + 155, guiTop + 3, 1));
        }
        layoutSlots();
    }

    /** Keep the vanilla field's scrolling, selection and cursor metrics, with inventory-label lettering. */
    private static final class SearchFont extends FontRenderer {
        private final FontRenderer labels;

        SearchFont(Minecraft client) {
            super(client.gameSettings, new ResourceLocation("textures/font/ascii.png"), client.getTextureManager(), false);
            labels = client.fontRenderer;
            FONT_HEIGHT = labels.FONT_HEIGHT;
        }

        @Override public int drawStringWithShadow(String text, float x, float y, int color) {
            return labels.drawString(text, x, y, color, false);
        }

        @Override public int getStringWidth(String text) { return labels.getStringWidth(text); }
        @Override public String trimStringToWidth(String text, int width, boolean reverse) {
            return labels.trimStringToWidth(text, width, reverse);
        }
    }

    private static final class PageArrow extends GuiButton {
        private final int direction;

        PageArrow(int id, int x, int y, int direction) {
            super(id, x, y, 14, 12, "");
            this.direction = direction;
        }

        @Override public void drawButton(Minecraft client, int mouseX, int mouseY, float ticks) {
            if (!visible) return;
            hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
            int face = enabled && hovered ? 0xffdfdfdf : 0xffc6c6c6;
            drawRect(x, y, x + width, y + height, enabled ? 0xff797979 : 0xffaaaaaa);
            drawRect(x, y, x + width - 1, y + height - 1, enabled ? 0xfff1f1f1 : 0xffd5d5d5);
            drawRect(x + 1, y + 1, x + width - 1, y + height - 1, face);
            int color = !enabled ? 0xffa5a5a5 : hovered ? 0xff59436e : 0xff484848;
            for (int row = 0; row < 6; row++) {
                int inset = Math.min(row, 5 - row);
                int left = x + (direction > 0 ? 5 + inset : 7 - inset);
                drawRect(left, y + 3 + row, left + 2, y + 4 + row, color);
            }
        }
    }

    private final class PaymentButton extends GuiButton {
        private final ItemStack materials = new ItemStack(Blocks.CHEST);
        private final ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);

        PaymentButton() { super(10, guiLeft + 7, guiTop + 56, 18, 18, ""); }

        @Override public void drawButton(Minecraft client, int mouseX, int mouseY, float ticks) {
            if (!visible) return;
            hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
            drawRect(x, y, x + width, y + height, 0xff777777);
            drawRect(x, y, x + width - 1, y + height - 1, 0xffeeeeee);
            drawRect(x + 1, y + 1, x + width - 1, y + height - 1, hovered && enabled ? 0xffdedede : 0xffc6c6c6);
            RenderHelper.enableGUIStandardItemLighting();
            itemRender.renderItemAndEffectIntoGUI(enchantList.useBook() ? book : materials, x + 1, y + 1);
            RenderHelper.disableStandardItemLighting();
        }
    }

    private final class ConfirmButton extends GuiButton {
        private final boolean remove;
        ConfirmButton(boolean remove) {
            super(7, guiLeft + 7, guiTop + 39, 18, 14, "");
            this.remove = remove;
        }
        @Override public void drawButton(Minecraft client, int mouseX, int mouseY, float ticks) {
            hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
            drawRect(x, y, x + width, y + height, enabled ? 0xff777777 : 0xffaaaaaa);
            drawRect(x, y, x + width - 1, y + height - 1, enabled ? 0xffeeeeee : 0xffd5d5d5);
            drawRect(x + 1, y + 1, x + width - 1, y + height - 1, hovered && enabled ? 0xffdedede : 0xffc6c6c6);
            int ink = !enabled ? 0xff999999 : remove ? 0xff973a3a : 0xff347239;
            if (remove) drawRect(x + 5, y + 6, x + 13, y + 8, ink);
            else {
                for (int i = 0; i < 3; i++) drawRect(x + 4 + i, y + 6 + i, x + 6 + i, y + 8 + i, ink);
                for (int i = 0; i < 6; i++) drawRect(x + 7 + i, y + 8 - i, x + 9 + i, y + 10 - i, ink);
            }
        }
    }

    private final class ViewTab extends GuiButton {
        private final ItemStack icon;

        ViewTab(int view, String title, ItemStack icon) {
            super(view, guiLeft + 175, guiTop + 4 + (view == TableContainer.GUIDE ? 4 : view == TableContainer.DISENCHANT ? 3 : view) * 26, 26, 24, title);
            this.icon = icon;
        }

        @Override public void drawButton(Minecraft client, int mouseX, int mouseY, float ticks) {
            boolean selected = id == table.view();
            hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
            int face = selected ? 0xffc6c6c6 : hovered ? 0xffb4b4b4 : 0xff999999;
            int left = selected ? x - 2 : x;
            drawRect(left, y, x + width - 1, y + height, 0xff373737);
            drawRect(left, y + 1, x + width - 2, y + height - 2, 0xffeeeeee);
            drawRect(left, y + 3, x + width - 3, y + height - 3, face);
            GlStateManager.color(1, 1, 1, 1);
            RenderHelper.enableGUIStandardItemLighting();
            if (icon.isEmpty()) {
                RenderHelper.disableStandardItemLighting();
                GlStateManager.enableAlpha();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                        GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
                mc.getTextureManager().bindTexture(id == TableContainer.GUIDE ? GUIDE_BOOK : id == TableContainer.DISENCHANT ? CROSSED_SPARK : SPARK);
                drawModalRectWithCustomSizedTexture(x + 4, y + 4, 0, 0, 16, 16, 16, 16);
            } else {
                itemRender.renderItemAndEffectIntoGUI(icon, x + 4, y + 4);
                RenderHelper.disableStandardItemLighting();
            }
        }
    }

    private static String label(String key) { return I18n.format("materialenchanting." + key); }

    @Override protected void actionPerformed(GuiButton button) {
        if (button instanceof ViewTab) {
            if (button.id == table.view() || !table.enchantItem(mc.player, button.id)) return;
            mc.playerController.sendEnchantPacket(table.windowId, button.id);
            enchantList.clear();
            initGui();
            if (table.showsRecipes()) {
                mc.playerController.sendEnchantPacket(table.windowId, TableContainer.REQUEST_RECIPES);
                filterEnchantments();
            }
        } else if (button == lowerRank || button == higherRank) {
            enchantList.step(table.windowId, button == higherRank);
            updateRecipeButtons();
        } else if (button == source) {
            enchantList.switchSource();
            updateRecipeButtons();
        } else if (button == confirm) {
            enchantList.confirm(table.windowId);
            updateRecipeButtons();
        } else if (button == recipePrevious || button == recipeNext) {
            mc.playerController.sendEnchantPacket(table.windowId, button == recipeNext
                    ? TableContainer.NEXT_RECIPES : TableContainer.PREVIOUS_RECIPES);
        } else {
            page += button.id == 3 ? -1 : 1;
            layoutSlots();
        }
    }

    private void layoutSlots() {
        for (int i = 0; i < TableStock.SIZE; i++)
            place(table.getSlot(i), table.view() == TableContainer.ITEMS ? i : -1);
        place(table.getSlot(TableContainer.WORK), table.showsRecipes() ? 0 : -1);
        for (int i = 0; i < TableStock.BOOK_SLOTS; i++)
            place(table.getSlot(TableContainer.BOOK_START + i), -1);
        if (table.view() != TableContainer.BOOKS) return;
        String term = query.trim().toLowerCase(Locale.ROOT);
        int[] matches = BookSearch.matchingSlots(TableStock.BOOK_SLOTS,
                i -> BookSearch.matches(table.getSlot(TableContainer.BOOK_START + i).getStack(), term));
        pages = Math.max(1, (matches.length + TableStock.SIZE - 1) / TableStock.SIZE);
        page = Math.max(0, Math.min(page, pages - 1));
        previous.enabled = page > 0;
        next.enabled = page + 1 < pages;
        int start = page * TableStock.SIZE;
        visible = Math.min(TableStock.SIZE, matches.length - start);
        for (int i = start; i < Math.min(start + TableStock.SIZE, matches.length); i++)
            place(table.getSlot(TableContainer.BOOK_START + matches[i]), i - start);
    }

    private static void place(Slot slot, int cell) {
        slot.xPos = cell < 0 ? -10000 : 8 + 18 * (cell % 9);
        slot.yPos = cell < 0 ? -10000 : 18 + 18 * (cell / 9);
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        if (enchantSearch != null) enchantSearch.mouseClicked(x, y, button);
        if (search != null) search.mouseClicked(x, y, button);
        clickedControl = false;
        if (button == 0) {
            for (GuiButton control : buttonList) {
                if (control.mousePressed(mc, x, y)) {
                    clickedControl = true;
                    control.playPressSound(mc.getSoundHandler());
                    actionPerformed(control);
                    return;
                }
            }
        }
        if (button == 0 && table.showsRecipes()
                && enchantList.click(x - guiLeft, y - guiTop, table.windowId)) {
            clickedControl = true;
            updateRecipeButtons();
            return;
        }
        super.mouseClicked(x, y, button);
    }

    @Override protected void mouseReleased(int x, int y, int button) {
        if (!clickedControl) super.mouseReleased(x, y, button);
        clickedControl = false;
    }

    private void filterEnchantments() {
        String term = enchantSearch == null ? "" : enchantSearch.getText().trim().toLowerCase(Locale.ROOT);
        BitSet matches = null;
        if (!term.isEmpty()) {
            matches = new BitSet();
            for (Enchantment enchant : Enchantment.REGISTRY) {
                int id = Enchantment.getEnchantmentID(enchant);
                if (id >= 0 && id <= 65535 && (I18n.format(enchant.getName()).toLowerCase(Locale.ROOT).contains(term)
                        || enchant.getRegistryName().toString().contains(term))) matches.set(id);
            }
        }
        enchantList.pendingSearch();
        updateRecipeButtons();
        TableRequest.filter(table.windowId, matches, ++searchRevision);
    }

    @Override protected void keyTyped(char key, int code) throws IOException {
        if (enchantSearch != null && enchantSearch.isFocused() && code != Keyboard.KEY_ESCAPE) {
            String previousQuery = enchantSearch.getText();
            if (enchantSearch.textboxKeyTyped(key, code) && !previousQuery.equals(enchantSearch.getText())) {
                if (table.view() == TableContainer.GUIDE) guideQuery = enchantSearch.getText();
                else enchantQuery = enchantSearch.getText();
                filterEnchantments();
            }
            return;
        }
        if (search != null && search.isFocused() && code != Keyboard.KEY_ESCAPE) {
            if (search.textboxKeyTyped(key, code)) {
                query = search.getText();
                page = 0;
                layoutSlots();
            }
            return;
        }
        super.keyTyped(key, code);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (table.showsRecipes()) {
            int x = org.lwjgl.input.Mouse.getEventX() * width / mc.displayWidth;
            int y = height - org.lwjgl.input.Mouse.getEventY() * height / mc.displayHeight - 1;
            enchantList.scroll(x - guiLeft, y - guiTop, org.lwjgl.input.Mouse.getEventDWheel(), table.windowId);
        }
    }

    @Override public void updateScreen() {
        super.updateScreen();
        if (enchantSearch != null) enchantSearch.updateCursorCounter();
        if (!requestedRecipes && table.showsRecipes()) {
            mc.playerController.sendEnchantPacket(table.windowId, TableContainer.REQUEST_RECIPES);
            requestedRecipes = true;
        }
        if (search != null) {
            search.updateCursorCounter();
            layoutSlots();
        }
    }

    @Override public List<String> getItemToolTip(ItemStack stack) {
        List<String> lines = super.getItemToolTip(stack);
        Slot work = table.getSlot(TableContainer.WORK);
        if (getSlotUnderMouse() == work && stack == work.getStack()) {
            lines.add(label("shared_gear"));
        }
        return lines;
    }

    @Override protected void renderHoveredToolTip(int mouseX, int mouseY) {
        Slot work = table.getSlot(TableContainer.WORK);
        if (getSlotUnderMouse() == work && !work.getHasStack() && mc.player.inventory.getItemStack().isEmpty()) {
            drawHoveringText(label("shared_gear"), mouseX, mouseY);
        } else {
            super.renderHoveredToolTip(mouseX, mouseY);
        }
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        GuiTextField field = enchantSearch != null ? enchantSearch : search;
        if (field != null) {
            GlStateManager.disableLighting();
            int x = guiLeft + (field == enchantSearch ? 88 : 7), y = guiTop + 3;
            int w = field == enchantSearch ? 81 : 86;
            drawRect(x, y, x + w, y + 12, 0xffeeeeee);
            drawRect(x, y, x + w - 1, y + 11, 0xff888888);
            drawRect(x + 1, y + 1, x + w - 1, y + 11, field.isFocused() ? 0xffe4e4e4 : 0xffd6d6d6);
            field.drawTextBox();
        }
        renderHoveredToolTip(mouseX, mouseY);
        if (table.showsRecipes())
            enchantList.tooltip(mouseX - guiLeft, mouseY - guiTop, mouseX, mouseY, width, height);
        if (source != null && source.visible && source.isMouseOver()) {
            java.util.List<String> tip = new java.util.ArrayList<>();
            tip.add(label(enchantList.useBook() ? "pay_book" : "pay_materials"));
            if (source.enabled) tip.add(label("switch_payment"));
            drawHoveringText(tip, mouseX, mouseY);
        }
        if (confirm != null && confirm.isMouseOver()) {
            java.util.List<String> tip = new java.util.ArrayList<>();
            tip.add(enchantList.actionLabel());
            if (enchantList.hasBook()) tip.add(label(enchantList.useBook() ? "pay_book" : "pay_materials"));
            String reason = enchantList.reason();
            if (!reason.isEmpty() && !reason.equals("select_first")) tip.add(label(reason));
            drawHoveringText(tip, mouseX, mouseY);
        }
        for (GuiButton control : buttonList) {
            if (control instanceof ViewTab && control.isMouseOver()) {
                drawHoveringText(control.displayString, mouseX, mouseY);
                break;
            }
        }
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = table.view() == TableContainer.GUIDE ? label("guide") : table.view() == TableContainer.BOOKS ? label("books")
                : table.view() == TableContainer.ITEMS ? label("items") : table.view() == TableContainer.DISENCHANT ? label("disenchant") : label("apply");
        if (search == null) fontRenderer.drawString(title, table.showsRecipes() ? 22 : 8, 6, 0x404040);
        fontRenderer.drawString(I18n.format("container.inventory"), 8, 128, 0x404040);
        if (table.showsRecipes())
            enchantList.draw(mouseX - guiLeft, mouseY - guiTop);
        if (search != null) {
            if (visible == 0) fontRenderer.drawString(label("no_matches"), 10, 21, 0x404040);
            String count = (page + 1) + " / " + pages;
            fontRenderer.drawString(count, 138 - fontRenderer.getStringWidth(count) / 2, 6, 0x404040);
        }
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1,1,1,1);
        mc.getTextureManager().bindTexture(CHEST);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, 176, TableContainer.PLAYER_PANEL_Y);
        drawTexturedModalRect(guiLeft, guiTop + TableContainer.PLAYER_PANEL_Y, 0, 126, 176, 97);
        if (table.showsRecipes()) {
            drawRect(guiLeft + 7, guiTop + 17, guiLeft + 169, guiTop + 125, 0xffc6c6c6);
            mc.getTextureManager().bindTexture(CHEST);
            drawTexturedModalRect(guiLeft + 7, guiTop + 17, 7, 17, 18, 18);
            drawRect(guiLeft + 29, guiTop + 17, guiLeft + 169, guiTop + 123, 0xff777777);
            GlStateManager.color(1, 1, 1, 1);
            enchantList.drawRowBackgrounds(guiLeft, guiTop, mouseX - guiLeft, mouseY - guiTop);
            GlStateManager.color(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(table.view() == TableContainer.GUIDE ? GUIDE_BOOK : table.view() == TableContainer.DISENCHANT ? CROSSED_SPARK : SPARK);
            drawModalRectWithCustomSizedTexture(guiLeft + 5, guiTop + 1, 0, 0, 16, 16, 16, 16);
        } else {
            if (search != null && !query.trim().isEmpty()) {
                for (int cell = visible; cell < TableStock.SIZE; cell++) {
                    int x = guiLeft + 7 + 18 * (cell % 9), y = guiTop + 17 + 18 * (cell / 9);
                    drawRect(x, y, x + 18, y + 18, 0xffc6c6c6);
                }
            }
        }
    }
}
