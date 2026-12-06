package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.data.ItemContextData;
import io.github._1nsaneeee.mcmc.data.ItemContextData.ModifierEntry;
import io.github._1nsaneeee.mcmc.data.ItemContextData.Operation;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.semantic.SemanticTokenRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateExpressionComponentsTest {

    @Test
    void whenHidesEmptyAndEvaluatesNumericComparisons() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        String source = """
                <When has="item.maxDamage">
                Has durability
                </When>
                <When var="item.damage" gt="0">
                Damaged!
                </When>
                <When var="item.damage" gt="0" not="true">
                Pristine
                </When>
                """;

        var freshSword = new ItemContextData("minecraft:diamond_sword", "Fresh", 1, 0, 1561, List.of());
        var docFresh = parser.parse(source, "local", freshSword.variables());
        String freshDump = docFresh.blocks().toString();
        assertTrue(freshDump.contains("Has durability"));
        assertFalse(freshDump.contains("Damaged!"));
        assertTrue(freshDump.contains("Pristine"));

        var wornSword = new ItemContextData("minecraft:diamond_sword", "Worn", 1, 500, 1561, List.of());
        var docWorn = parser.parse(source, "local", wornSword.variables());
        String wornDump = docWorn.blocks().toString();
        assertTrue(wornDump.contains("Damaged!"));
        assertFalse(wornDump.contains("Pristine"));

        var noDurability = new ItemContextData("minecraft:stone", "Stone", 1, 0, 0, List.of());
        var docStone = parser.parse(source, "local", noDurability.variables());
        assertFalse(docStone.blocks().toString().contains("Has durability"));
    }

    @Test
    void itemModifiersDelegatesRowRenderingToAuthorTemplate() {
        String rowTemplate = """
                <Template params="label:text, value:text, positive:text">
                <Span color="callout.info.accent">{{ param.value }}</Span> <Span color="text.muted">{{ param.label }}</Span> ({{ param.positive }})
                </Template>
                """;
        var parser = new DocumentParser(
                BuiltinComponents.createDefaultRegistry(),
                id -> true,
                VariableStore.EMPTY,
                SemanticTokenRegistry.EMPTY,
                id -> id.equals("local:modifier_row") ? Optional.of(rowTemplate) : Optional.empty()
        );
        var context = new ItemContextData("minecraft:diamond_sword", "Sword", 1, 0, 1561, List.of(
                new ModifierEntry("minecraft:generic.attack_damage", "Attack", false, "mainhand", 6.0, Operation.ADD_VALUE),
                new ModifierEntry("minecraft:generic.attack_speed", "Speed", false, "mainhand", -2.4000000953674316, Operation.ADD_VALUE)
        ));

        var doc = parser.parse("<ItemModifiers slot=\"mainhand\" template=\"local:modifier_row\" />", "local", context.variables());
        assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
        String dump = doc.blocks().toString();
        assertTrue(dump.contains("+6") && dump.contains("Attack") && dump.contains("(true)"));
        assertTrue(dump.contains("-2.4") && dump.contains("Speed") && dump.contains("(false)"));
        assertFalse(dump.contains("2.400000095"));
    }

    @Test
    void spanAppliesColorAndBackgroundBadgeRefs() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        var doc = parser.parse("<Span bg=\"callout.warning.bg\" color=\"callout.warning.accent\">被动</Span>", "local");
        var flow = (BlockNode.Flow) doc.blocks().getFirst();
        var group = (InlineNode.Group) flow.children().getFirst();
        var span = (InlineNode.TextSpan) group.children().getFirst();
        assertEquals("callout.warning.accent", span.colorRef());
        assertEquals("callout.warning.bg", span.bgColorRef());
    }

    @Test
    void itemPreservesComponentsSpecAndEnchantedContextFlag() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true);
        var doc = parser.parse(
                "<Item id=\"minecraft:diamond_sword\" components='[damage=900,enchantments={levels:{\"minecraft:sharpness\":5}}]' tooltip=\"item\" />",
                "local"
        );
        var flow = (BlockNode.Flow) doc.blocks().getFirst();
        var item = (InlineNode.Item) flow.children().getFirst();
        assertEquals("[damage=900,enchantments={levels:{\"minecraft:sharpness\":5}}]", item.componentsSpec());
        assertTrue(item.hover() instanceof io.github._1nsaneeee.mcmc.document.ir.HoverAttachment.ItemTooltip it
                && item.componentsSpec().equals(it.componentsSpec()));

        var enchanted = new ItemContextData("minecraft:diamond_sword", "Magic", 1, 0, 1561, true, List.of());
        var whenDoc = parser.parse("<When has=\"item.enchanted\">Glow</When>", "local", enchanted.variables());
        assertTrue(whenDoc.blocks().toString().contains("Glow"));
    }

    @Test
    void consecutiveInlineTagsStayInSingleParagraph() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true);
        var badges = parser.parse(
                "<Span bg=\"#3A2610\" color=\"#FFB84D\"> A </Span> <Span bg=\"#1B2A3D\" color=\"#6BC5FF\"> B </Span> <Span bg=\"#2E1B42\" color=\"#D69EFF\"> C </Span>",
                "local"
        );
        assertEquals(1, badges.blocks().size());
        var badgeFlow = (BlockNode.Flow) badges.blocks().getFirst();
        assertTrue(badgeFlow.children().size() >= 5, "Expected 3 badges plus separating spaces in one flow: " + badgeFlow.children());

        var boxed = parser.parse("""
                <Box pad="4">
                <Span color="text.muted">Hit</Span> <Icon name="heat" color="#FF7A45" /> **18** <Span color="text.muted">and heal</Span> <Icon name="heart" color="#FF5C77" /> **2**
                </Box>
                """, "local");
        assertEquals(1, boxed.blocks().size());
        var box = (BlockNode.Box) boxed.blocks().getFirst();
        assertEquals(1, box.children().size(), "Expected mixed inline tags inside <Box> to stay in one paragraph: " + box.children());
    }
}
