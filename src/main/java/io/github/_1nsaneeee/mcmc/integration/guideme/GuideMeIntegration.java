package io.github._1nsaneeee.mcmc.integration.guideme;

import io.github._1nsaneeee.mcmc.McmcMod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Registers client-side event hooks for GuideME integration (keyboard dispatch for JEI R/U/A).
 * Only loaded when GuideME is present.
 */
public final class GuideMeIntegration {
    private GuideMeIntegration() {
    }

    public static void registerClient() {
        NeoForge.EVENT_BUS.addListener(GuideMeIntegration::onScreenKeyPressed);
        McmcMod.LOGGER.info("Registered GuideME client integration (McmcDoc tag + bindings takeover).");
    }

    private static void onScreenKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (GuideMePageTakeover.onScreenKeyPressed(
                event.getScreen(),
                event.getKeyCode(),
                event.getScanCode(),
                event.getModifiers()
        )) {
            event.setCanceled(true);
        }
    }
}
