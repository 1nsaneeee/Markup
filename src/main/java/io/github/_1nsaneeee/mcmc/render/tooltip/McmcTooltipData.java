package io.github._1nsaneeee.mcmc.render.tooltip;

import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.layout.DocumentLayoutEngine;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

import java.util.Optional;

/**
 * Data payload inserted into NeoForge's RenderTooltipEvent.GatherComponents
 * to render an MCMC declarative document inside any native Minecraft item tooltip.
 */
public record McmcTooltipData(
        DocumentTheme theme,
        TextRenderBackend backend,
        RenderTree tree
) implements TooltipComponent {
    static Optional<McmcTooltipData> prepare(
            Document document, DocumentTheme theme, TextRenderBackend backend, int maxWidth, int maxHeight
    ) {
        if (document.blocks().isEmpty() || maxWidth <= 0 || maxHeight <= 0) {
            return Optional.empty();
        }
        RenderTree tree = DocumentLayoutEngine.layout(document, maxWidth, backend, theme);
        if (tree.ops().isEmpty() || tree.totalHeight() <= 0 || tree.totalHeight() + 2 > maxHeight) {
            return Optional.empty();
        }
        return Optional.of(new McmcTooltipData(theme, backend, tree));
    }

}
