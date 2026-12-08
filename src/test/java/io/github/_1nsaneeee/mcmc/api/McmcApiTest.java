package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.integration.script.McmcScriptBindings;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McmcApiTest {
    private final McmcScriptBindings bindings = new McmcScriptBindings();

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
    void scriptBindingsFacadeDelegatesToPublicApisAndClearsCleanly() {
        List<String> clicked = new ArrayList<>();
        int docRev = McmcDocumentApi.revision();
        try {
            bindings.registerDocument("kjs:hello", "# Hello");
            bindings.registerTemplate("kjs:tpl", "<Template>Body</Template>");
            bindings.registerTheme("kjs:cyber", Map.of(
                    "extends", "markup:dark_host",
                    "colors", Map.of("heading", "#12ABCD")
            ));
            bindings.bindFtbQuest("1A2B3C4D5E6F0099", "kjs:hello", "kjs:cyber", 300);
            bindings.bindItem("minecraft:stick", Map.of(
                    "resource", "kjs:hello",
                    "mode", "append",
                    "theme", "kjs:cyber",
                    "width", 250,
                    "requireShift", true,
                    "shiftHint", "Hold Shift"
            ));
            bindings.setGlobal("kjs", "event.rate", 2.5);
            bindings.registerPreset("Mana", "Stat", Map.of("unit", "MP"));
            bindings.onDocLink("kjs:hello", "kjs:claim_1", t -> clicked.add("doc:" + t));
            bindings.onLink("kjs:", clicked::add);

            assertTrue(McmcDocumentApi.revision() > docRev);
            assertEquals("# Hello", McmcDocumentApi.findRuntimeDocument("kjs:hello").orElseThrow());
            assertEquals("<Template>Body</Template>", McmcDocumentApi.findRuntimeTemplate("kjs:tpl").orElseThrow());
            assertEquals(0xFF12ABCD, io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE
                    .getTheme("kjs:cyber").resolveColorRef("heading"));
            assertEquals("kjs:hello", io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE
                    .ftbQuestsBindings().resolve("1A2B3C4D5E6F0099").orElseThrow().resourceId());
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
            bindings.clearAll();
        }
        assertTrue(McmcDocumentApi.findRuntimeDocument("kjs:hello").isEmpty());
        assertTrue(McmcDocumentApi.runtimeThemeJsons().isEmpty());
        assertTrue(McmcTagPresetApi.snapshot().isEmpty());
    }

    @Test
    void kubeGroovyDiscoversSeparateCommonAndPhysicalClientPlugins() throws Exception {
        try (var pluginDefinitions = getClass().getResourceAsStream("/kubegroovy.plugins.txt")) {
            assertNotNull(pluginDefinitions, "KubeGroovy discovers plugins via kubegroovy.plugins.txt");
            assertEquals(List.of(
                    "io.github._1nsaneeee.mcmc.integration.kubegroovy.McmcKubeGroovyPlugin",
                    "io.github._1nsaneeee.mcmc.integration.kubegroovy.McmcKubeGroovyClientPlugin client"
            ), new String(pluginDefinitions.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
        }
        try (var kubeJsDefinitions = getClass().getResourceAsStream("/kubejs.plugins.txt")) {
            assertNotNull(kubeJsDefinitions, "KubeJS discovers plugins via kubejs.plugins.txt");
            assertEquals(List.of(
                    "io.github._1nsaneeee.mcmc.integration.kubejs.McmcKubeJSPlugin"
            ), new String(kubeJsDefinitions.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
        }
    }

    @Test
    void customAndPackRuntimeVariablesResolveTogetherAndReloadPreservesJavaModRegistrations() {
        try {
            // Direct Java mod registration
            McmcDocumentApi.registerDocument("javamod:keep", "# Keep Me");

            bindings.setGlobal("kjs", "event.rate", 2.5);
            Runnable undoLink = bindings.onDocLink("kjs:doc", "kjs:act", s -> { });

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

            bindings.clearAll();
            assertTrue(McmcDocumentApi.runtimeGlobalsFor("kjs").isEmpty());
            assertTrue(McmcDocumentApi.findRuntimeDocument("javamod:keep").isPresent(),
                    "Script reload must not wipe Java mod registrations");
        } finally {
            bindings.clearAll();
            McmcDocumentApi.clearRuntimeRegistrations();
            McmcTooltipApi.clearRuntimeRegistrations();
            McmcTagPresetApi.clearRuntimeRegistrations();
        }
    }

    @Test
    void identitySafeHandlesNormalizedIdsBindTagDefaultsAndFaultIsolation() {
        try {
            // 1. Stale handle must NOT delete newer registration or Java Mod override
            Runnable firstUndo = bindings.registerDocument("guide.md", "# V1");
            McmcDocumentApi.registerDocument("local:guide", "# V2 Java Override");
            firstUndo.run();
            firstUndo.run(); // idempotent
            assertEquals("# V2 Java Override", McmcDocumentApi.findRuntimeDocument("guide").orElseThrow());
            assertTrue(bindings.listDocuments().contains("local:guide"));

            // 2. bindTag Map overload defaults to replace_attributes (matching bindTag(tag, doc))
            bindings.bindTag("#minecraft:swords", Map.of("resource", "guide.md"));
            var tagBinding = McmcTooltipApi.resolveBinding(null, "minecraft:iron_sword", "minecraft:swords"::equals,
                    io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.EMPTY).orElseThrow();
            assertEquals(io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.Mode.REPLACE_ATTRIBUTES, tagBinding.mode());
            assertEquals("local:guide", tagBinding.resourceId());

            // 3. Blank docId in onDocLink must be rejected (never widened to global)
            List<String> hits = new ArrayList<>();
            bindings.onDocLink("   ", "kjs:ping", hits::add);
            assertFalse(McmcDocumentApi.dispatchCustomLink("kjs:other", "kjs:ping"));
            assertTrue(hits.isEmpty());

            // 4. Throwing link handler is isolated and does not crash click dispatch
            bindings.onDocLink("kjs:boom", "kjs:crash", t -> {
                throw new IllegalStateException("broken script");
            });
            assertTrue(McmcDocumentApi.dispatchCustomLink("kjs:boom", "kjs:crash"));

            // 5. Runtime updates bump reloadGeneration() so host caches refresh
            int genBefore = io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE.reloadGeneration();
            bindings.registerTheme("kjs:neon", Map.of("extends", "markup:dark_host"));
            assertNotEquals(genBefore, io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE.reloadGeneration());
            assertTrue(bindings.listThemes().contains("kjs:neon"));
        } finally {
            bindings.clearAll();
            McmcDocumentApi.clearRuntimeRegistrations();
            McmcTooltipApi.clearRuntimeRegistrations();
            McmcTagPresetApi.clearRuntimeRegistrations();
        }
    }

    @Test
    void scriptUnregisterByIdLeavesCurrentJavaRegistrationAlone() {
        try {
            bindings.registerDocument("kjs:shared", "# Script");
            McmcDocumentApi.registerDocument("kjs:shared", "# Java");
            bindings.unregisterDocument("kjs:shared.md");
            assertEquals("# Java", McmcDocumentApi.findRuntimeDocument("kjs:shared").orElseThrow());

            bindings.registerDocument("private.md", "# Script");
            bindings.unregisterDocument("local:private");
            assertTrue(McmcDocumentApi.findRuntimeDocument("private").isEmpty());
        } finally {
            bindings.clearAll();
            McmcDocumentApi.clearRuntimeRegistrations();
        }
    }

    @Test
    void cancellingTheSameLinkHandleTwiceLeavesTheSecondRegistration() {
        var calls = new ArrayList<String>();
        java.util.function.Consumer<String> callback = calls::add;
        var first = McmcDocumentApi.registerLinkHandler("kjs:same", callback);
        var second = McmcDocumentApi.registerLinkHandler("kjs:same", callback);
        try {
            first.run();
            first.run();
            assertTrue(McmcDocumentApi.dispatchCustomLink("kjs:same"));
            assertEquals(List.of("kjs:same"), calls);
            second.run();
            assertFalse(McmcDocumentApi.dispatchCustomLink("kjs:same"));
        } finally {
            first.run();
            second.run();
        }
    }

    @Test
    void runtimeThemeLookupAcceptsTheSameBareIdAsRegistration() {
        var undo = bindings.registerTheme("test_theme", Map.of("colors", Map.of("heading", "#12ABCD")));
        try {
            var theme = io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE.getTheme("test_theme");
            assertEquals("local:test_theme", theme.id());
            assertEquals(0xFF12ABCD, theme.resolveColorRef("heading"));
        } finally {
            undo.run();
        }
    }

    @Test
    void themeMapTreatsNestedCharSequencesAsText() {
        var undo = bindings.registerTheme("kjs:interpolated", Map.of(
                "colors", Map.of("heading", new InterpolatedText("#12ABCD")),
                "spacing", Map.of("paragraph", 12)
        ));
        try {
            var theme = io.github._1nsaneeee.mcmc.resource.McmcResourceManager.INSTANCE
                    .getTheme("kjs:interpolated");
            assertAll(
                    () -> assertEquals(0xFF12ABCD, theme.resolveColorRef("heading")),
                    () -> assertEquals(12, theme.paragraphSpacing())
            );
        } finally {
            undo.run();
        }
    }

    @Test
    void tooltipRegistrationWithoutAResourceDoesNotMaskAnExistingBinding() {
        try {
            bindings.bindItem("minecraft:stick", "kjs:card");
            bindings.bindItem("minecraft:stick", Map.of("width", 250));
            var entry = McmcTooltipApi.resolveBinding(null, "minecraft:stick", null,
                    io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.EMPTY).orElseThrow();
            assertEquals("kjs:card", entry.resourceId());
        } finally {
            bindings.clearAll();
        }
    }

    @Test
    void overlappingRuntimeTooltipTagsUseTheSamePriorityAsJsonTags() {
        try {
            for (String tag : List.of("test:z", "test:hidden", "test:first", "test:alpha", "test:omega")) {
                bindings.bindTag(tag, tag);
            }
            var entry = McmcTooltipApi.resolveBinding(null, "minecraft:stick", tag -> true,
                    io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.EMPTY).orElseThrow();
            assertEquals("test:alpha", entry.resourceId());
        } finally {
            bindings.clearAll();
        }
    }

    @Test
    void integralScriptDoublesCanBeUsedAsIntegerPresetAttributesAndTemplateParameters() {
        assertIntegerPresetAndTemplateParameters(4.0, 42.0);
    }

    @Test
    void integralScriptDecimalsCanBeUsedAsIntegerPresetAttributesAndTemplateParameters() {
        assertIntegerPresetAndTemplateParameters(new BigDecimal("4.0"), new BigDecimal("42.0"));
    }

    private void assertIntegerPresetAndTemplateParameters(Number padding, Number count) {
        try {
            bindings.registerPreset("ScriptBox", "Box", Map.of("pad", padding));
            bindings.registerTemplate("kjs:count", "<Template params=\"count:int\">Count: {{ param.count }}</Template>");
            bindings.setGlobal("kjs", "count", count);
            var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true,
                    io.github._1nsaneeee.mcmc.data.VariableStore.EMPTY,
                    new io.github._1nsaneeee.mcmc.data.TagPresetRegistry(McmcTagPresetApi.snapshot()),
                    McmcDocumentApi::findRuntimeTemplate, java.util.Locale.ROOT, java.util.function.UnaryOperator.identity());

            var doc = parser.parse("""
                    <ScriptBox>Content</ScriptBox>

                    <Include src="kjs:count" count="{{ pack.count }}" />
                    """, "kjs");

            assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
            var box = assertInstanceOf(BlockNode.Box.class, doc.blocks().getFirst());
            assertEquals(4, box.style().padTop());
            assertTrue(doc.blocks().getLast().toString().contains("Count: 42"));
        } finally {
            bindings.clearAll();
        }
    }

    @Test
    void scriptDecimalsAreConvertedToIntegersOnlyWhenExactAndInRange() {
        try {
            bindings.setGlobal("kjs", "min", new BigDecimal("-9223372036854775808.0"));
            bindings.setGlobal("kjs", "max", new BigDecimal("9223372036854775807.0"));
            bindings.setGlobal("kjs", "outOfRange", new BigDecimal("9223372036854775808.0"));
            bindings.setGlobal("kjs", "fraction", new BigDecimal("2.5"));
            bindings.setGlobal("kjs", "nearInteger", new BigDecimal("4.0000000000000000001"));

            var globals = McmcDocumentApi.runtimeGlobalsFor("kjs");
            assertAll(
                    () -> assertEquals(new TypedValue.IntVal(Long.MIN_VALUE), globals.get("pack.min")),
                    () -> assertEquals(new TypedValue.IntVal(Long.MAX_VALUE), globals.get("pack.max")),
                    () -> assertInstanceOf(TypedValue.DecimalVal.class, globals.get("pack.outOfRange")),
                    () -> assertEquals(new TypedValue.DecimalVal(2.5), globals.get("pack.fraction")),
                    () -> assertInstanceOf(TypedValue.DecimalVal.class, globals.get("pack.nearInteger"))
            );
        } finally {
            bindings.clearAll();
        }
    }

    private record InterpolatedText(String text) implements CharSequence {
        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return text.subSequence(start, end);
        }

        @Override
        public String toString() {
            return text;
        }
    }
}
