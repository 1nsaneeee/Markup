package io.github._1nsaneeee.mcmc.render.tooltip;

import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * Data payload inserted into NeoForge's RenderTooltipEvent.GatherComponents
 * to render an MCMC declarative document inside any native Minecraft item tooltip.
 */
public record McmcTooltipData(
        Document document,
        DocumentTheme theme,
        int maxWidth,
        int reloadGeneration
) implements TooltipComponent {
}
