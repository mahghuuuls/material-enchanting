package com.mahghuuuls.materialenchanting.catalog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CatalogLoaderTest {
    @TempDir Path directory;
    private Path path() { return directory.resolve("catalog/recipes.json"); }
    private final CatalogLoader.Registry registry = new CatalogLoader.Registry() {
        public int maximum(ResourceLocation id) { return id.toString().equals("minecraft:efficiency") ? 5 : 0; }
        public Item item(ResourceLocation id) { return id.toString().equals("minecraft:wool") ? Item.getItemFromBlock(Blocks.WOOL) : null; }
        public int ore(String name) { if (name.equals("imp001Mixed")) return OreDictionary.getOreID(name);
            return name.equals("ingotCopper") ? 42 : -1; }
    };

    private String recipe(int rank) {
        return "{\"enchantment\":\"minecraft:efficiency\",\"rank\":" + rank
                + ",\"ingredients\":[{\"ore\":\"ingotCopper\",\"count\":8}]}";
    }

    private RecipeCatalog load(String json) throws IOException {
        Files.createDirectories(path().getParent());
        Files.write(path(), json.getBytes(StandardCharsets.UTF_8));
        return CatalogLoader.load(path(), registry);
    }

    @Test void createsOnlyAnEmptyDefault() throws IOException {
        RecipeCatalog initial = CatalogLoader.load(path(), registry);
        assertNull(initial.fileError);
        assertEquals(0, initial.size());
        assertEquals("[]", new String(Files.readAllBytes(path()), StandardCharsets.UTF_8).trim());
    }

    @Test void isolatesBadEntriesAndKeepsTheirReasons() throws IOException {
        RecipeCatalog catalog = load("[" + recipe(2) + "," + recipe(6) + ","
                + recipe(1).replace("ingotCopper", "missing") + ",null]");
        assertNull(catalog.fileError);
        assertEquals(1, catalog.size());
        assertEquals(3, catalog.rejected.size());
        assertTrue(catalog.rejected.get(0).contains("exceeds maximum 5"));
        assertTrue(catalog.rejected.get(1).contains("missing"));
        assertEquals(8, catalog.find(new ResourceLocation("minecraft:efficiency"), 2).ingredients.get(0).count);
    }

    @Test void rejectsEveryDuplicateAndKeepsOtherRanks() throws IOException {
        RecipeCatalog catalog = load("[" + recipe(1) + "," + recipe(1) + "," + recipe(2) + "]");
        assertEquals(1, catalog.size());
        assertEquals(2, catalog.rejected.size());
        assertNull(catalog.find(new ResourceLocation("minecraft:efficiency"), 1));
        assertNotNull(catalog.find(new ResourceLocation("minecraft:efficiency"), 2));
    }

    @Test void distinguishesInvalidDocumentFromValidEmptyAndPreservesBadInput() throws IOException {
        for (String invalid : new String[]{"", "{}", "[", "[] []", "[true,]", "[// bad\n]"}) {
            assertNotNull(load(invalid).fileError, invalid);
            assertEquals(invalid, new String(Files.readAllBytes(path()), StandardCharsets.UTF_8));
        }
        assertNull(load("[]").fileError);
    }

    @Test void resolvesExactWildcardAndMixedOreMembers() throws IOException {
        Bootstrap.register();
        ItemStack red = new ItemStack(Blocks.WOOL, 3, 14);
        ItemStack blue = new ItemStack(Blocks.WOOL, 5, 11);
        ItemStack brick = new ItemStack(Blocks.BRICK_BLOCK);
        OreDictionary.registerOre("imp001Mixed", red);
        OreDictionary.registerOre("imp001Mixed", brick);
        String exact = recipe(1).replace("\"ore\":\"ingotCopper\"", "\"item\":\"minecraft:wool\",\"meta\":14");
        String wildcard = exact.replace("\"rank\":1", "\"rank\":2").replace(":14", ":\"*\"");
        RecipeCatalog catalog = load("[" + exact + "," + wildcard + "," + recipe(3).replace("ingotCopper", "imp001Mixed") + "]");
        ResourceLocation efficiency = new ResourceLocation("minecraft:efficiency");
        RecipeCatalog.Ingredient specific = catalog.find(efficiency, 1).ingredients.get(0);
        assertTrue(specific.matchesType(red));
        assertFalse(specific.matchesType(blue));
        RecipeCatalog.Ingredient any = catalog.find(efficiency, 2).ingredients.get(0);
        assertTrue(any.matchesType(red));
        assertTrue(any.matchesType(blue));
        assertFalse(any.matchesType(brick));
        RecipeCatalog.Ingredient mixed = catalog.find(efficiency, 3).ingredients.get(0);
        assertTrue(mixed.matchesType(red));
        assertTrue(mixed.matchesType(brick));
        assertFalse(mixed.matchesType(blue));
    }

    @Test void boundsAndEscapesBadSelectorsInDiagnostics() throws IOException {
        String invalid = "line\\n" + String.join("", java.util.Collections.nCopies(1000, "z"));
        RecipeCatalog result = load("[" + recipe(1).replace("ingotCopper", invalid) + "]");
        String reason = result.rejected.get(0);
        assertTrue(reason.contains("entry 1"));
        assertTrue(reason.contains("no items registered for ore line?"));
        assertFalse(reason.contains("\n"));
        assertTrue(reason.length() < 256);
    }

    @Test void refusesFractionalCostsAndAmbiguousSelectors() throws IOException {
        String malformed = recipe(1).replace(":8", ":1.5");
        String ambiguous = recipe(2).replace("\"ore\":", "\"item\":\"minecraft:wool\",\"ore\":");
        RecipeCatalog catalog = load("[" + malformed + "," + ambiguous + "]");
        assertEquals(2, catalog.rejected.size());
        assertEquals(0, catalog.size());
    }
}
