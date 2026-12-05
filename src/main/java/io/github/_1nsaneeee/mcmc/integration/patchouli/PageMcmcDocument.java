package io.github._1nsaneeee.mcmc.integration.patchouli;

import io.github._1nsaneeee.mcmc.resource.PatchouliBindings;
import net.minecraft.client.gui.GuiGraphics;
import vazkii.patchouli.client.book.BookPage;

/**
 * Custom Patchouli BookPage type registered as "mcmc:document".
 *
 * Example Patchouli entry page JSON:
 * {
 *   "type": "mcmc:document",
 *   "document": "mcmc:demo",
 *   "theme": "mcmc:vanilla",
 *   "span": "both"
 * }
 *
 * Or inline markdown:
 * {
 *   "type": "mcmc:document",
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
        return (this.namespace != null && !this.namespace.isBlank()) ? this.namespace.trim() : "mcmc";
    }

    public boolean isSpanBoth() {
        return PatchouliBindings.parseSpanBoth(this.span);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float pticks) {
        // Rendered via GuiBookEntryMixin -> PatchouliPageTakeover so scissor & hover overlays
        // run in the un-translated book coordinate space above both pages.
    }
}
