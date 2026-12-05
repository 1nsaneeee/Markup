package io.github._1nsaneeee.mcmc.integration.patchouli;

import io.github._1nsaneeee.mcmc.McmcMod;
import net.minecraft.resources.ResourceLocation;
import vazkii.patchouli.client.book.ClientBookRegistry;

/**
 * Registers MCMC's custom Patchouli BookPage type ("mcmc:document").
 * Only ever loaded when Patchouli is present.
 */
public final class PatchouliIntegration {
    public static final ResourceLocation DOCUMENT_PAGE_TYPE =
            ResourceLocation.fromNamespaceAndPath(McmcMod.MOD_ID, "document");

    private PatchouliIntegration() {
    }

    public static void registerClient() {
        ClientBookRegistry.INSTANCE.pageTypes.put(DOCUMENT_PAGE_TYPE, PageMcmcDocument.class);
        McmcMod.LOGGER.info("Registered Patchouli custom page type: {}", DOCUMENT_PAGE_TYPE);
    }
}
