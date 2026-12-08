package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.client.LocalFontPack;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * Default TextRenderBackend backed by Minecraft's native Font (respecting player resource packs and the
 * configured {@code defaultFont} preference; theme fonts only apply when {@code defaultFont} is {@code theme}).
 */
public final class VanillaTextRenderBackend implements TextRenderBackend {
    public static final VanillaTextRenderBackend INSTANCE = new VanillaTextRenderBackend();
    private static final ResourceLocation EDITOR_FONT = ResourceLocation.fromNamespaceAndPath("markup", "editor");
    private static final ResourceLocation EDITOR_BOLD_FONT = ResourceLocation.fromNamespaceAndPath("markup", "editor_bold");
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
            GuiGraphics graphics,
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
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(x, y, 0);
                graphics.pose().scale(scale, scale, 1.0f);
                graphics.drawString(font, comp, 0, 0, color, drawShadow);
            } finally {
                graphics.pose().popPose();
            }
        } else {
            graphics.drawString(font, comp, x, y, color, drawShadow);
        }
    }

    static boolean shouldDrawShadow(DocumentTheme theme, boolean requested) {
        return requested && !EDITOR_FONT.equals(selectedFont(theme));
    }

    public static Style buildMcStyle(TextStyle style, DocumentTheme theme) {
        ResourceLocation fontId = selectedFont(theme);
        // Vanilla simulates bold by drawing a second, offset copy of the glyph.
        boolean useEditorBold = style.bold() && EDITOR_FONT.equals(fontId);
        Style mcStyle = Style.EMPTY
                .withBold(style.bold() && !useEditorBold)
                .withItalic(style.italic())
                .withStrikethrough(style.strikethrough())
                .withUnderlined(style.underline());
        return fontId == null ? mcStyle : mcStyle.withFont(useEditorBold ? EDITOR_BOLD_FONT : fontId);
    }

    /**
     * Resolves the document font from the player's {@code defaultFont} preference:
     * {@code markup:editor} uses the bundled monospace font, {@code theme} keeps the page theme's font,
     * {@code local:<name>.ttf} uses the selected local font pack, anything else follows Minecraft.
     */
    private static ResourceLocation selectedFont(DocumentTheme theme) {
        String selection = McmcClientConfig.active().defaultFont();
        return switch (selection) {
            case "markup:editor" -> EDITOR_FONT;
            case "theme" -> theme == null ? null : theme.fontId();
            default -> LocalFontPack.isLocalSelection(selection) ? LocalFontPack.FONT_ID : null;
        };
    }
}
