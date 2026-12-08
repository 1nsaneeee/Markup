package io.github._1nsaneeee.mcmc.render.tooltip;

import io.github._1nsaneeee.mcmc.render.DocumentView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

/**
 * Native Minecraft ClientTooltipComponent backed by Markup's cached RenderTree.
 * Renders Stat lists, semantic tokens, Callouts, Boxes, and inline items/recipes
 * directly inside vanilla, JEI, EMI, FTB Quests, and inventory item tooltips.
 */
public final class McmcClientTooltipComponent implements ClientTooltipComponent {
    private final McmcTooltipData data;

    public McmcClientTooltipComponent(McmcTooltipData data) {
        this.data = data;
    }

    @Override
    public int getHeight(Font font) {
        return this.data.tree().totalHeight() + 2;
    }

    @Override
    public int getWidth(Font font) {
        return this.data.tree().width();
    }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        DocumentView.renderTreeStatic(graphics, font, this.data.backend(), this.data.theme(), this.data.tree(),
                x, y + 1, this.data.contextStack());
    }
}
