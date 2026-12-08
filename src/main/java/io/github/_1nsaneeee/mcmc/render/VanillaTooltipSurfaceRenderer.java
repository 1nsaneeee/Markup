package io.github._1nsaneeee.mcmc.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Default EMI/JEI-inspired compact vanilla stone card surface for rich tooltip bubbles (recipes & rich previews).
 * Future optional integrations (e.g. Jade) can replace this via TooltipSurfaceRenderer.
 */
public final class VanillaTooltipSurfaceRenderer implements TooltipSurfaceRenderer {
    public static final VanillaTooltipSurfaceRenderer INSTANCE = new VanillaTooltipSurfaceRenderer();

    private static final int OUTER_BORDER = 0xFF000000;
    private static final int SURFACE_BG = 0xFFC6C6C6;
    private static final int BEVEL_LIGHT = 0xFFFFFFFF;
    private static final int BEVEL_DARK = 0xFF555555;

    private VanillaTooltipSurfaceRenderer() {
    }

    @Override
    public void renderSurface(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean pointerOnLeft, int pointerY) {
        int left = x - 3;
        int top = y - 3;
        int right = x + width + 3;
        int bottom = y + height + 3;

        // Crisp 1px vanilla GUI outer frame with 1px cut corners
        graphics.fill(left + 1, top, right - 1, top + 1, OUTER_BORDER);
        graphics.fill(left + 1, bottom - 1, right - 1, bottom, OUTER_BORDER);
        graphics.fill(left, top + 1, left + 1, bottom - 1, OUTER_BORDER);
        graphics.fill(right - 1, top + 1, right, bottom - 1, OUTER_BORDER);

        // Main EMI/JEI-style vanilla stone surface
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, SURFACE_BG);

        // 2px inset bevel (white top/left, dark gray bottom/right)
        graphics.fill(left + 1, top + 1, right - 2, top + 3, BEVEL_LIGHT);
        graphics.fill(left + 1, top + 1, left + 3, bottom - 2, BEVEL_LIGHT);
        graphics.fill(left + 2, bottom - 3, right - 1, bottom - 1, BEVEL_DARK);
        graphics.fill(right - 3, top + 2, right - 1, bottom - 1, BEVEL_DARK);

        // Subtle pixel speech pointer connecting to left trigger
        if (pointerOnLeft && pointerY >= top + 5 && pointerY <= bottom - 5) {
            graphics.fill(left - 3, pointerY - 1, left, pointerY + 2, OUTER_BORDER);
            graphics.fill(left - 4, pointerY, left - 3, pointerY + 1, OUTER_BORDER);
            graphics.fill(left - 2, pointerY, left + 2, pointerY + 1, SURFACE_BG);
            graphics.fill(left - 1, pointerY - 1, left + 1, pointerY, BEVEL_LIGHT);
        }
    }
}
