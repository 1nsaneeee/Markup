package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.data.TagPreset;
import io.github._1nsaneeee.mcmc.data.TagPresetRegistry;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class StyleClassTest {
    private final DocumentParser parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null,
            VariableStore.EMPTY, new TagPresetRegistry(Map.of(
                    "local:Panel", new TagPreset("Panel", "Box", Map.of("bg", "blue", "pad", "2")),
                    "Alert", new TagPreset("Alert", "Panel", Map.of("bg", "red")),
                    "Badge", new TagPreset("Badge", "Span", Map.of("color", "gold")))),
            id -> Optional.empty(), Locale.ROOT, key -> key);

    @Test
    void laterClassesAndExplicitAttributesWinAcrossPresetChains() {
        var trace = new PreviewDiagnostics("guide", BuiltinComponents.createDefaultRegistry(), id -> id);
        var doc = parser.parse("<Box class=\"Panel Alert\" pad=\"5\"><Span class=\"Badge\">ok</Span></Box>",
                "local", Map.of(), trace);
        assertTrue(trace.messages().isEmpty(), trace.messages().toString());
        var box = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
        assertEquals("red", box.style().bgColorRef());
        assertEquals(5, box.style().padLeft());
        assertTrue(box.children().toString().contains("gold"));
    }

    @Test
    void incompatibleClassesDoNotChangeTheComponent() {
        var doc = parser.parse("<Panel class=\"Badge Unknown\" />");
        assertEquals(2, doc.diagnostics().size());
        assertEquals("blue", ((BlockNode.Box) doc.blocks().getFirst()).style().bgColorRef());
    }
}
