package io.github._1nsaneeee.mcmc.document.parser;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ComponentManifestTest {
    @Test
    void checkedInManifestMatchesEveryRegisteredScopeAndAttribute() throws IOException {
        var registry = BuiltinComponents.createDefaultRegistry();
        var names = registry.componentSpecs().stream().collect(Collectors.groupingBy(ComponentRegistry.ComponentSpec::scope,
                Collectors.mapping(ComponentRegistry.ComponentSpec::name, Collectors.toSet())));
        assertEquals(Set.of("block", "inline", "property"), names.keySet());
        assertEquals(registry.blockFactories().keySet(), names.get("block"));
        assertEquals(registry.inlineFactories().keySet(), names.get("inline"));
        assertEquals(registry.propertyHandlers().keySet(), names.get("property"));

        try (var input = ComponentManifestTest.class.getResourceAsStream("/schema/components.json")) {
            assertNotNull(input, "Missing classpath resource /schema/components.json");
            var manifest = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(new Gson().toJsonTree(registry.componentSpecs()), manifest.get("components"));
            var include = manifest.getAsJsonObject("syntax").getAsJsonObject("Include");
            assertEquals(DocumentParser.MAX_INCLUDE_DEPTH, include.get("maxDepth").getAsInt());
            assertEquals(DocumentParser.MAX_INCLUDES, include.get("maxIncludesPerDocument").getAsInt());
        }
    }
}
