package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TemplateSlotTest {
    private final Map<String, String> templates = Map.of(
            "pack:card", """
                    <Template params="label:text" default-label="inside">
                    <Box>
                    <Slot name="header">{{ param.label }}</Slot>
                    <Slot />
                    </Box>
                    </Template>
                    """,
            "local:outer", """
                    <Template params="label:text">
                    <Include src="pack:card">
                      <Fill name="header">{{ param.label }}</Fill>
                      <Slot />
                    </Include>
                    </Template>
                    """,
            "local:detail", "<Template>detail</Template>");
    private final DocumentParser parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null,
            VariableStore.EMPTY, id -> Optional.ofNullable(templates.get(id)));

    @Test
    void passesMarkdownAndNamedFillsThroughAnotherTemplateInCallerScope() {
        var doc = parser.parse("""
                <Include src="outer" label="outside">
                    **hello**
                    <Include src="detail" />
                    <Fallback>not used</Fallback>
                </Include>
                """, "local");
        assertEquals("[]", doc.diagnostics().toString());
        var card = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        assertEquals(3, card.children().size());
        assertTrue(card.children().getFirst().toString().contains("outside"));
        assertTrue(card.children().get(1).toString().contains("hello"));
        assertTrue(card.children().getLast().toString().contains("detail"));
        assertFalse(card.toString().contains("not used"));
    }

    @Test
    void separatesSlotDefaultsFromIncludeFallbackAndDiagnosesDuplicates() {
        var doc = parser.parse("""
                <Include src="pack:card" />
                <Include src="missing"><Fill name="header">x</Fill><Fallback>rescued</Fallback></Include>
                <Include src="pack:card"><Fill name="header">first</Fill><Fill name="header">last</Fill></Include>
                <Slot />
                """);
        assertTrue(doc.blocks().getFirst().toString().contains("inside"));
        assertTrue(doc.blocks().get(1).toString().contains("rescued"));
        assertTrue(doc.blocks().getLast().toString().contains("first"));
        assertEquals(java.util.List.of("MISSING_TEMPLATE", "INVALID_FILL", "MISPLACED_SLOT"),
                doc.diagnostics().stream().map(d -> d.code()).toList());
    }
}
