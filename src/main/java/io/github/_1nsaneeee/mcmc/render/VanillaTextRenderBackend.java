package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.client.LocalFontPack;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Default TextRenderBackend backed by Minecraft's native Font (respecting player resource packs and theme.fontId).
 */
public final class VanillaTextRenderBackend implements TextRenderBackend {
    public static final VanillaTextRenderBackend INSTANCE = new VanillaTextRenderBackend();
    private static final Identifier EDITOR_FONT = Identifier.fromNamespaceAndPath("markup", "editor");
    private static final Identifier EDITOR_BOLD_FONT = Identifier.fromNamespaceAndPath("markup", "editor_bold");
    private static volatile TextRenderBackend defaultBackend = INSTANCE;

    private VanillaTextRenderBackend() {
    }

    public static TextRenderBackend getDefault() {
        return defaultBackend;
    }

    public static void setDefault(TextRenderBackend backend) {
        defaultBackend = backend != null ? backend : INSTANCE;
    }

    @Override
    public String id() {
        return "markup:vanilla_font";
    }

    @Override
    public int measureWidth(String text, TextStyle style, DocumentTheme theme, float scale) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        Font font = Minecraft.getInstance().font;
        int raw = font.width(Component.literal(text).withStyle(buildMcStyle(style, theme)));
        return Math.round(raw * scale);
    }

    @Override
    public int lineHeight(DocumentTheme theme, float scale) {
        return Math.max(9, Math.round(9 * scale));
    }

    @Override
    public void draw(
            GuiGraphicsExtractor graphics,
            String text,
            int x,
            int y,
            TextStyle style,
            DocumentTheme theme,
            int color,
            boolean dropShadow,
            float scale
    ) {
        Font font = Minecraft.getInstance().font;
        Style mcStyle = buildMcStyle(style, theme);
        MutableComponent comp = Component.literal(text).withStyle(mcStyle);
        if (style.code() && !style.bold() && !style.italic()) {
            comp = comp.withStyle(ChatFormatting.RESET).withStyle(mcStyle);
        }
        boolean drawShadow = shouldDrawShadow(theme, dropShadow);

        if (Math.abs(scale - 1.0f) > 0.01f) {
            graphics.pose().pushMatrix();
            try {
                graphics.pose().translate(x, y);
                graphics.pose().scale(scale);
                graphics.text(font, comp, 0, 0, color, drawShadow);
            } finally {
                graphics.pose().popMatrix();
            }
        } else {
            graphics.text(font, comp, x, y, color, drawShadow);
        }
    }

    private static Identifier selectedFont(DocumentTheme theme) {
        String selection = McmcClientConfig.active().defaultFont();
        return switch (selection) {
            case "markup:editor" -> EDITOR_FONT;
            case "theme" -> theme == null ? null : theme.fontId();
            default -> LocalFontPack.isLocalSelection(selection)
                    ? LocalFontPack.FONT_ID : null;
        };
    }

    static boolean shouldDrawShadow(DocumentTheme theme, boolean requested) {
        return requested && !EDITOR_FONT.equals(selectedFont(theme));
    }

    public static Style buildMcStyle(TextStyle style, DocumentTheme theme) {
        Identifier fontId = selectedFont(theme);
        // Vanilla simulates bold by drawing a second, offset copy of the glyph.
        boolean useEditorBold = style.bold() && EDITOR_FONT.equals(fontId);
        Style mcStyle = Style.EMPTY
                .withBold(style.bold() && !useEditorBold)
                .withItalic(style.italic())
                .withStrikethrough(style.strikethrough())
                .withUnderlined(style.underline());
        return fontId == null ? mcStyle : mcStyle.withFont(new FontDescription.Resource(useEditorBold ? EDITOR_BOLD_FONT : fontId));
    }
}
