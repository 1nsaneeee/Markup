package io.github._1nsaneeee.mcmc.client;

import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LocalFontPackTest {
    private static final PackType CLIENT = PackType.CLIENT_RESOURCES;
    private static final ResourceLocation JSON = ResourceLocation.parse("markup_local:font/custom.json");
    private static final ResourceLocation TTF = ResourceLocation.parse("markup_local:font/local.ttf");

    @TempDir Path config;

    @Test
    void oldPreferenceFilesKeepVanillaFont() {
        var preferences = McmcClientConfig.parseJson("{\"showQuickstartHint\":false,\"defaultTheme\":\"markup:dark_host\"}");
        assertEquals("minecraft:default", preferences.defaultFont());
        assertEquals("markup:dark_host", preferences.defaultTheme());
        assertFalse(preferences.showQuickstartHint());
    }

    @Test
    void rejectsPathsAndNonTtfNames() {
        for (String name : new String[]{"../system.ttf", "C:\\Windows\\Fonts\\arial.ttf", "font.otf", "/font.ttf",
                "..\\font.ttf", "file.ttf:stream.ttf", "https://example.com/x.ttf"}) {
            assertNull(LocalFontPack.selectedFile(config, "local:" + name), name);
        }
        assertEquals(config.resolve("My 字体.ttf"), LocalFontPack.selectedFile(config, "local:My 字体.ttf"));
    }

    @Test
    void packProvidesSelectedFontAndAlwaysKeepsMinecraftFallback() throws IOException {
        Path fonts = Files.createDirectory(config.resolve("fonts"));
        Path installed = fonts.resolve("Mine.ttf");
        Files.writeString(config.resolve("client.json"), "{\"defaultFont\":\"local:Mine.ttf\"}");
        var location = new PackLocationInfo("test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty());
        Files.writeString(installed, "not actually a font");
        try (var invalidFont = new LocalFontPack(location, config)) {
            assertNull(invalidFont.getResource(CLIENT, TTF));
            assertTrue(readDefinition(invalidFont).contains("minecraft:default"));
        }

        try (var fixture = getClass().getResourceAsStream("/assets/markup/font/editor_mono.ttf")) {
            assertNotNull(fixture);
            Files.copy(fixture, installed, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        try (var loaded = new LocalFontPack(location, config)) {
            try (var actual = loaded.getResource(CLIENT, TTF).get()) {
                assertArrayEquals(Files.readAllBytes(installed), actual.readAllBytes());
            }
            assertTrue(readDefinition(loaded).contains("markup_local:local.ttf"));
            assertTrue(readDefinition(loaded).contains("minecraft:default"));
            assertNull(loaded.getResource(PackType.SERVER_DATA, TTF));
        }
    }

    private static String readDefinition(LocalFontPack pack) throws IOException {
        try (var in = pack.getResource(CLIENT, JSON).get()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
