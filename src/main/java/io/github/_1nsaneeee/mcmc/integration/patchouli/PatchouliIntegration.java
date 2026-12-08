package io.github._1nsaneeee.mcmc.integration.patchouli;

import io.github._1nsaneeee.mcmc.McmcMod;
import net.minecraft.resources.Identifier;
import vazkii.patchouli.client.book.ClientBookRegistry;

/**
 * Registers Markup's custom Patchouli BookPage type ("markup:document").
 * Only ever loaded when Patchouli is present.
 */
public final class PatchouliIntegration {
    public static final Identifier DOCUMENT_PAGE_TYPE =
            Identifier.fromNamespaceAndPath(McmcMod.MOD_ID, "document");
    public static final Identifier DEMO_BOOK_ID =
            Identifier.fromNamespaceAndPath(McmcMod.MOD_ID, "demo_book");

    private PatchouliIntegration() {
    }

    public static void registerClient() {
        ClientBookRegistry.INSTANCE.pageTypes.put(DOCUMENT_PAGE_TYPE, PageMcmcDocument.class);
        McmcMod.LOGGER.info("Registered Patchouli custom page type: {}", DOCUMENT_PAGE_TYPE);
    }

    public static void openDemoBook() {
        ClientBookRegistry.INSTANCE.displayBookGui(DEMO_BOOK_ID, null, 0);
    }
}
