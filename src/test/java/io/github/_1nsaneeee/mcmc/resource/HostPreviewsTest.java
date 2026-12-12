package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HostPreviewsTest {
    @Test void previewRequiresAnExplicitBoolean() {
        assertFalse(McmcClientConfig.DEFAULT.livePreview());
        assertFalse(McmcClientConfig.parseJson("{}").livePreview());
        assertFalse(McmcClientConfig.parseJson("{\"livePreview\":\"true\"}").livePreview());
        assertFalse(new McmcClientConfig(false, List.of(), 0, true, null, null).livePreview());
        assertTrue(McmcClientConfig.parseJson("{\"livePreview\":true}").livePreview());
    }
}
