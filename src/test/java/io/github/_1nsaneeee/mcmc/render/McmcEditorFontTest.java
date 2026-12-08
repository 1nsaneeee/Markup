package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import org.junit.jupiter.api.AfterEach;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McmcEditorFontTest {
    @AfterEach
    void resetPreferences() {
        McmcClientConfig.setActive(null);
    }

    @Test
    void playerCanChooseEditorFontEvenForVanillaTheme() {
        McmcClientConfig.setActive(McmcClientConfig.parseJson("{\"defaultFont\":\"markup:editor\"}"));
        var body = VanillaTextRenderBackend.buildMcStyle(TextStyle.PLAIN, DocumentTheme.VANILLA);
        assertEquals(new FontDescription.Resource(Identifier.parse("markup:editor")), body.getFont());
    }
    @Test
    void darkQuestThemeUsesTheSameFontAsVanillaByDefault() {
        var vanilla = VanillaTextRenderBackend.buildMcStyle(TextStyle.PLAIN, DocumentTheme.VANILLA);
        var quest = VanillaTextRenderBackend.buildMcStyle(TextStyle.PLAIN, DocumentTheme.DARK_HOST);
        assertEquals(vanilla.getFont(), quest.getFont());
    }
    @Test
    void editorFontSuppressesOffsetTextShadowsWithoutChangingOtherFonts() {
        McmcClientConfig.setActive(McmcClientConfig.parseJson("{\"defaultFont\":\"theme\"}"));
        assertFalse(VanillaTextRenderBackend.shouldDrawShadow(DocumentTheme.DARK_HOST, true));
        assertTrue(VanillaTextRenderBackend.shouldDrawShadow(DocumentTheme.VANILLA, true));
        assertFalse(VanillaTextRenderBackend.shouldDrawShadow(DocumentTheme.VANILLA, false));
    }

    @Test
    void editorHeadingsUseARealWeightInsteadOfDrawingEachGlyphTwice() {
        McmcClientConfig.setActive(McmcClientConfig.parseJson("{\"defaultFont\":\"theme\"}"));
        TextStyle bold = TextStyle.PLAIN.withBold(true).withUnderline(true);
        var heading = VanillaTextRenderBackend.buildMcStyle(bold, DocumentTheme.DARK_HOST);
        var body = VanillaTextRenderBackend.buildMcStyle(TextStyle.PLAIN, DocumentTheme.DARK_HOST);
        var vanillaHeading = VanillaTextRenderBackend.buildMcStyle(bold, DocumentTheme.VANILLA);

        assertEquals(new FontDescription.Resource(Identifier.parse("markup:editor_bold")), heading.getFont());
        assertFalse(heading.isBold());
        assertTrue(heading.isUnderlined());
        assertEquals(new FontDescription.Resource(Identifier.parse("markup:editor")), body.getFont());
        assertTrue(vanillaHeading.isBold());
    }
}
