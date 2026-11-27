package com.mahghuuuls.materialenchanting;

import com.mahghuuuls.materialenchanting.catalog.CatalogLoader;
import com.mahghuuuls.materialenchanting.catalog.RecipeCatalog;
import java.nio.file.Path;
import com.mahghuuuls.materialenchanting.table.TableStock;
import com.mahghuuuls.materialenchanting.container.TableGui;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, dependencies = "required-after:mixinbooter@[12.1,)")
public class MaterialEnchantingMod {
    @Mod.Instance(Tags.MOD_ID)
    public static MaterialEnchantingMod instance;
    @SidedProxy(clientSide = "com.mahghuuuls.materialenchanting.client.ClientTableGui", serverSide = "com.mahghuuuls.materialenchanting.container.TableGui")
    public static TableGui gui;
    private Logger log;
    private Path catalogFile;
    private Configuration settings;
    private RecipeCatalog catalog;
    private boolean allowCurseRemoval;

    public boolean allowCurseRemoval() { return allowCurseRemoval; }

    @Mod.EventHandler
    public void configure(FMLPreInitializationEvent event) {
        TableStock.register();
        com.mahghuuuls.materialenchanting.container.RecipeViewMessage.register();
        NetworkRegistry.INSTANCE.registerGuiHandler(this, gui);
        log = event.getModLog();
        catalogFile = event.getModConfigurationDirectory().toPath().resolve(Tags.MOD_ID).resolve("recipes.json");
        settings = new Configuration(event.getSuggestedConfigurationFile());
    }

    @Mod.EventHandler
    public void startServer(FMLServerAboutToStartEvent event) {
        settings.load();
        boolean diagnostics = settings.getBoolean("diagnostics", "catalog", false,
                "Log the entries omitted from the recipe guide and how to correct them. Restart the server after editing.");
        allowCurseRemoval = settings.getBoolean("allowCurseRemoval", "table", true, "Allow removing curses at the enchanting table.");
        if (settings.hasChanged()) settings.save();
        catalog = CatalogLoader.load(catalogFile);
        if (catalog.fileError != null) {
            log.warn("Cannot read recipe catalog {}: {}. Applications disabled.", catalogFile, catalog.fileError);
        } else if (!catalog.rejected.isEmpty()) {
            log.warn("Some recipe definitions in {} were omitted. Loaded {} recipes. Enable catalog diagnostics for details.",
                    catalogFile, catalog.size());
            if (diagnostics) {
                for (String reason : catalog.rejected) log.info("Catalog diagnostic: {}", reason);
            }
        } else {
            log.info("Loaded {} material enchanting recipes.", catalog.size());
        }
    }

    public RecipeCatalog getCatalog() {
        return catalog;
    }

    @Mod.EventHandler
    public void stopServer(FMLServerStoppedEvent event) {
        catalog = null;
    }
}
