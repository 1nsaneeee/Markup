package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.integration.kubejs.McmcKubeJSBindings;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McmcApiTest {
    @Test
    void statListTreatsLinesAsCompactInlinesNeverHeadings() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true);
        var doc = parser.parse("""
                <StatList>
                # Tier 3
                <Stat icon="energy" color="energy" value="100" unit="FE/t" /> Output
                </StatList>
                """);
        var col = assertInstanceOf(BlockNode.Flex.class, doc.blocks().getFirst());
        assertEquals(2, col.children().size());
        var firstFlow = assertInstanceOf(BlockNode.Flow.class, col.children().get(0).node());
        assertFalse(firstFlow.isSectionHeader(), "StatList line starting with # must not become a heading");
        var secondFlow = assertInstanceOf(BlockNode.Flow.class, col.children().get(1).node());
        assertTrue(secondFlow.toString().contains("100 FE/t") && secondFlow.toString().contains("Output"));
    }

    @Test
    void kubeJsBindingsFacadeDelegatesToPublicApisAndClearsCleanly() {
        List<String> clicked = new ArrayList<>();
        int docRev = McmcDocumentApi.revision();
        try {
            McmcKubeJSBindings.INSTANCE.registerDocument("kjs:hello", "# Hello");
            McmcKubeJSBindings.INSTANCE.registerTemplate("kjs:tpl", "<Template>Body</Template>");
            McmcKubeJSBindings.INSTANCE.setGlobal("kjs", "event.rate", 2.5);
            McmcKubeJSBindings.INSTANCE.registerPreset("Mana", "Stat", Map.of("unit", "MP"));
            McmcKubeJSBindings.INSTANCE.onLink("kjs:", clicked::add);

            assertTrue(McmcDocumentApi.revision() > docRev);
            assertEquals("# Hello", McmcDocumentApi.findRuntimeDocument("kjs:hello").orElseThrow());
            assertEquals("<Template>Body</Template>", McmcDocumentApi.findRuntimeTemplate("kjs:tpl").orElseThrow());
            assertEquals("2.5", McmcDocumentApi.runtimeGlobalsFor("kjs").get("pack.event.rate").asDisplayString());
            assertTrue(McmcDocumentApi.dispatchCustomLink("kjs:claim_1"));
            assertFalse(McmcDocumentApi.dispatchCustomLink("local:demo"));
            assertEquals(List.of("claim_1"), clicked);
        } finally {
            McmcKubeJSBindings.INSTANCE.clearAll();
        }
        assertTrue(McmcDocumentApi.findRuntimeDocument("kjs:hello").isEmpty());
        assertTrue(McmcTagPresetApi.snapshot().isEmpty());
    }
}
