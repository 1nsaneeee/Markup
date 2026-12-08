package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Pluggable text measurement and rendering backend.
 * Defaults to Minecraft's native Font (VanillaTextRenderBackend), allowing custom pixel/TTF/SDF
 * font renderers to be swapped in globally or per DocumentView without touching layout logic.
 */
public interface TextRenderBackend {
    String id();

    int measureWidth(String text, TextStyle style, DocumentTheme theme, float scale);

    int lineHeight(DocumentTheme theme, float scale);

    void draw(
            GuiGraphicsExtractor graphics,
            String text,
            int x,
            int y,
            TextStyle style,
            DocumentTheme theme,
            int color,
            boolean dropShadow,
            float scale
    );
}
