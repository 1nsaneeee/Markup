package io.github._1nsaneeee.mcmc.render.tooltip;

import io.github._1nsaneeee.mcmc.document.layout.DocumentLayoutEngine;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.render.VanillaTextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Native Minecraft ClientTooltipComponent backed by MCMC's cached RenderTree.
 * Renders Stat lists, semantic tokens, Callouts, Boxes, and inline items/recipes
 * directly inside vanilla, JEI, EMI, FTB Quests, and inventory item tooltips.
 */
public final class McmcClientTooltipComponent implements ClientTooltipComponent {
    private static final Map<String, RenderTree> TREE_CACHE = new ConcurrentHashMap<>();
    private static volatile int lastCachedGeneration = -1;

    private final DocumentTheme theme;
    private final TextRenderBackend textBackend;
    private final RenderTree tree;
    private final int width;

    public McmcClientTooltipComponent(McmcTooltipData data) {
        this.theme = data.theme() != null ? data.theme() : DocumentTheme.DARK_HOST;
        this.textBackend = VanillaTextRenderBackend.getDefault();
        this.width = Math.max(120, data.maxWidth());
        this.tree = getOrLayout(data, this.textBackend, this.theme, this.width);
    }

    private static RenderTree getOrLayout(
            McmcTooltipData data,
            TextRenderBackend backend,
            DocumentTheme theme,
            int width
    ) {
        int gen = data.reloadGeneration();
        if (lastCachedGeneration != gen) {
            TREE_CACHE.clear();
            lastCachedGeneration = gen;
        }
        String key = gen + "|" + data.document().sourceHash() + "|" + theme.id() + "|" + backend.id() + "|" + width;
        return TREE_CACHE.computeIfAbsent(key, k -> DocumentLayoutEngine.layout(data.document(), width, backend, theme));
    }

    @Override
    public int getHeight() {
        return Math.max(10, this.tree.totalHeight() + 2);
    }

    @Override
    public int getWidth(Font font) {
        return this.width;
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        DocumentView.renderTreeStatic(graphics, font, this.textBackend, this.theme, this.tree, x, y + 1);
    }
}
