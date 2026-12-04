package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DocumentParserTest {
    private static final Set<String> KNOWN_ITEMS = Set.of(
            "minecraft:furnace",
            "minecraft:iron_ingot",
            "minecraft:coal",
            "minecraft:diamond_pickaxe"
    );

    private DocumentParser createParser() {
        return new DocumentParser(BuiltinComponents.createDefaultRegistry(), KNOWN_ITEMS::contains);
    }

    @Test
    void pureItemCarrierHasNoImplicitFrameOrTooltip() {
        Document doc = createParser().parse("制作 <Item id=\"minecraft:furnace\" /> 即可。");
        assertEquals(1, doc.blocks().size());
        BlockNode.Paragraph p = assertInstanceOf(BlockNode.Paragraph.class, doc.blocks().getFirst());
        InlineNode.Item item = p.children().stream()
                .filter(InlineNode.Item.class::isInstance)
                .map(InlineNode.Item.class::cast)
                .findFirst()
                .orElseThrow();

        assertEquals("minecraft:furnace", item.itemId());
        assertEquals(1, item.count());
        assertFalse(item.slotFrame(), "Inline item should not draw a slot frame by default");
        assertNull(item.hover(), "Pure item carrier must not bind implicit tooltip or recipe");
    }

    @Test
    void orthogonalTooltipWrapsItemTriggerWithScaledRecipeContent() {
        String md = "<Tooltip><Trigger><Item id=\"minecraft:furnace\" /></Trigger>"
                + "<Content><Recipe id=\"minecraft:furnace\" scale=\"0.85\" /></Content></Tooltip>";
        Document doc = createParser().parse(md);
        assertEquals(1, doc.blocks().size());
        BlockNode.Paragraph p = assertInstanceOf(BlockNode.Paragraph.class, doc.blocks().getFirst());
        InlineNode.Group group = assertInstanceOf(InlineNode.Group.class, p.children().getFirst());

        InlineNode.Item triggerItem = assertInstanceOf(InlineNode.Item.class, group.children().getFirst());
        assertEquals("minecraft:furnace", triggerItem.itemId());
        assertNull(triggerItem.hover());

        HoverAttachment.DocumentTooltip dt = assertInstanceOf(HoverAttachment.DocumentTooltip.class, group.hover());
        assertEquals(1, dt.blocks().size());
        BlockNode.RecipeBlock recipe = assertInstanceOf(BlockNode.RecipeBlock.class, dt.blocks().getFirst());
        assertEquals("minecraft:furnace", recipe.recipeId());
        assertEquals(0.85f, recipe.scale(), 0.001f);
    }

    @Test
    void spanAttachesRecipeAndItemTooltipsToProse() {
        String md = "查看 <Span tooltip=\"recipe:minecraft:furnace@0.75\">熔炉配方</Span> 与 <Span tooltip=\"item:minecraft:diamond_pickaxe\">钻石镐</Span>。";
        Document doc = createParser().parse(md);
        BlockNode.Paragraph p = assertInstanceOf(BlockNode.Paragraph.class, doc.blocks().getFirst());

        var groups = p.children().stream()
                .filter(InlineNode.Group.class::isInstance)
                .map(InlineNode.Group.class::cast)
                .toList();
        assertEquals(2, groups.size());

        HoverAttachment.RecipeTooltip rt = assertInstanceOf(HoverAttachment.RecipeTooltip.class, groups.get(0).hover());
        assertEquals("minecraft:furnace", rt.recipeId());
        assertEquals(0.75f, rt.scale(), 0.001f);

        HoverAttachment.ItemTooltip it = assertInstanceOf(HoverAttachment.ItemTooltip.class, groups.get(1).hover());
        assertEquals("minecraft:diamond_pickaxe", it.itemId());
    }

    @Test
    void supportsBothBlockAndInlineRecipesWithScale() {
        String md = """
                行内配方 <Recipe id="minecraft:iron_ingot_from_smelting_raw_iron" scale="0.6" /> 结束。

                <Recipe id="minecraft:furnace" scale="1.25" />
                """;
        Document doc = createParser().parse(md);
        assertEquals(2, doc.blocks().size());

        BlockNode.Paragraph p = assertInstanceOf(BlockNode.Paragraph.class, doc.blocks().get(0));
        InlineNode.InlineRecipe inlineRecipe = p.children().stream()
                .filter(InlineNode.InlineRecipe.class::isInstance)
                .map(InlineNode.InlineRecipe.class::cast)
                .findFirst()
                .orElseThrow();
        assertEquals(0.6f, inlineRecipe.scale(), 0.001f);

        BlockNode.RecipeBlock blockRecipe = assertInstanceOf(BlockNode.RecipeBlock.class, doc.blocks().get(1));
        assertEquals("minecraft:furnace", blockRecipe.recipeId());
        assertEquals(1.25f, blockRecipe.scale(), 0.001f);
    }

    @Test
    void unknownTagUsesFallbackOrIgnoresWithZeroSpace() {
        String md = """
                <FuturePonderScene src="demo:reactor.nbt">
                <Fallback>
                降级说明文字
                </Fallback>
                </FuturePonderScene>

                <SilentUnknownTag foo="bar" />
                """;
        Document doc = createParser().parse(md);
        assertEquals(1, doc.blocks().size(), "Unknown tag without Fallback must be ignored with zero layout blocks");
        BlockNode.Paragraph fallbackP = assertInstanceOf(BlockNode.Paragraph.class, doc.blocks().getFirst());
        assertTrue(fallbackP.children().getFirst() instanceof InlineNode.TextSpan ts && ts.text().contains("降级说明文字"));
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("UNKNOWN_COMPONENT")));
    }

    @Test
    void missingItemTriggersInlineFallbackAndFencedCodeKeepsRawTags() {
        String md = """
                缺失物品：<Item id="modpack:missing_item"><Fallback>替代文本</Fallback></Item>

                ```xml
                <Item id="minecraft:furnace" />
                ```
                """;
        Document doc = createParser().parse(md);
        assertEquals(2, doc.blocks().size());

        BlockNode.Paragraph p = assertInstanceOf(BlockNode.Paragraph.class, doc.blocks().get(0));
        boolean hasFallbackText = p.children().stream()
                .filter(InlineNode.TextSpan.class::isInstance)
                .map(InlineNode.TextSpan.class::cast)
                .anyMatch(ts -> ts.text().contains("替代文本"));
        assertTrue(hasFallbackText);
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("UNKNOWN_ITEM_ID")));

        BlockNode.CodeBlock code = assertInstanceOf(BlockNode.CodeBlock.class, doc.blocks().get(1));
        assertTrue(code.literal().contains("<Item id=\"minecraft:furnace\" />"));
    }

    @Test
    void inlineBacktickCodeWithSameTagNameDoesNotBreakCalloutOrFollowingTable() {
        String md = """
                <Callout type="tip">
                在 `<Callout>` 中可自由嵌套 **Markdown** 与行内物品 <Item id="minecraft:coal" count="8" tooltip="item" />。
                </Callout>

                | 场景 | 状态 |
                | --- | --- |
                | 表格 | OK |
                """;
        Document doc = createParser().parse(md);
        assertEquals(2, doc.blocks().size(), "Callout and following GFM table must be separate top-level blocks");

        BlockNode.Callout callout = assertInstanceOf(BlockNode.Callout.class, doc.blocks().get(0));
        assertEquals("tip", callout.type());
        assertEquals(1, callout.children().size());
        BlockNode.Paragraph innerP = assertInstanceOf(BlockNode.Paragraph.class, callout.children().getFirst());
        assertTrue(innerP.children().stream().anyMatch(n -> n instanceof InlineNode.TextSpan ts && ts.style().code() && ts.text().equals("<Callout>")));

        BlockNode.Table table = assertInstanceOf(BlockNode.Table.class, doc.blocks().get(1));
        assertEquals(1, table.headerRows().size());
        assertEquals(1, table.bodyRows().size());
    }

    @Test
    void rejectsDtdAndRecoversFromMalformedTagsWithoutCrashing() {
        String md = """
                <!DOCTYPE foo [ <!ENTITY xxe "evil"> ]>
                <Callout type="tip">
                正常提示 **加粗**
                """;
        Document doc = createParser().parse(md);
        assertFalse(doc.blocks().isEmpty());
        assertFalse(doc.diagnostics().isEmpty());
    }
}
