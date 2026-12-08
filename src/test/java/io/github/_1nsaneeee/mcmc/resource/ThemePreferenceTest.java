package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertSame;

class ThemePreferenceTest {
    @Test
    void usesExplicitThemeFirstAndKeepsSafeFallbacks() {
        var dark = DocumentTheme.DARK_HOST;
        var light = DocumentTheme.VANILLA;
        var themes = Map.of(dark.id(), dark, light.id(), light);
        assertSame(dark, McmcResourceManager.selectTheme(themes, dark.id(), light.id(), light));
        assertSame(light, McmcResourceManager.selectTheme(themes, null, light.id(), dark));
        assertSame(light, McmcResourceManager.selectTheme(themes, "missing:theme", light.id(), dark));
        assertSame(dark, McmcResourceManager.selectTheme(themes, null, "missing:theme", dark));
    }
}
