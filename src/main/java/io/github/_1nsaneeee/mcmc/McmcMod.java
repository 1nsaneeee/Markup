package io.github._1nsaneeee.mcmc;

import com.mojang.logging.LogUtils;
import io.github._1nsaneeee.mcmc.integration.IntegrationBootstrap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

/**
 * MinecraftMarkCapability (MC) main mod entry point.
 * Must remain dedicated-server safe and free of direct optional-mod class references.
 */
@Mod(McmcMod.MOD_ID)
public final class McmcMod {
    public static final String MOD_ID = "mcmc";
    public static final Logger LOGGER = LogUtils.getLogger();

    public McmcMod(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::onCommonSetup);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        IntegrationBootstrap.logDetectedIntegrations();
        LOGGER.info("MinecraftMarkCapability (mcmc) P0 core initialized.");
    }
}
