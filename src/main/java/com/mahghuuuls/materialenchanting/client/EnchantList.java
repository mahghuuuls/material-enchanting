package com.mahghuuuls.materialenchanting.client;

import com.mahghuuuls.materialenchanting.container.TableContainer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;

/** Display data belongs to one open table window. Row selection does not perform a transaction. */
final class EnchantList extends Gui {
    private static final ResourceLocation SPARK = new ResourceLocation("materialenchanting:textures/gui/spark.png");
    private final Minecraft mc = Minecraft.getMinecraft();
    private NBTTagList rows = new NBTTagList();
    private String empty = "", status = "";
    private int page, pages = 1, tipOffset;
    private NBTTagCompound cachedRow;
    private int cachedWidth, cachedCostCount;
    private List<TipLine> cachedLines;

    int page() { return page; }
    int pages() { return pages; }

    private String selected = "", lastHover = "";

    private long ticket, epoch;
    private boolean removal, preferBook;

    boolean hasBook() { return selection() >= 0 && rows.getCompoundTagAt(selection()).getBoolean("book"); }
    boolean dualSource() { return hasBook() && rows.getCompoundTagAt(selection()).getBoolean("material"); }
    boolean useBook() { return hasBook() && (!dualSource() || preferBook); }
    void switchSource() { if (dualSource()) preferBook = !preferBook; }

    void pendingSearch() {
        selected = "";
        preferBook = false;
        ticket = 0;
        empty = "";
        status = "";
    }

    void clear() {
        selected = "";
        ticket = 0;
        rows = new NBTTagList();
        pages = 1;
        empty = "";
        status = "";
    }

    private int selection() {
        for (int i = 0; i < rows.tagCount(); i++) if (key(rows.getCompoundTagAt(i)).equals(selected)) return i;
        return -1;
    }

    String reason() {
        int i = selection();
        if (i < 0 || ticket == 0) return "select_first";
        NBTTagCompound row = rows.getCompoundTagAt(i);
        String reason = row.getString("reason");
        if (!reason.isEmpty() || useBook()) return reason;
        NBTTagList costs = row.getTagList("costs", 10);
        if (costs.tagCount() != row.getInteger("lines")) return "loading_materials";
        for (NBTBase value : costs) {
            NBTTagCompound cost = (NBTTagCompound) value;
            if (cost.getInteger("have") < cost.getInteger("need")) return "shortfall";
        }
        return "";
    }

    String actionLabel() {
        int i = selection();
        if (i < 0) return I18n.format("materialenchanting.select_first");
        return I18n.format("materialenchanting." + (removal ? "remove_named" : "apply_named"), name(rows.getCompoundTagAt(i)));
    }

    static final int HIGHER_X = 153;

    private String rankLabel() {
        int rank = rows.getCompoundTagAt(selection()).getInteger("rank");
        String levelKey = "enchantment.level." + rank;
        String value = I18n.hasKey(levelKey) ? I18n.format(levelKey) : Integer.toString(rank);
        return mc.fontRenderer.getStringWidth(value) <= 32 ? value : Integer.toString(rank);
    }

    boolean hasRankChoices() {
        if (!rankVisible()) return false;
        NBTTagCompound row = rows.getCompoundTagAt(selection());
        return row.getBoolean("lower") || row.getBoolean("higher");
    }

    int lowerArrowX() {
        return rankVisible() ? HIGHER_X - 14 - Math.max(18, mc.fontRenderer.getStringWidth(rankLabel()) + 6) : 0;
    }

    int rankY() { return 18 + 18 * selection(); }

    boolean rankVisible() { return !removal && selection() >= 0; }

    boolean canStep(boolean higher) {
        int i = selection();
        return i >= 0 && ticket != 0 && rows.getCompoundTagAt(i).getBoolean(higher ? "higher" : "lower");
    }

    void step(int window, boolean higher) {
        if (canStep(higher)) {
            preferBook = false;
            com.mahghuuuls.materialenchanting.container.TableRequest.choose(window, ticket, selection(), higher ? 1 : -1);
            ticket = 0;
        }
    }

    void confirm(int window) {
        if (reason().isEmpty()) {
            com.mahghuuuls.materialenchanting.container.TableRequest.choose(window, ticket, selection(), useBook() ? com.mahghuuuls.materialenchanting.container.TableRequest.CONFIRM_BOOK : 0);
            ticket = 0;
            selected = "";
        }
    }

    void receive(NBTTagCompound message) {
        if (message.hasKey("rows")) {
            boolean changed = epoch != message.getLong("epoch");
            epoch = message.getLong("epoch");
            ticket = message.getLong("ticket");
            removal = message.getBoolean("removal");
            rows = message.getTagList("rows", 10);
            if (changed && (selection() < 0 || !rows.getCompoundTagAt(selection()).getBoolean("retained"))) {
                selected = "";
                preferBook = false;
            }
            page = message.getInteger("page");
            pages = message.getInteger("pages");
            empty = message.getString("empty");
            status = message.getString("status");
        } else {
            int i = message.getInteger("row");
            if (i < 0 || i >= rows.tagCount()) return;
            NBTTagCompound row = rows.getCompoundTagAt(i);
            if (!row.hasKey("costs")) row.setTag("costs", new NBTTagList());
            NBTTagList costs = row.getTagList("costs", 10);
            for (NBTBase line : message.getTagList("costs", 10)) costs.appendTag(line);
        }
    }

    private static int rowAt(int x, int y, int size) {
        if (x < 30 || x >= 168 || y < 18) return -1;
        int i = (y - 18) / 18;
        return i < size ? i : -1;
    }

    private String key(NBTTagCompound row) { return Integer.toString(row.getInteger("enchant")); }

    private String name(NBTTagCompound row) {
        Enchantment enchant = Enchantment.getEnchantmentByID(row.getInteger("enchant"));
        if (enchant == null) return "?";
        int rank = row.getInteger("rank");
        String text = enchant.getTranslatedName(rank);
        String rankKey = "enchantment.level." + rank;
        if (!I18n.hasKey(rankKey)) text = text.replace(rankKey, Integer.toString(rank));
        if (enchant.getMaxLevel() == 1 && rank == 1) text += " " + I18n.format(rankKey);
        return text;
    }

    private static void icon(Minecraft mc, ItemStack stack, int x, int y) {
        GlStateManager.color(1, 1, 1, 1);
        if (stack.isEmpty()) {
            mc.getTextureManager().bindTexture(SPARK);
            drawModalRectWithCustomSizedTexture(x, y, 0, 0, 16, 16, 16, 16);
        } else {
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
            RenderHelper.disableStandardItemLighting();
        }
    }

    void drawRowBackgrounds(int left, int top, int mouseX, int mouseY) {
        for (int i = 0; i < rows.tagCount(); i++) {
            int y = top + 18 + 18 * i;
            int color = selected.equals(key(rows.getCompoundTagAt(i))) ? 0xffdbcce3
                    : rowAt(mouseX, mouseY, rows.tagCount()) == i ? 0xffeeeeee : 0xffd5d5d5;
            drawRect(left + 30, y, left + 168, y + 17, color);
        }
    }

    private static final int STATUS_X = 7, STATUS_Y = 76, STATUS_WIDTH = 18, STATUS_HEIGHT = 16;

    private boolean overStatus(int x, int y) {
        return !status.isEmpty() && rows.tagCount() > 0
                && x >= STATUS_X && x < STATUS_X + STATUS_WIDTH
                && y >= STATUS_Y && y < STATUS_Y + STATUS_HEIGHT;
    }

    void draw(int mouseX, int mouseY) {
        FontRenderer font = mc.fontRenderer;
        if (rows.tagCount() == 0) {
            if (!empty.isEmpty()) font.drawSplitString(I18n.format("materialenchanting." + empty), 34, 23, 129, 0xffffff);
            return;
        }
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            int y = 18 + 18 * i;
            boolean active = selected.equals(key(row));
            Item item = row.hasKey("icon") ? Item.getByNameOrId(row.getString("icon")) : null;
            icon(mc, item == null ? ItemStack.EMPTY : new ItemStack(item), 31, y);
            Enchantment enchant = Enchantment.getEnchantmentByID(row.getInteger("enchant"));
            String label = !removal && enchant != null ? I18n.format(enchant.getName()) : name(row);
            int nameWidth = 114;
            if (active && rankVisible()) {
                int width = font.getStringWidth(rankLabel());
                int start = hasRankChoices() ? (lowerArrowX() + 14 + HIGHER_X - width) / 2 : 164 - width;
                font.drawString(rankLabel(), start, y + 5, 0x55445f);
                nameWidth = (hasRankChoices() ? lowerArrowX() : start) - 53;
            }
            if (font.getStringWidth(label) > nameWidth) {
                int rank = row.getInteger("rank");
                String rankKey = "enchantment.level." + rank;
                String suffix = removal ? "... " + (I18n.hasKey(rankKey) ? I18n.format(rankKey) : Integer.toString(rank)) : "...";
                label = font.trimStringToWidth(label, nameWidth - font.getStringWidth(suffix)) + suffix;
            }
            font.drawString(label, 50, y + 5, 0x404040);
        }
        if (!status.isEmpty()) {
            boolean hovered = overStatus(mouseX, mouseY);
            int right = STATUS_X + STATUS_WIDTH, bottom = STATUS_Y + STATUS_HEIGHT;
            drawRect(STATUS_X, STATUS_Y, right, bottom, 0xff80745c);
            drawRect(STATUS_X, STATUS_Y, right - 1, bottom - 1, 0xfffff0ce);
            drawRect(STATUS_X + 1, STATUS_Y + 1, right - 1, bottom - 1, hovered ? 0xffffdf95 : 0xffe4c991);
            font.drawString("!", STATUS_X + (STATUS_WIDTH - font.getStringWidth("!")) / 2,
                    STATUS_Y + (STATUS_HEIGHT - font.FONT_HEIGHT + 1) / 2, 0x583e1d);
        }
        if (pages > 1) {
            String number = (page + 1) + " / " + pages;
            font.drawString(number, 99 - font.getStringWidth(number) / 2, 112, 0xffffff);
        }
    }

    private void move(int direction, int window) {
        if (page + direction >= 0 && page + direction < pages)
            mc.playerController.sendEnchantPacket(window, direction > 0 ? TableContainer.NEXT_RECIPES : TableContainer.PREVIOUS_RECIPES);
    }

    boolean click(int x, int y, int window) {
        int i = rowAt(x, y, rows.tagCount());
        if (i >= 0) {
            if (ticket == 0) return true;
            if (!selected.equals(key(rows.getCompoundTagAt(i)))) preferBook = false;
            selected = key(rows.getCompoundTagAt(i));
            return true;
        }
        return false;
    }

    void scroll(int x, int y, int delta, int window) {
        if (x < 30 || x >= 168 || y < 17 || y >= 123 || delta == 0) return;
        if (GuiScreen.isShiftKeyDown()) tipOffset = Math.max(0, tipOffset - Integer.signum(delta));
        else move(-Integer.signum(delta), window);
    }

    private static final class TipLine {
        final String text, ratio;
        final ItemStack item;
        final int color;
        TipLine(String text, String ratio, ItemStack item, int color) {
            this.text = text;
            this.ratio = ratio;
            this.item = item;
            this.color = color;
        }
        int height() { return item == null ? 11 : 18; }
    }

    private void addText(List<TipLine> lines, String text, int width, int color) {
        for (String part : mc.fontRenderer.listFormattedStringToWidth(text, width))
            lines.add(new TipLine(part, "", null, color));
    }

    private void ingredient(List<TipLine> lines, NBTTagCompound cost, int width) {
        String selector = cost.getString("selector");
        int meta = cost.getInteger("meta");
        boolean any = meta == OreDictionary.WILDCARD_VALUE;
        ItemStack stack = ItemStack.EMPTY;
        String label = selector;
        if (cost.getBoolean("ore")) {
            List<ItemStack> ores = OreDictionary.getOres(selector, false);
            if (!ores.isEmpty()) {
                stack = ores.get(0).copy();
                if (stack.getMetadata() == OreDictionary.WILDCARD_VALUE) stack.setItemDamage(0);
                label = I18n.format("materialenchanting.ore_group", stack.getDisplayName(), selector);
            }
        } else {
            Item item = Item.getByNameOrId(selector);
            if (item != null) {
                stack = new ItemStack(item, 1, any ? 0 : meta);
                label = any ? I18n.format("materialenchanting.any_variant", selector) : stack.getDisplayName();
            }
        }
        int have = cost.getInteger("have"), need = cost.getInteger("need");
        String ratio = have + "/" + need;
        int available = width - 23 - mc.fontRenderer.getStringWidth(ratio);
        List<String> parts = mc.fontRenderer.listFormattedStringToWidth(label, Math.max(24, available));
        lines.add(new TipLine(parts.isEmpty() ? label : parts.get(0), ratio, stack, have >= need ? 0x55ff55 : 0xff5555));
        for (int i = 1; i < parts.size(); i++) lines.add(new TipLine(parts.get(i), "", null, 0xdddddd));
    }

    private List<TipLine> tooltipLines(NBTTagCompound row, int panel) {
        List<TipLine> lines = new ArrayList<>();
        addText(lines, name(row), panel - 10, 0xffffff);
        if (row.getBoolean("book")) addText(lines, I18n.format("materialenchanting.book_offer"), panel - 10, 0xcbb4df);
        if (removal) addText(lines, I18n.format("materialenchanting.removal_info"), panel - 10, 0xd4c9dc);
        if (removal && !row.getString("reason").isEmpty())
            addText(lines, I18n.format("materialenchanting." + row.getString("reason")), panel - 10, 0xff7777);
        if (!removal && row.getBoolean("applied")) addText(lines, I18n.format("materialenchanting.applied"), panel - 10, 0xcbb4df);
        ResourceLocation id = Enchantment.REGISTRY.getNameForObject(Enchantment.getEnchantmentByID(row.getInteger("enchant")));
        if (id != null) {
            String desc = "enchantment." + id.getNamespace() + "." + id.getPath() + ".desc";
            if (I18n.hasKey(desc)) addText(lines, I18n.format(desc), panel - 10, 0xd4c9dc);
        }
        NBTTagList costs = row.getTagList("costs", 10);
        if (costs.tagCount() == row.getInteger("lines")) {
            for (NBTBase cost : costs) ingredient(lines, (NBTTagCompound) cost, panel - 10);
        } else {
            addText(lines, I18n.format("materialenchanting.loading_materials"), panel - 10, 0xd4c9dc);
        }
        return lines;
    }

    void tooltip(int localX, int localY, int mouseX, int mouseY, int width, int height) {
        if (overStatus(localX, localY)) {
            mc.currentScreen.drawHoveringText(I18n.format("materialenchanting." + status), mouseX, mouseY);
            return;
        }
        int i = rowAt(localX, localY, rows.tagCount());
        if (i < 0) { lastHover = ""; return; }
        NBTTagCompound row = rows.getCompoundTagAt(i);
        String key = key(row);
        if (!key.equals(lastHover)) tipOffset = 0;
        lastHover = key;
        int panel = Math.min(178, width - 12);
        int costCount = row.getTagList("costs", 10).tagCount();
        if (cachedRow != row || cachedWidth != panel || cachedCostCount != costCount) {
            cachedLines = tooltipLines(row, panel);
            cachedWidth = panel;
            cachedRow = row;
            cachedCostCount = costCount;
        }
        List<TipLine> lines = cachedLines;
        int content = lines.stream().mapToInt(TipLine::height).sum();
        boolean scrollable = content + 8 > height - 6;
        int budget = height - (scrollable ? 25 : 14);
        int maxOffset = lines.size(), tail = 0;
        while (maxOffset > 0 && tail + lines.get(maxOffset - 1).height() <= budget)
            tail += lines.get(--maxOffset).height();
        tipOffset = Math.min(tipOffset, maxOffset);
        int end = tipOffset, used = 0;
        while (end < lines.size() && used + lines.get(end).height() <= budget) used += lines.get(end++).height();
        // Line heights include space before the next line. Leave it out below the last one.
        int trailingSpace = scrollable || end == tipOffset || lines.get(end - 1).item == null ? 4 : 3;
        int h = used + 8 + (scrollable ? 11 : 0) - trailingSpace;
        int left = mouseX + 11 + panel < width ? mouseX + 11 : Math.max(2, mouseX - panel - 8);
        int top = Math.max(2, Math.min(mouseY - 8, height - h - 2));
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        drawRect(left, top, left + panel, top + h, 0xff503667);
        drawRect(left + 1, top + 1, left + panel - 1, top + h - 1, 0xff1a1124);
        int y = top + 4;
        for (int n = tipOffset; n < end; n++) {
            TipLine line = lines.get(n);
            if (line.item == null) mc.fontRenderer.drawString(line.text, left + 5, y, line.color);
            else {
                icon(mc, line.item, left + 4, y);
                GlStateManager.disableDepth();
                // Center the default font's seven visible pixels in the 16-pixel item icon.
                int textY = y + 5;
                mc.fontRenderer.drawString(line.text, left + 23, textY, 0xffffff);
                mc.fontRenderer.drawString(line.ratio, left + panel - 5 - mc.fontRenderer.getStringWidth(line.ratio), textY, line.color);
            }
            y += line.height();
        }
        if (scrollable) mc.fontRenderer.drawString(I18n.format("materialenchanting.scroll_tip"), left + 5, y, 0xb7a7c3);
        GlStateManager.enableDepth();
    }
}


