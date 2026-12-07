package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McmcEditorFontTest {
    @Test
    void editorFontSuppressesOffsetTextShadowsWithoutChangingOtherFonts() {
        assertFalse(VanillaTextRenderBackend.shouldDrawShadow(DocumentTheme.DARK_HOST, true));
        assertTrue(VanillaTextRenderBackend.shouldDrawShadow(DocumentTheme.VANILLA, true));
        assertFalse(VanillaTextRenderBackend.shouldDrawShadow(DocumentTheme.VANILLA, false));
    }

    @Test
    void editorHeadingsUseARealWeightInsteadOfDrawingEachGlyphTwice() {
        TextStyle bold = TextStyle.PLAIN.withBold(true).withUnderline(true);
        var heading = VanillaTextRenderBackend.buildMcStyle(bold, DocumentTheme.DARK_HOST);
        var body = VanillaTextRenderBackend.buildMcStyle(TextStyle.PLAIN, DocumentTheme.DARK_HOST);
        var vanillaHeading = VanillaTextRenderBackend.buildMcStyle(bold, DocumentTheme.VANILLA);

        assertEquals("markup:editor_bold", heading.getFont().toString());
        assertFalse(heading.isBold());
        assertTrue(heading.isUnderlined());
        assertEquals("markup:editor", body.getFont().toString());
        assertTrue(vanillaHeading.isBold());
    }
}
