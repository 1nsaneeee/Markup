package io.github._1nsaneeee.mcmc.resource;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FtbQuestsBindingsTest {
    @Test
    void parsesDefaultsShorthandAndPerQuestOverridesCaseInsensitively() {
        String json = """
                {
                  "defaults": {
                    "theme": "mcmc:industrial",
                    "width": 360
                  },
                  "quests": {
                    "0a1b2c3d4e5f6789": "local:steam_intro",
                    "1234567890ABCDEF": {
                      "resource": "mcmc:furnace_guide",
                      "theme": "mcmc:vanilla",
                      "width": 420
                    }
                  }
                }
                """;
        Map<String, FtbQuestsBindings.BindingEntry> parsed = FtbQuestsBindings.parseJson("local", json);
        FtbQuestsBindings bindings = new FtbQuestsBindings(parsed);

        var e1 = bindings.resolve("0A1B2C3D4E5F6789").orElseThrow();
        assertEquals("local:steam_intro", e1.resourceId());
        assertEquals("mcmc:industrial", e1.themeId());
        assertEquals(360, e1.preferredWidth());
        assertEquals("local", e1.namespace());

        var e2 = bindings.resolve("1234567890abcdef").orElseThrow();
        assertEquals("mcmc:furnace_guide", e2.resourceId());
        assertEquals("mcmc:vanilla", e2.themeId());
        assertEquals(420, e2.preferredWidth());

        assertTrue(bindings.resolve("FFFFFFFFFFFFFFFF").isEmpty());
    }
}
