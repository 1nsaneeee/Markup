package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.document.layout.DocumentLayoutEngine;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ItemTooltipTakeoverHandlerTest {
    private static final DocumentParser PARSER = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
    private static final TextRenderBackend FONT = new TextRenderBackend() {
        public String id() { return "test"; }
        public int measureWidth(String text, TextStyle style, DocumentTheme theme, float scale) { return text.length() * 6; }
        public int lineHeight(DocumentTheme theme, float scale) { return 9; }
        public void draw(GuiGraphicsExtractor graphics, String text, int x, int y, TextStyle style,
                         DocumentTheme theme, int color, boolean shadow, float scale) {
            throw new AssertionError("Preparation should not draw");
        }
    };

    @Test
    void responsiveRowsAlignDrawingAndHitsAndWrapAtTheViewportEdge() {
        var doc = PARSER.parse("""
                <Row align="center" justify="space-between" gap="4" wrap="true">
                  <Box width="45" pad="0" minHeight="20" bg="#FFFF00" link="local:a" />
                  <Box width="40" pad="0" minHeight="40" bg="#FFFFFF" link="local:b" />
                </Row>
                """);
        var wide = DocumentLayoutEngine.layout(doc, 110, FONT, DocumentTheme.VANILLA);
        assertEquals(10, wide.ops().getFirst().y());
        assertEquals(10, wide.hits().getFirst().y());
        assertEquals(70, wide.hits().getLast().x());
        var narrow = DocumentLayoutEngine.layout(doc, 65, FONT, DocumentTheme.VANILLA);
        assertEquals(24, narrow.hits().getLast().y());
        assertEquals(64, narrow.totalHeight());
    }

    @Test
    void columnsRespectGrowthCapsAndRedistributeSpace() {
        var doc = PARSER.parse("""
                <Row gap="0">
                  <Column minWidth="20" grow="1" maxWidth="30" link="a">A</Column>
                  <Column minWidth="20" grow="2" link="b">B</Column>
                </Row>
                """);
        var tree = DocumentLayoutEngine.layout(doc, 100, FONT, DocumentTheme.VANILLA);
        assertEquals(30, tree.hits().getFirst().width());
        assertEquals(70, tree.hits().getLast().width());
    }

    @Test
    void doesNotPrepareInvisibleCardsOrCardsThatExceedHeightLimit() {
        for (String source : List.of("", " \n", "<Unknown />", "<Box />")) {
            assertTrue(prepare(source, 100).isEmpty(), source);
        }
        assertTrue(prepare("One\n\nTwo\n\nThree", 24).isEmpty());
        assertTrue(prepare("Visible <Unknown />", 100).isPresent());
    }

    @Test
    void wrapsInlineItemsUsingTheSameSpacingAsDrawing() {
        var document = PARSER.parse("abcdefgh <Item id=\"minecraft:stone\" /><Item id=\"minecraft:stone\" />");
        var tree = DocumentLayoutEngine.layout(document, 81, FONT, DocumentTheme.VANILLA);
        var items = tree.ops().stream()
                .filter(RenderTree.DrawOp.ItemDraw.class::isInstance)
                .map(RenderTree.DrawOp.ItemDraw.class::cast)
                .toList();
        assertEquals(2, items.size());
        assertTrue(items.getLast().y() > items.getFirst().y());
        assertTrue(items.stream().allMatch(item -> item.y() >= 0 && item.x() + 16 <= tree.width()));
    }

    @Test
    void wrapsLongUnicodeWordsWithoutBreakingGraphemes() {
        String grapheme = "👩‍🚀";
        var tree = DocumentLayoutEngine.layout(PARSER.parse(grapheme.repeat(4)), 60, FONT, DocumentTheme.VANILLA);
        var runs = tree.ops().stream()
                .filter(RenderTree.DrawOp.TextRun.class::isInstance)
                .map(RenderTree.DrawOp.TextRun.class::cast)
                .map(RenderTree.DrawOp.TextRun::text)
                .toList();
        assertEquals(java.util.Collections.nCopies(4, grapheme), runs);
    }

    @Test
    void unavailableRecipesUseTheirFallbackInBlockAndInlineLayout() {
        var source = """
                <Recipe id="test:unavailable"><Fallback>No recipe</Fallback></Recipe>

                This <Recipe id="test:unavailable"><Fallback>has no data</Fallback></Recipe> yet.

                <Recipe id="test:hidden_block"><Fallback /></Recipe>

                (<Recipe id="test:hidden_inline"><Fallback /></Recipe>)
                """;
        var tree = DocumentLayoutEngine.layout(PARSER.parse(source), 175, FONT, DocumentTheme.VANILLA);
        var text = tree.ops().stream()
                .filter(RenderTree.DrawOp.TextRun.class::isInstance)
                .map(RenderTree.DrawOp.TextRun.class::cast)
                .map(RenderTree.DrawOp.TextRun::text)
                .reduce("", String::concat);
        assertTrue(text.contains("No recipe"), text);
        assertTrue(text.contains("This has no data yet."), text);
        assertTrue(text.endsWith("()"), text);
        assertFalse(text.contains("Recipe unavailable"), text);
    }

    @Test
    void bareUnavailableRecipesShowTheirIdsInBlockAndInlineLayout() {
        var source = """
                <Recipe id="test:missing_block" />

                See <Recipe id="test:missing_inline" /> for details.
                """;
        var tree = DocumentLayoutEngine.layout(PARSER.parse(source), 220, FONT, DocumentTheme.VANILLA);
        String text = tree.ops().stream()
                .filter(RenderTree.DrawOp.TextRun.class::isInstance)
                .map(RenderTree.DrawOp.TextRun.class::cast)
                .map(RenderTree.DrawOp.TextRun::text)
                .reduce("", String::concat);

        assertTrue(text.contains("Recipe unavailable: test:missing_block"), text);
        assertTrue(text.contains("See Recipe unavailable: test:missing_inline for details."), text);
    }

    @Test
    void failurePreservesEveryOriginalEntryEvenWhenShiftHintIsConfigured() {
        var original = List.<Either<FormattedText, TooltipComponent>>of(Either.left(Component.literal("Original")),
                Either.right(new TooltipComponent() {}));
        for (boolean shiftDown : List.of(false, true)) {
            var entries = new ArrayList<>(original);
            ItemTooltipTakeoverHandler.apply(entries, binding(ItemTooltipBindings.Mode.REPLACE, true),
                    shiftDown, Optional.empty());
            assertEquals(original, entries);
        }
    }

    @Test
    void validCardHonorsAppendReplaceAndShift() {
        var original = Either.<FormattedText, TooltipComponent>left(Component.literal("Original"));
        var card = prepare("Card", 100).orElseThrow();
        var entries = new ArrayList<>(List.of(original));

        ItemTooltipTakeoverHandler.apply(entries, binding(ItemTooltipBindings.Mode.REPLACE, true),
                false, Optional.of(card));
        assertEquals(List.of(original, Either.left(Component.literal("Expand")
                .withStyle(net.minecraft.ChatFormatting.DARK_GRAY, net.minecraft.ChatFormatting.ITALIC))), entries);

        entries = new ArrayList<>(List.of(original));
        ItemTooltipTakeoverHandler.apply(entries, binding(ItemTooltipBindings.Mode.APPEND, false),
                false, Optional.of(card));
        assertEquals(List.of(original, Either.right(card)), entries);

        ItemTooltipTakeoverHandler.apply(entries, binding(ItemTooltipBindings.Mode.REPLACE, true),
                true, Optional.of(card));
        assertEquals(List.of(Either.right(card)), entries);
    }

    private static Optional<McmcTooltipData> prepare(String source, int height) {
        return McmcTooltipData.prepare(PARSER.parse(source), DocumentTheme.VANILLA, FONT, 175, height);
    }

    private static ItemTooltipBindings.BindingEntry binding(ItemTooltipBindings.Mode mode, boolean shift) {
        return new ItemTooltipBindings.BindingEntry("local:card", "markup:vanilla", "local", mode, 175, shift, "Expand");
    }
}
