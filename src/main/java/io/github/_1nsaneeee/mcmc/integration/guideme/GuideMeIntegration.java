package io.github._1nsaneeee.mcmc.integration.guideme;

import guideme.Guide;
import guideme.GuidesCommon;
import io.github._1nsaneeee.mcmc.McmcMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Registers client-side event hooks and the built-in demo GuideME book ("markup:demo_guide").
 * Only loaded when GuideME is present.
 */
public final class GuideMeIntegration {
    public static final ResourceLocation DEMO_GUIDE_ID =
            ResourceLocation.fromNamespaceAndPath(McmcMod.MOD_ID, "demo_guide");
    private static Guide demoGuide;

    private GuideMeIntegration() {
    }

    public static void registerClient() {
        if (Boolean.getBoolean("markup.devDemo") && demoGuide == null) {
            demoGuide = Guide.builder(DEMO_GUIDE_ID)
                    .folder("markup_guideme_demo")
                    .defaultNamespace(McmcMod.MOD_ID)
                    .build();
        }
        NeoForge.EVENT_BUS.addListener(GuideMeIntegration::onScreenKeyPressed);
        McmcMod.LOGGER.info("Registered GuideME client integration (McmcDoc tag + bindings takeover).");
    }

    public static void openDemoGuide() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            GuidesCommon.openGuide(mc.player, DEMO_GUIDE_ID);
        }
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
