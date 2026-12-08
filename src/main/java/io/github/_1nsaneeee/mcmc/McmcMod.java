package io.github._1nsaneeee.mcmc;

import com.mojang.logging.LogUtils;
import io.github._1nsaneeee.mcmc.integration.IntegrationBootstrap;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.slf4j.Logger;

/**
 * Markup main mod entry point.
 * Must remain dedicated-server safe and free of direct optional-mod class references.
 */
@Mod(McmcMod.MOD_ID)
public final class McmcMod {
    public static final String MOD_ID = "markup";
    public static final Logger LOGGER = LogUtils.getLogger();

    public McmcMod(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(this::onDatapackSync);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        IntegrationBootstrap.logDetectedIntegrations();
        LOGGER.info("Markup (markup) initialized.");
    }

    private void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(RecipeType.CRAFTING, RecipeType.SMELTING);
    }
}
