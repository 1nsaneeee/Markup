package io.github._1nsaneeee.mcmc.render.tooltip;

import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.layout.DocumentLayoutEngine;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Data payload inserted into NeoForge's RenderTooltipEvent.GatherComponents
 * to render an Markup declarative document inside any native Minecraft item tooltip.
 */
public record McmcTooltipData(
        DocumentTheme theme,
        TextRenderBackend backend,
        RenderTree tree,
        ItemStack contextStack
) implements TooltipComponent {
    public McmcTooltipData(DocumentTheme theme, TextRenderBackend backend, RenderTree tree) {
        this(theme, backend, tree, null);
    }

    /** Attach only to an emitted card. Cached layouts never hold an ItemStack. */
    McmcTooltipData withStack(ItemStack stack) {
        return new McmcTooltipData(theme, backend, tree, stack);
    }

    static Optional<McmcTooltipData> prepare(
            Document document, DocumentTheme theme, TextRenderBackend backend, int maxWidth, int maxHeight
    ) {
        if (document.blocks().isEmpty() || maxWidth <= 0 || maxHeight <= 0) {
            return Optional.empty();
        }
        DocumentTheme compactTheme = theme.compactForTooltip();
        RenderTree tree = DocumentLayoutEngine.layout(document, maxWidth, backend, compactTheme);
        // Allow up to 8px tolerance for hanging CJK/closing punctuation at line ends.
        int contentW = tree.contentWidth(backend, compactTheme);
        if (contentW > maxWidth + 8 || tree.totalHeight() + 2 > maxHeight
                || !tree.hasVisibleContent()) {
            return Optional.empty();
        }
        return Optional.of(new McmcTooltipData(compactTheme, backend, tree));
    }

}
