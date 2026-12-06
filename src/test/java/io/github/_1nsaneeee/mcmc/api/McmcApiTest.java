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
            McmcKubeJSBindings.INSTANCE.registerTheme("kjs:cyber", Map.of(
                    "extends", "mcmc:dark_host",
                    "colors", Map.of("heading", "#12ABCD")
            ));
            McmcKubeJSBindings.INSTANCE.bindFtbQuest("1A2B3C4D5E6F0099", "kjs:hello", "kjs:cyber", 300);
            McmcKubeJSBindings.INSTANCE.bindPatchouli("pack:entry#0", "kjs:hello", "mcmc:vanilla", true);
            McmcKubeJSBindings.INSTANCE.bindGuideMe("ae2:index.md", "kjs:hello", "kjs:cyber");
            McmcKubeJSBindings.INSTANCE.bindItem("minecraft:stick", Map.of(
                    "resource", "kjs:hello",
                    "mode", "append",
                    "theme", "kjs:cyber",
                    "width", 250,
                    "requireShift", true,
                    "shiftHint", "Hold Shift"
            ));
            McmcKubeJSBindings.INSTANCE.setGlobal("kjs", "event.rate", 2.5);
            McmcKubeJSBindings.INSTANCE.registerPreset("Mana", "Stat", Map.of("unit", "MP"));
            McmcKubeJSBindings.INSTANCE.onDocLink("kjs:hello", "kjs:claim_1", t -> clicked.add("doc:" + t));
            McmcKubeJSBindings.INSTANCE.onLink("kjs:", clicked::add);

            assertTrue(McmcDocumentApi.revision() > docRev);
            assertEquals("# Hello", McmcDocumentApi.findRuntimeDocument("kjs:hello").orElseThrow());
            assertEquals("<Template>Body</Template>", McmcDocumentApi.findRuntimeTemplate("kjs:tpl").orElseThrow());
            assertEquals(0xFF12ABCD, io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE
                    .getTheme("kjs:cyber").resolveColorRef("heading"));
            assertEquals("kjs:hello", io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE
                    .ftbQuestsBindings().resolve("1A2B3C4D5E6F0099").orElseThrow().resourceId());
            assertTrue(io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE
                    .patchouliBindings().resolve("pack:entry", 0).orElseThrow().spanBoth());
            assertEquals("kjs:hello", io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE
                    .guideMeBindings().resolve("ae2:index.md").orElseThrow().resourceId());
            var stickBinding = McmcTooltipApi.resolveBinding(null, "minecraft:stick", null,
                    io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.EMPTY).orElseThrow();
            assertEquals("kjs:cyber", stickBinding.themeId());
            assertEquals(250, stickBinding.width());
            assertTrue(stickBinding.requireShift());
            assertEquals("Hold Shift", stickBinding.shiftHint());
            assertEquals("2.5", McmcDocumentApi.runtimeGlobalsFor("kjs").get("pack.event.rate").asDisplayString());
            assertTrue(McmcDocumentApi.dispatchCustomLink("kjs:hello", "kjs:claim_1"));
            assertTrue(McmcDocumentApi.dispatchCustomLink("kjs:other", "kjs:claim_1"));
            assertFalse(McmcDocumentApi.dispatchCustomLink("kjs:hello", "local:demo"));
            assertEquals(List.of("doc:kjs:claim_1", "claim_1"), clicked);
        } finally {
            McmcKubeJSBindings.INSTANCE.clearAll();
        }
        assertTrue(McmcDocumentApi.findRuntimeDocument("kjs:hello").isEmpty());
        assertTrue(McmcDocumentApi.runtimeThemeJsons().isEmpty());
        assertTrue(McmcTagPresetApi.snapshot().isEmpty());
    }

    @Test
    void customAndPackRuntimeVariablesResolveTogetherAndReloadPreservesJavaModRegistrations() throws Exception {
        String pluginsTxt = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/kubejs.plugins.txt"));
        assertTrue(pluginsTxt.contains("io.github._1nsaneeee.mcmc.integration.kubejs.McmcKubeJSPlugin"),
                "KubeJS 2101 discovers plugins via kubejs.plugins.txt");

        try {
            // Direct Java mod registration (NOT owned by KubeJS)
            McmcDocumentApi.registerDocument("javamod:keep", "# Keep Me");

            // KubeJS-owned registrations
            McmcKubeJSBindings.INSTANCE.setGlobal("kjs", "event.rate", 2.5);
            Runnable undoLink = McmcKubeJSBindings.INSTANCE.onDocLink("kjs:doc", "kjs:act", s -> { });

            var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true);
            var doc = parser.parse(
                    "Tier={{ custom.tier }}, Rate={{ pack.event.rate }}, Count={{ item.count }}",
                    "kjs",
                    Map.of(
                            "custom.tier", new io.github._1nsaneeee.mcmc.data.TypedValue.TextVal("T3"),
                            "item.count", new io.github._1nsaneeee.mcmc.data.TypedValue.IntVal(3)
                    )
            );
            assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
            String text = doc.blocks().toString();
            assertTrue(text.contains("Tier=T3") && text.contains("Rate=2.5") && text.contains("Count=3"),
                    "Expected custom.*, pack.*, and item.* to all resolve: " + text);

            // Individual cancellation handle works without clearAll
            assertTrue(McmcDocumentApi.dispatchCustomLink("kjs:doc", "kjs:act"));
            undoLink.run();
            assertFalse(McmcDocumentApi.dispatchCustomLink("kjs:doc", "kjs:act"));

            // KubeJS reload clears only KJS-owned registrations, preserving Java mod registrations
            McmcKubeJSBindings.INSTANCE.clearOwnedRegistrations();
            assertTrue(McmcDocumentApi.runtimeGlobalsFor("kjs").isEmpty());
            assertTrue(McmcDocumentApi.findRuntimeDocument("javamod:keep").isPresent(),
                    "KJS reload must not wipe Java mod registrations");
        } finally {
            McmcKubeJSBindings.INSTANCE.clearAll();
            McmcDocumentApi.clearRuntimeRegistrations();
            McmcTooltipApi.clearRuntimeRegistrations();
            McmcTagPresetApi.clearRuntimeRegistrations();
        }
    }

    @Test
    void identitySafeHandlesNormalizedIdsBindTagDefaultsAndFaultIsolation() {
        try {
            // 1. Stale handle must NOT delete newer registration or Java Mod override
            Runnable firstUndo = McmcKubeJSBindings.INSTANCE.registerDocument("guide.md", "# V1");
            McmcDocumentApi.registerDocument("local:guide", "# V2 Java Override");
            firstUndo.run();
            firstUndo.run(); // idempotent
            assertEquals("# V2 Java Override", McmcDocumentApi.findRuntimeDocument("guide").orElseThrow());
            assertTrue(McmcKubeJSBindings.INSTANCE.listDocuments().contains("local:guide"));

            // 2. bindTag Map overload defaults to replace_attributes (matching bindTag(tag, doc))
            McmcKubeJSBindings.INSTANCE.bindTag("#minecraft:swords", Map.of("resource", "guide.md"));
            var tagBinding = McmcTooltipApi.resolveBinding(null, "minecraft:iron_sword", "minecraft:swords"::equals,
                    io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.EMPTY).orElseThrow();
            assertEquals(io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.Mode.REPLACE_ATTRIBUTES, tagBinding.mode());
            assertEquals("local:guide", tagBinding.resourceId());

            // 3. Blank docId in onDocLink must be rejected (never widened to global)
            List<String> hits = new ArrayList<>();
            McmcKubeJSBindings.INSTANCE.onDocLink("   ", "kjs:ping", hits::add);
            assertFalse(McmcDocumentApi.dispatchCustomLink("kjs:other", "kjs:ping"));
            assertTrue(hits.isEmpty());

            // 4. Throwing link handler is isolated and does not crash click dispatch
            McmcKubeJSBindings.INSTANCE.onDocLink("kjs:boom", "kjs:crash", t -> {
                throw new IllegalStateException("broken script");
            });
            assertTrue(McmcDocumentApi.dispatchCustomLink("kjs:boom", "kjs:crash"));

            // 5. Runtime updates bump reloadGeneration() so Patchouli/GuideME/FTBQ caches refresh
            int genBefore = io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE.reloadGeneration();
            McmcKubeJSBindings.INSTANCE.registerTheme("kjs:neon", Map.of("extends", "mcmc:dark_host"));
            assertNotEquals(genBefore, io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE.reloadGeneration());
            assertTrue(McmcKubeJSBindings.INSTANCE.listThemes().contains("kjs:neon"));
        } finally {
            McmcKubeJSBindings.INSTANCE.clearAll();
            McmcDocumentApi.clearRuntimeRegistrations();
            McmcTooltipApi.clearRuntimeRegistrations();
            McmcTagPresetApi.clearRuntimeRegistrations();
        }
    }
}
