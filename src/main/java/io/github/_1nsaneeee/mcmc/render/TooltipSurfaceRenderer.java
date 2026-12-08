package io.github._1nsaneeee.mcmc.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Pluggable tooltip surface/frame renderer.
 * Default implementation renders Minecraft's vanilla dark-purple pixel tooltip box;
 * future optional integrations (e.g. Jade) can supply their own surface renderer here.
 */
@FunctionalInterface
public interface TooltipSurfaceRenderer {
    void renderSurface(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean pointerOnLeft, int pointerY);
}
