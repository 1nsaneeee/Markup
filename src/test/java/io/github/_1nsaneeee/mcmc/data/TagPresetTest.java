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
        try {
            McmcTagPresetApi.register("Mana", "Stat", Map.of("icon", "fluid", "color", "#6BC5FF", "unit", "MP"));
            var registry = TagPresetRegistry.EMPTY.withOverrides(McmcTagPresetApi.snapshot());
            var doc = parserWith(registry).parse("<Mana>120</Mana>");
            assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
            assertTrue(doc.blocks().toString().contains("120 MP"));
        } finally {
            McmcTagPresetApi.clearRuntimeRegistrations();
        }
        assertTrue(McmcTagPresetApi.snapshot().isEmpty());
    }
}
