package io.github._1nsaneeee.mcmc.resource;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideMeBindingsTest {

    @Test
    void normalizesMdSuffixAndResolvesBindings() {
        String json = """
                {
                  "defaults": {
                    "theme": "mcmc:dark_host",
                    "namespace": "local"
                  },
                  "pages": {
                    "ae2:index.md": "local:custom_home",
                    "ae2:items-blocks-machines/charger": {
                      "resource": "mcmc:demo",
                      "theme": "mcmc:industrial"
                    }
                  }
                }
                """;

        Map<String, GuideMeBindings.BindingEntry> map = GuideMeBindings.parseJson("mcmc", json);
        GuideMeBindings bindings = new GuideMeBindings(map);

        assertEquals(2, bindings.size());

        Optional<GuideMeBindings.BindingEntry> home = bindings.resolve("ae2:index");
        assertTrue(home.isPresent());
        assertEquals("local:custom_home", home.get().resourceId());
        assertEquals("mcmc:dark_host", home.get().themeId());

        Optional<GuideMeBindings.BindingEntry> charger = bindings.resolve("AE2:items-blocks-machines/charger.md");
        assertTrue(charger.isPresent());
        assertEquals("mcmc:demo", charger.get().resourceId());
        assertEquals("mcmc:industrial", charger.get().themeId());

        assertTrue(bindings.resolve("ae2:unmapped.md").isEmpty());
    }
}
