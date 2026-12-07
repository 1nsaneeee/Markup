package io.github._1nsaneeee.mcmc.resource;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatchouliBindingsTest {

    @Test
    void parsesExactPageAndEntryBindingsWithDefaults() {
        String json = """
                {
                  "defaults": {
                    "theme": "markup:vanilla",
                    "namespace": "local",
                    "span": "single"
                  },
                  "pages": {
                    "botania:basics/lexicon#0": "local:custom_cover",
                    "botania:basics/lexicon#2": {
                      "resource": "markup:demo",
                      "theme": "markup:industrial",
                      "span": "both"
                    },
                    "minecraft:furnace_guide": "markup:furnace_guide"
                  }
                }
                """;

        Map<String, PatchouliBindings.BindingEntry> map = PatchouliBindings.parseJson("markup", json);
        PatchouliBindings bindings = new PatchouliBindings(map);

        assertEquals(3, bindings.size());

        Optional<PatchouliBindings.BindingEntry> page0 = bindings.resolve("botania:basics/lexicon", 0);
        assertTrue(page0.isPresent());
        assertEquals("local:custom_cover", page0.get().resourceId());
        assertEquals("markup:vanilla", page0.get().themeId());
        assertEquals("local", page0.get().namespace());
        assertFalse(page0.get().spanBoth());

        Optional<PatchouliBindings.BindingEntry> page2 = bindings.resolve("BOTANIA:BASICS/LEXICON", 2);
        assertTrue(page2.isPresent());
        assertEquals("markup:demo", page2.get().resourceId());
        assertEquals("markup:industrial", page2.get().themeId());
        assertTrue(page2.get().spanBoth());

        // Page 1 has no binding -> untouched
        assertTrue(bindings.resolve("botania:basics/lexicon", 1).isEmpty());

        // Entry-level binding without #index targets page 0 only
        assertTrue(bindings.resolve("minecraft:furnace_guide", 0).isPresent());
        assertTrue(bindings.resolve("minecraft:furnace_guide", 1).isEmpty());
    }
}
