package io.github._1nsaneeee.mcmc.data;

import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

class TagPresetTest {
    private DocumentParser parserWith(TagPresetRegistry presets) {
        return new DocumentParser(
                BuiltinComponents.createDefaultRegistry(),
                id -> true,
                VariableStore.EMPTY,
                presets,
                id -> Optional.empty(),
                Locale.ROOT,
                UnaryOperator.identity()
        );
    }

    @Test
    void inlineStatPresetAppliesDefaultsAllowsBodyAndCallSiteOverrides() {
        TagPreset energy = TagPreset.parseJson("energy", """
                {
                  "tag": "Energy",
                  "base": "Stat",
                  "defaults": { "icon": "energy", "color": "energy", "unit": "FE/t" }
                }
                """);
        var parser = parserWith(new TagPresetRegistry(Map.of(energy.tag(), energy)));

        var doc = parser.parse("""
                <Energy>24000</Energy>

                <Energy unit="EU/t" color="#6BC5FF">512</Energy>

                <Energy unit="" value="18" />
                """);
        assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
        assertEquals(3, doc.blocks().size());

        var first = assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(0));
        var g0 = assertInstanceOf(InlineNode.Group.class, first.children().getFirst());
        assertEquals("icon:energy", assertInstanceOf(InlineNode.Graphic.class, g0.children().get(0)).sourceSpec());
        var t0 = assertInstanceOf(InlineNode.TextSpan.class, g0.children().get(1));
        assertEquals("24000 FE/t", t0.text());
        assertEquals("energy", t0.colorRef());

        var second = assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(1));
        var g1 = assertInstanceOf(InlineNode.Group.class, second.children().getFirst());
        var t1 = assertInstanceOf(InlineNode.TextSpan.class, g1.children().get(1));
        assertEquals("512 EU/t", t1.text());
        assertEquals("#6BC5FF", t1.colorRef());

        var third = assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(2));
        var g2 = assertInstanceOf(InlineNode.Group.class, third.children().getFirst());
        var t2 = assertInstanceOf(InlineNode.TextSpan.class, g2.children().get(1));
        assertEquals("18", t2.text());
    }

    @Test
    void blockAndBadgePresetsExpandWithOverridesAndProtectBuiltins() {
        TagPreset skillCard = TagPreset.parseJson("skill_card", """
                {
                  "base": "Box",
                  "defaults": { "bg": "callout.warning.bg", "accent": "callout.warning.accent", "pad": "4" }
                }
                """);
        TagPreset legendary = TagPreset.parseJson("legendary", """
                {
                  "base": "Span",
                  "defaults": { "bg": "#3A2610", "color": "#FFB84D" }
                }
                """);
        // Attempt to hijack built-in <Span> must be ignored because built-ins always win
        TagPreset hijack = new TagPreset("Span", "Box", Map.of("pad", "12"));
        var parser = parserWith(new TagPresetRegistry(Map.of(
                skillCard.tag(), skillCard,
                legendary.tag(), legendary,
                hijack.tag(), hijack
        )));

        var doc = parser.parse("""
                <SkillCard accent="#5CE08C">
                <Legendary> Passive </Legendary> <Span color="#FFFFFF">Text</Span>
                </SkillCard>
                """);
        assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
        assertEquals(1, doc.blocks().size());
        var box = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        assertEquals("callout.warning.bg", box.style().bgColorRef());
        assertEquals("#5CE08C", box.style().leftAccentColorRef());
        assertEquals(4, box.style().padTop());

        var flow = assertInstanceOf(BlockNode.Flow.class, box.children().getFirst());
        var badge = assertInstanceOf(InlineNode.Group.class, flow.children().getFirst());
        var badgeText = assertInstanceOf(InlineNode.TextSpan.class, badge.children().getFirst());
        assertEquals("#FFB84D", badgeText.colorRef());
        assertEquals("#3A2610", badgeText.bgColorRef());
    }

    @Test
    void runtimePresetApiMergesAndClearsCleanly() {
        int revBefore = McmcTagPresetApi.revision();
        try {
            McmcTagPresetApi.register("Mana", "Stat", Map.of("icon", "fluid", "color", "#6BC5FF", "unit", "MP"));
            assertTrue(McmcTagPresetApi.revision() > revBefore);
            var registry = TagPresetRegistry.EMPTY.withOverrides(McmcTagPresetApi.snapshot());
            var doc = parserWith(registry).parse("<Mana>120</Mana>");
            assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
            assertTrue(doc.blocks().toString().contains("120 MP"));
        } finally {
            McmcTagPresetApi.clearRuntimeRegistrations();
        }
        assertTrue(McmcTagPresetApi.snapshot().isEmpty());
    }

    @Test
    void namespaceScopedPresetsIsolatePacksAndAllowLocalOverride() {
        TagPreset packA = new TagPreset("Energy", "Stat", Map.of("unit", "FE/t"));
        TagPreset packB = new TagPreset("Energy", "Stat", Map.of("unit", "EU/t"));
        TagPreset localOverride = new TagPreset("Energy", "Stat", Map.of("unit", "RF/t"));

        var packOnly = new TagPresetRegistry(Map.of("packa:Energy", packA, "packb:Energy", packB));
        assertTrue(parserWith(packOnly).parse("<Energy>100</Energy>", "packa").blocks().toString().contains("100 FE/t"));
        assertTrue(parserWith(packOnly).parse("<Energy>100</Energy>", "packb").blocks().toString().contains("100 EU/t"));

        var withLocal = new TagPresetRegistry(Map.of(
                "packa:Energy", packA,
                "local:Energy", localOverride
        ));
        assertTrue(parserWith(withLocal).parse("<Energy>100</Energy>", "packa").blocks().toString().contains("100 RF/t"));
    }

    @Test
    void fiveHopPresetChainIsRejectedConsistentlyStandaloneAndInline() {
        var presets = new TagPresetRegistry(Map.of(
                "Hop1", new TagPreset("Hop1", "Hop2", Map.of()),
                "Hop2", new TagPreset("Hop2", "Hop3", Map.of()),
                "Hop3", new TagPreset("Hop3", "Hop4", Map.of()),
                "Hop4", new TagPreset("Hop4", "Hop5", Map.of()),
                "Hop5", new TagPreset("Hop5", "Stat", Map.of("unit", "X"))
        ));
        var parser = parserWith(presets);
        var standalone = parser.parse("<Hop1>5</Hop1>");
        var inline = parser.parse("Prefix <Hop1>5</Hop1>");
        assertTrue(standalone.diagnostics().stream().anyMatch(d -> d.code().equals("UNKNOWN_COMPONENT")),
                "5-hop chain must exceed MAX_CHAIN_DEPTH=4 even standalone");
        assertTrue(inline.diagnostics().stream().anyMatch(d -> d.code().equals("UNKNOWN_COMPONENT")),
                "5-hop chain must exceed MAX_CHAIN_DEPTH=4 inline");
    }

    @Test
    void themeNamedColorsOverrideBuiltinCalloutAndRowUsesExplicitFixedWidth() {
        var themes = io.github._1nsaneeee.mcmc.theme.ThemeJsonLoader.loadAll(Map.of(
                "pack:custom", """
                        {
                          "extends": "markup:dark_host",
                          "colors": { "callout.warning.bg": "#112233" }
                        }
                        """
        ));
        assertEquals(0xFF112233, themes.get("pack:custom").resolveColorRef("callout.warning.bg"));

        var doc = parserWith(TagPresetRegistry.EMPTY).parse("""
                <Row>
                <Box accent="#FF0000" />
                <Separator direction="vertical" thickness="2" />
                </Row>
                """);
        var row = assertInstanceOf(BlockNode.Flex.class, doc.blocks().getFirst());
        assertEquals(0, row.children().get(0).fixedWidth(), "Custom empty accent Box must not be guessed as fixedWidth");
        assertEquals(2, row.children().get(1).fixedWidth(), "Vertical Separator must supply explicit fixedWidth");
    }

    @Test
    void statDecouplesBoldFromColorAndRowSupportsFixedWidthColumns() {
        var parser = parserWith(TagPresetRegistry.EMPTY);
        var statDoc = parser.parse("<Stat color=\"#FF7A45\" value=\"18\" />\n\n<Stat color=\"#FF7A45\" bold=\"true\" value=\"18\" />");
        var g0 = (InlineNode.Group) ((BlockNode.Flow) statDoc.blocks().get(0)).children().getFirst();
        var g1 = (InlineNode.Group) ((BlockNode.Flow) statDoc.blocks().get(1)).children().getFirst();
        assertFalse(((InlineNode.TextSpan) g0.children().getFirst()).style().bold(), "color alone must not force bold");
        assertTrue(((InlineNode.TextSpan) g1.children().getFirst()).style().bold(), "bold=true must apply bold");

        var rowDoc = parser.parse("""
                <Row>
                <Column width="28">Icon</Column>
                <Column>Flexible text</Column>
                <Box width="40">Tag</Box>
                </Row>
                """);
        var row = assertInstanceOf(BlockNode.Flex.class, rowDoc.blocks().getFirst());
        assertEquals(28, row.children().get(0).fixedWidth());
        assertEquals(0, row.children().get(1).fixedWidth());
        assertEquals(40, row.children().get(2).fixedWidth());
    }
}
