package io.github._1nsaneeee.mcmc.data;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import io.github._1nsaneeee.mcmc.theme.ThemeJsonLoader;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DataTokenThemeTest {
    private static final String GLOBALS_JSON = """
            {
              "reactor": {
                "output": 24000,
                "ironCount": 32,
                "material": "minecraft:iron_ingot",
                "badCount": "not_a_number",
                "injected": "<Item id=\\"minecraft:diamond\\" />"
              }
            }
            """;

    private DocumentParser createParser() {
        VariableStore store = new VariableStore(Map.of(
                "examplepack", VariableStore.parseGlobalsJson(GLOBALS_JSON)
        ));
        return new DocumentParser(
                BuiltinComponents.createDefaultRegistry(),
                Set.of("minecraft:iron_ingot", "minecraft:furnace", "minecraft:diamond")::contains,
                store
        );
    }

    @Test
    void resolvesTypedPackVariablesForItemAndLoweredStatGroup() {
        String md = """
                需要 <Item id="{{ pack.reactor.material }}" count="{{ pack.reactor.ironCount }}" />，输出 <Stat icon="energy" color="energy" value="{{ pack.reactor.output }}" unit="FE/t" />。
                """;
        Document doc = createParser().parse(md, "examplepack");
        assertEquals(1, doc.blocks().size());
        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());

        InlineNode.Item item = flow.children().stream()
                .filter(InlineNode.Item.class::isInstance)
                .map(InlineNode.Item.class::cast)
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:iron_ingot", item.itemId());
        assertEquals(32, item.count());

        InlineNode.Group statGroup = flow.children().stream()
                .filter(InlineNode.Group.class::isInstance)
                .map(InlineNode.Group.class::cast)
                .findFirst()
                .orElseThrow();
        InlineNode.Graphic icon = assertInstanceOf(InlineNode.Graphic.class, statGroup.children().get(0));
        assertEquals("icon:energy", icon.sourceSpec());
        InlineNode.TextSpan valSpan = assertInstanceOf(InlineNode.TextSpan.class, statGroup.children().get(1));
        assertEquals("24000 FE/t", valSpan.text());
        assertEquals("energy", valSpan.colorRef());
    }

    @Test
    void variableTextNeverInjectsNewComponentTags() {
        String md = "注入测试：{{ pack.reactor.injected }}";
        Document doc = createParser().parse(md, "examplepack");
        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
        assertTrue(flow.children().stream().noneMatch(InlineNode.Item.class::isInstance),
                "Variable text value must never be re-parsed as component tags");
        assertTrue(flow.children().stream()
                .filter(InlineNode.TextSpan.class::isInstance)
                .map(InlineNode.TextSpan.class::cast)
                .anyMatch(ts -> ts.text().contains("<Item id=\"minecraft:diamond\" />")));
    }

    @Test
    void variableTypeMismatchDegradesViaFallbackAndRecordsDiagnostic() {
        String md = "坏计数：<Item id=\"minecraft:furnace\" count=\"{{ pack.reactor.badCount }}\"><Fallback>降级文字</Fallback></Item>";
        Document doc = createParser().parse(md, "examplepack");
        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
        assertTrue(flow.children().stream().noneMatch(InlineNode.Item.class::isInstance));
        assertTrue(flow.children().stream()
                .filter(InlineNode.TextSpan.class::isInstance)
                .map(InlineNode.TextSpan.class::cast)
                .anyMatch(ts -> ts.text().contains("降级文字")));
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("VARIABLE_TYPE_MISMATCH")));
    }

    @Test
    void undefinedVariableInProseDegradesToQuestionMarkAndNoCrossNamespaceLeak() {
        Document doc = createParser().parse("数值：{{ pack.reactor.output }}", "otherpack");
        BlockNode.Flow flow = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
        assertTrue(flow.children().stream()
                .filter(InlineNode.TextSpan.class::isInstance)
                .map(InlineNode.TextSpan.class::cast)
                .anyMatch(ts -> ts.text().contains("?")));
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("UNDEFINED_VARIABLE")));
    }

    @Test
    void blocksExternalUrlImageAndSupportsRowGridLayouts() {
        String md = """
                <Image src="https://evil.example/a.png" width="32" height="32" />

                <Row gap="8">
                <Column>
                左列
                </Column>
                <Column>
                右列
                </Column>
                </Row>
                """;
        Document doc = createParser().parse(md, "examplepack");
        assertEquals(1, doc.blocks().size(), "External URL image must be rejected with zero layout space");
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("SECURITY_DISALLOWED_IMAGE_SRC")));
        BlockNode.Flex row = assertInstanceOf(BlockNode.Flex.class, doc.blocks().getFirst());
        assertEquals(BlockNode.Flex.Axis.HORIZONTAL, row.axis());
        assertEquals(2, row.children().size());
    }

    @Test
    void themeJsonLoaderSupportsOverridesAndBreaksInheritanceCyclesSafely() {
        Map<String, DocumentTheme> themes = ThemeJsonLoader.loadAll(Map.of(
                "pack:industrial", """
                        {
                          "extends": "markup:dark_host",
                          "colors": { "energy": "#123456" },
                          "styles": { "energy": { "color": "energy", "bold": true } },
                          "spacing": { "paragraph": 9 }
                        }
                        """,
                "pack:cycleA", "{\"extends\":\"pack:cycleB\"}",
                "pack:cycleB", "{\"extends\":\"pack:cycleA\"}"
        ));

        DocumentTheme ind = themes.get("pack:industrial");
        assertNotNull(ind);
        assertEquals(0xFF123456, ind.resolveColorRef("energy"));
        assertEquals(9, ind.paragraphSpacing());

        assertNotNull(themes.get("pack:cycleA"));
        assertNotNull(themes.get("pack:cycleB"));
    }

    @Test
    void canFormatNumericStatsAndFallBackOnNonNumericValues() {
        var doc = createParser().parse("""
                <Stat label="Charge" showLabel="true" value="0.5" format="percent" />

                <Stat value="high" format="number"><Fallback>Unknown charge</Fallback></Stat>
                """, "examplepack");
        assertTrue(doc.blocks().getFirst().toString().contains("Charge 50%"));
        assertTrue(doc.blocks().getLast().toString().contains("Unknown charge"));
        assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("INVALID_STAT_NUMBER")));
    }

}
