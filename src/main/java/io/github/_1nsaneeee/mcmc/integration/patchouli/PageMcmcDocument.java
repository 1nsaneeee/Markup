package io.github._1nsaneeee.mcmc.integration.patchouli;

import io.github._1nsaneeee.mcmc.resource.PatchouliBindings;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import vazkii.patchouli.client.book.BookPage;

/**
 * Custom Patchouli BookPage type registered as "markup:document".
 *
 * Example Patchouli entry page JSON:
 * {
 *   "type": "markup:document",
 *   "document": "markup:demo",
 *   "theme": "markup:vanilla",
 *   "span": "both"
 * }
 *
 * Or inline markdown:
 * {
 *   "type": "markup:document",
 *   "markdown": "# Title\n\nContent with <Item id=\"minecraft:furnace\" tooltip=\"item\" />"
 * }
 */
public final class PageMcmcDocument extends BookPage {
    public String document;
    public String resource;
    public String markdown;
    public String theme;
    public String namespace;
    public String span;

    public String resolvedResourceId() {
        if (this.document != null && !this.document.isBlank()) {
            return this.document.trim();
        }
        if (this.resource != null && !this.resource.isBlank()) {
            return this.resource.trim();
        }
        return null;
    }

    public String resolvedInlineMarkdown() {
        return this.markdown != null ? this.markdown : "";
    }

    public String resolvedThemeId() {
        return (this.theme != null && !this.theme.isBlank()) ? this.theme.trim() : null;
    }

    public String resolvedNamespace() {
        return (this.namespace != null && !this.namespace.isBlank()) ? this.namespace.trim() : "markup";
    }

    public boolean isSpanBoth() {
        return PatchouliBindings.parseSpanBoth(this.span);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float pticks) {
        // Rendered via GuiBookEntryMixin -> PatchouliPageTakeover so scissor & hover overlays
        // run in the un-translated book coordinate space above both pages.
    }
}
