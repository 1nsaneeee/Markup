package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.semantic.SemanticTokenRegistry;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.Map;
import java.util.Optional;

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
    void boldItemKeepsFollowingTextBoldAndEscapedItemStaysLiteral() {
        var doc = createParser().parse("**<Item id=\"minecraft:furnace\" /> 粗体文字** 与 \\<Item id=\"minecraft:coal\" />");
        assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
        var children = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst()).children();
        assertEquals(1, children.stream().filter(InlineNode.Item.class::isInstance).count());
        assertEquals("minecraft:furnace", assertInstanceOf(InlineNode.Item.class, children.getFirst()).itemId());
        var bold = assertInstanceOf(InlineNode.TextSpan.class, children.get(1));
        assertEquals(" 粗体文字", bold.text());
        assertTrue(bold.style().bold());
        assertTrue(children.stream().anyMatch(n -> n instanceof InlineNode.TextSpan t
                && !t.style().bold() && t.text().contains("<Item id=\"minecraft:coal\" />")));
    }

    @Test
    void escapedClosingTagDoesNotEndTheSurroundingBlock() {
        var doc = createParser().parse("""
                <Box>
                A literal \\</Box> inside.

                Still inside.
                </Box>
                """);
        assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
        assertEquals(1, doc.blocks().size());
        var box = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        assertEquals(2, box.children().size());
        assertTrue(box.children().getFirst().toString().contains("A literal </Box> inside."));
    }

    @Test
    void fifthNestedIncludeUsesItsFallbackAndLeavesTheCallerUsable() {
        var requested = new java.util.ArrayList<String>();
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), KNOWN_ITEMS::contains,
                VariableStore.EMPTY, SemanticTokenRegistry.EMPTY, id -> {
                    requested.add(id);
                    int n = Integer.parseInt(id.substring("shared:row".length()));
                    String body = n == 4 ? "<Include src=\"row5\"><Fallback>Depth fallback</Fallback></Include>"
                            : n == 5 ? "Too deep" : "<Include src=\"row" + (n + 1) + "\" />";
                    return Optional.of("<Template>\n" + body + "\n</Template>");
                });
        var doc = parser.parse("<Include src=\"shared:row1\" />\n\nAfter", "local");
        assertEquals(java.util.List.of("shared:row1", "shared:row2", "shared:row3", "shared:row4"), requested);
        assertEquals(java.util.List.of("INCLUDE_LIMIT"), doc.diagnostics().stream().map(d -> d.code()).toList());
        assertTrue(doc.blocks().getFirst().toString().contains("Depth fallback"));
        assertTrue(doc.blocks().getLast().toString().contains("After"));
    }

    @Test
    void templateArgumentsAreTypedDataAndNeverParsedAsMarkupOrArithmetic() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), KNOWN_ITEMS::contains,
                VariableStore.EMPTY, SemanticTokenRegistry.EMPTY, id -> Optional.of("""
                        <Template params="label:text, value:int">
                        {{ param.label }}: {{ param.value }}
                        </Template>
                        """));
        var doc = parser.parse("""
                <Include src="row" label="&lt;Item id='minecraft:furnace' /&gt;" value="7" />

                <Include src="row" label="unused" value="3+4"><Fallback>Invalid value</Fallback></Include>
                """);
        var row = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
        assertEquals(1, row.children().size());
        assertEquals("<Item id='minecraft:furnace' />: 7", assertInstanceOf(InlineNode.TextSpan.class, row.children().getFirst()).text());
        assertEquals(java.util.List.of("INVALID_TEMPLATE_PARAMETER"), doc.diagnostics().stream().map(d -> d.code()).toList());
        assertTrue(doc.blocks().getLast().toString().contains("Invalid value"));
    }

    @Test
    void rendersPerItemValuesWithoutReinterpretingMarkup() {
        var source = """
                Name: {{ item.name }}

                <Stat value="{{ item.durability }}" unit="HP" />
                """;
        var parser = createParser();
        var literal = new TypedValue.TextVal("<Item id=\"minecraft:furnace\" />");
        var full = parser.parse(source, "mcmc", Map.of("item.durability", new TypedValue.IntVal(100), "item.name", literal));
        var used = parser.parse(source, "mcmc", Map.of("item.durability", new TypedValue.IntVal(7), "item.name", literal));
        assertTrue(full.diagnostics().isEmpty());
        assertTrue(used.diagnostics().isEmpty());
        assertTrue(assertInstanceOf(InlineNode.TextSpan.class,
                assertInstanceOf(BlockNode.Flow.class, used.blocks().getFirst()).children().getFirst()).text().contains("<Item"));
        assertTrue(full.blocks().getLast().toString().contains("100 HP"));
        assertTrue(used.blocks().getLast().toString().contains("7 HP"));
        assertNotEquals(full.sourceHash(), used.sourceHash());
    }

    @Test
    void includesTypedReusableFragmentsAndRestoresTheCallingScope() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), KNOWN_ITEMS::contains,
                VariableStore.EMPTY, SemanticTokenRegistry.EMPTY,
                id -> id.equals("pack:card") ? Optional.of("""
                        <Template params="label:text, count:int" default-count="9">
                        {{ param.label }}: <Stat value="{{ param.count }}" />
                        </Template>
                        """) : Optional.empty());
        var source = """
                <Include src="pack:card" label="Current" count="{{ item.durability }}" />

                <Include src="pack:card" label="Default" />

                Outside: {{ param.count }}
                """;
        var doc = parser.parse(source, "local", Map.of("item.durability", new TypedValue.IntVal(3)));
        assertEquals(3, doc.blocks().size());
        assertTrue(doc.blocks().get(0).toString().contains("text=3,"));
        assertTrue(doc.blocks().get(1).toString().contains("text=9,"));
        assertEquals(java.util.List.of("UNDEFINED_VARIABLE"), doc.diagnostics().stream().map(d -> d.code()).toList());
    }

    @Test
    void detectsTemplateCyclesAndUsesIncludeFallback() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), KNOWN_ITEMS::contains,
                VariableStore.EMPTY, SemanticTokenRegistry.EMPTY,
                id -> Optional.of("<Template><Include src=\"loop\"><Fallback>Cycle fallback</Fallback></Include></Template>"));
        var doc = parser.parse("<Include src=\"loop\" />", "local");
        assertTrue(doc.blocks().toString().contains("Cycle fallback"));
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("INCLUDE_CYCLE")));
    }

    @Test
    void keepsEmphasisAndLinkAcrossAnInlineComponent() {
        var source = "[**Before <Item id=\"minecraft:furnace\" /> after**](mcmc:demo)";
        var flow = assertInstanceOf(BlockNode.Flow.class, createParser().parse(source).blocks().getFirst());
        assertEquals("Before ", assertInstanceOf(InlineNode.TextSpan.class, flow.children().get(0)).text());
        var group = assertInstanceOf(InlineNode.Group.class, flow.children().get(1));
        assertInstanceOf(InlineNode.Item.class, group.children().getFirst());
        assertEquals(new ClickAttachment.DocumentLink("mcmc:demo"), group.click());
        var text = assertInstanceOf(InlineNode.TextSpan.class, flow.children().get(2));
        assertEquals(" after", text.text());
        assertTrue(text.style().bold());
    }

    @Test
    void namespacedInlineComponentsWorkInsideOrdinaryProse() {
        var registry = BuiltinComponents.createDefaultRegistry();
        registry.registerInline("Pack:Card", (tag, style, ctx) ->
                Optional.of(new InlineNode.TextSpan("card", style)));
        var flow = assertInstanceOf(BlockNode.Flow.class,
                new DocumentParser(registry, KNOWN_ITEMS::contains).parse("a <Pack:Card /> b").blocks().getFirst());
        assertEquals("card", assertInstanceOf(InlineNode.TextSpan.class, flow.children().get(1)).text());
    }

    @Test
    void rejectsAmbiguousRegistrationsInTheSameCategory() {
        var registry = BuiltinComponents.createDefaultRegistry();
        assertThrows(IllegalArgumentException.class, () -> registry.registerInline("Item",
                (tag, style, ctx) -> Optional.of(new InlineNode.TextSpan("replacement", style))));
        assertTrue(registry.getInlineFactory("Item").isPresent());
    }

    @Test
    void preservesEscapedAndIndentedTagLiteralsBesideRealTags() {
        var doc = createParser().parse("""
                    <Item id="minecraft:furnace" />

                &lt;Item id="minecraft:furnace" /&gt; and <Item id="minecraft:coal" />
                """);
        assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        var flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getLast());
        assertEquals(1, flow.children().stream().filter(InlineNode.Item.class::isInstance).count());
        assertTrue(assertInstanceOf(InlineNode.TextSpan.class, flow.children().getFirst()).text().contains("<Item"));
    }

    @Test
    void reportsOriginalPositionsInAttributeLists() {
        var doc = createParser().parse("""
                # Heading

                <StatList>
                - Valid line
                - <Missing />
                - <OtherMissing />
                </StatList>
                """);
        assertEquals(java.util.List.of(5, 6), doc.diagnostics().stream()
                .filter(diagnostic -> diagnostic.code().equals("UNKNOWN_COMPONENT"))
                .map(diagnostic -> diagnostic.span().startLine())
                .toList());
    }

    @Test
    void aDormantFallbackDoesNotChangeMarkdownInsideAContainer() {
        var parser = createParser();
        var body = "- before <Item id=\"minecraft:furnace\" /> after\n";
        var plain = parser.parse("<Box>\n" + body + "</Box>");
        var withFallback = parser.parse("<Box>\n" + body + "<Fallback>Unused</Fallback>\n</Box>");
        assertEquals(plain.blocks(), withFallback.blocks());
    }

    @Test
    void fencedExamplesInsideContainersAreNotTreatedAsFallbackMarkup() {
        var doc = createParser().parse("""
                <Callout>
                ~~~~xml
                <Fallback>example</Fallback>
                ~~~
                </Callout>
                ~~~~
                </Callout>

                After
                """);
        assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
        assertEquals(2, doc.blocks().size());
        var callout = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        var code = assertInstanceOf(BlockNode.Box.class, callout.children().getFirst());
        var header = assertInstanceOf(BlockNode.Flex.class, code.children().getFirst());
        var button = assertInstanceOf(BlockNode.Box.class, header.children().getLast().node());
        assertTrue(assertInstanceOf(ClickAttachment.CopyText.class, button.click()).text().contains("<Fallback>example</Fallback>"));
    }

    @Test
    void layoutContainersCanCarryLinks() {
        var doc = createParser().parse("<Row link=\"local:guide\">open it</Row>");
        var box = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        assertEquals(new ClickAttachment.DocumentLink("local:guide"), box.click());
    }

    @Test
    void pureItemCarrierHasNoImplicitFrameOrTooltip() {
        Document doc = createParser().parse("制作 <Item id=\"minecraft:furnace\" /> 即可。");
        assertEquals(1, doc.blocks().size());
        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
        InlineNode.Item item = flow.children().stream()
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
        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
        InlineNode.Group group = assertInstanceOf(InlineNode.Group.class, flow.children().getFirst());

        InlineNode.Item triggerItem = assertInstanceOf(InlineNode.Item.class, group.children().getFirst());
        assertEquals("minecraft:furnace", triggerItem.itemId());
        assertNull(triggerItem.hover());

        HoverAttachment.DocumentTooltip dt = assertInstanceOf(HoverAttachment.DocumentTooltip.class, group.hover());
        assertEquals(1, dt.blocks().size());
        BlockNode.External recipe = assertInstanceOf(BlockNode.External.class, dt.blocks().getFirst());
        assertEquals("recipe", recipe.providerId());
        assertEquals("minecraft:furnace", recipe.targetId());
        assertEquals(0.85f, recipe.scale(), 0.001f);
    }

    @Test
    void spanAttachesRecipeAndItemTooltipsToProse() {
        String md = "查看 <Span tooltip=\"recipe:minecraft:furnace@0.75\">熔炉配方</Span> 与 <Span tooltip=\"item:minecraft:diamond_pickaxe\">钻石镐</Span>。";
        Document doc = createParser().parse(md);
        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());

        var groups = flow.children().stream()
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

        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(0));
        InlineNode.External inlineRecipe = flow.children().stream()
                .filter(InlineNode.External.class::isInstance)
                .map(InlineNode.External.class::cast)
                .findFirst()
                .orElseThrow();
        assertEquals("recipe", inlineRecipe.providerId());
        assertEquals(0.6f, inlineRecipe.scale(), 0.001f);

        BlockNode.External blockRecipe = assertInstanceOf(BlockNode.External.class, doc.blocks().get(1));
        assertEquals("recipe", blockRecipe.providerId());
        assertEquals("minecraft:furnace", blockRecipe.targetId());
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
        BlockNode.Flow fallbackFlow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
        assertTrue(fallbackFlow.children().getFirst() instanceof InlineNode.TextSpan ts && ts.text().contains("降级说明文字"));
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

        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(0));
        boolean hasFallbackText = flow.children().stream()
                .filter(InlineNode.TextSpan.class::isInstance)
                .map(InlineNode.TextSpan.class::cast)
                .anyMatch(ts -> ts.text().contains("替代文本"));
        assertTrue(hasFallbackText);
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("UNKNOWN_ITEM_ID")));

        // Fenced code block lowers into Box(code.bg) containing header Flex (with Copy ClickAttachment) + divider + highlighted Flow
        BlockNode.Box codeBox = assertInstanceOf(BlockNode.Box.class, doc.blocks().get(1));
        assertEquals("code.bg", codeBox.style().bgColorRef());
        BlockNode.Flex header = assertInstanceOf(BlockNode.Flex.class, codeBox.children().get(0));
        BlockNode.Box copyBtn = assertInstanceOf(BlockNode.Box.class, header.children().get(1).node());
        ClickAttachment.CopyText copyClick = assertInstanceOf(ClickAttachment.CopyText.class, copyBtn.click());
        assertTrue(copyClick.text().contains("<Item id=\"minecraft:furnace\" />"));
    }

    @Test
    void inlineBacktickCodeWithSameTagNameDoesNotBreakCalloutBoxOrFollowingTable() {
        String md = """
                <Callout type="tip">
                在 `<Callout>` 中可自由嵌套 **Markdown** 与行内物品 <Item id="minecraft:coal" count="8" tooltip="item" />。
                </Callout>

                | 场景 | 状态 |
                | --- | --- |
                | 表格 | OK |
                """;
        Document doc = createParser().parse(md);
        assertEquals(2, doc.blocks().size(), "Callout (lowered to Box) and following GFM table must be separate top-level blocks");

        BlockNode.Box calloutBox = assertInstanceOf(BlockNode.Box.class, doc.blocks().get(0));
        assertEquals("callout.tip.bg", calloutBox.style().bgColorRef());
        assertEquals("callout.tip.accent", calloutBox.style().leftAccentColorRef());
        assertEquals(1, calloutBox.children().size());
        BlockNode.Flow innerFlow = assertInstanceOf(BlockNode.Flow.class, calloutBox.children().getFirst());
        assertTrue(innerFlow.children().stream().anyMatch(n -> n instanceof InlineNode.TextSpan ts && ts.style().code() && ts.text().equals("<Callout>")));

        BlockNode.Grid tableGrid = assertInstanceOf(BlockNode.Grid.class, doc.blocks().get(1));
        assertTrue(tableGrid.drawTableLines());
        assertEquals(1, tableGrid.headerRowCount());
        assertEquals(2, tableGrid.cols());
        assertEquals(4, tableGrid.children().size());
    }

    @Test
    void supportsAtomicBoxGraphicAndCustomTagPropertyHandler() {
        ComponentRegistry registry = BuiltinComponents.createDefaultRegistry();
        registry.registerProperty("quest", (el, val, cur, ctx) -> cur.withClick(new ClickAttachment.DocumentLink("quest:" + val)));

        DocumentParser parser = new DocumentParser(registry, KNOWN_ITEMS::contains);
        String md = """
                <Box bg="code.bg" border="divider.dark" pad="4" quest="chapter1/steam">
                <Icon name="energy" /> 自定义原子组合卡片
                </Box>
                """;
        Document doc = parser.parse(md);
        assertEquals(1, doc.blocks().size());
        BlockNode.Box box = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        assertEquals("code.bg", box.style().bgColorRef());
        assertInstanceOf(ClickAttachment.DocumentLink.class, box.click());
        assertEquals("quest:chapter1/steam", ((ClickAttachment.DocumentLink) box.click()).target());

        BlockNode.Flow inner = assertInstanceOf(BlockNode.Flow.class, box.children().getFirst());
        InlineNode.Graphic graphic = assertInstanceOf(InlineNode.Graphic.class, inner.children().getFirst());
        assertEquals("icon:energy", graphic.sourceSpec());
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
