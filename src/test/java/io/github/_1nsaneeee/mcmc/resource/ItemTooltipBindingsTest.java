package io.github._1nsaneeee.mcmc.resource;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemTooltipBindingsTest {

    @Test
    void qualifiesBareReferencesButPreservesExplicitNamespaces() {
        var bindings = new ItemTooltipBindings(ItemTooltipBindings.parseJson("local", """
                {"items":{
                  "minecraft:stone":"stone",
                  "minecraft:diamond_sword":{"resource":"sword","namespace":"pack"},
                  "minecraft:furnace":{"resource":"markup:furnace","namespace":"pack"}
                }}
                """));

        assertEquals("local:stone", bindings.resolve("minecraft:stone").orElseThrow().documentId());
        assertEquals("pack:sword", bindings.resolve("minecraft:diamond_sword").orElseThrow().documentId());
        assertEquals("markup:furnace", bindings.resolve("minecraft:furnace").orElseThrow().documentId());
    }

    @Test
    void canDisableAResourcePackBindingWithoutNamingADocument() {
        var pack = ItemTooltipBindings.parseJson("example", "pack", """
                {"items":{"minecraft:stone":"stone"}}
                """);
        var local = ItemTooltipBindings.parseJson("local", "local config", """
                {"items":{"minecraft:stone":{"enabled":false}}}
                """);
        var merged = new java.util.LinkedHashMap<>(pack);
        merged.putAll(local);
        var bindings = new ItemTooltipBindings(merged);
        assertTrue(bindings.resolve("minecraft:stone").isEmpty());
        assertEquals("local config", bindings.inspect("minecraft:stone").orElseThrow().source());
    }

    @Test
    void parsesAppendReplaceAndShiftSettings() {
        String json = """
                {
                  "defaults": {
                    "theme": "markup:dark_host",
                    "mode": "append",
                    "width": 220,
                    "requireShift": false
                  },
                  "items": {
                    "minecraft:diamond_sword": {
                      "resource": "markup:tooltip_diamond_sword",
                      "mode": "replace",
                      "width": 240
                    },
                    "minecraft:blast_furnace": {
                      "resource": "markup:tooltip_blast_furnace",
                      "requireShift": true,
                      "shiftHint": "按住 [Shift] 展开技能与属性"
                    },
                    "minecraft:furnace": "local:furnace_tip"
                  }
                }
                """;

        Map<String, ItemTooltipBindings.BindingEntry> map = ItemTooltipBindings.parseJson("markup", json);
        ItemTooltipBindings bindings = new ItemTooltipBindings(map);

        assertEquals(3, bindings.size());

        Optional<ItemTooltipBindings.BindingEntry> sword = bindings.resolve("MINECRAFT:DIAMOND_SWORD");
        assertTrue(sword.isPresent());
        assertEquals(ItemTooltipBindings.Mode.REPLACE, sword.get().mode());
        assertEquals(240, sword.get().width());
        assertFalse(sword.get().requireShift());

        Optional<ItemTooltipBindings.BindingEntry> blast = bindings.resolve("minecraft:blast_furnace");
        assertTrue(blast.isPresent());
        assertEquals(ItemTooltipBindings.Mode.APPEND, blast.get().mode());
        assertTrue(blast.get().requireShift());
        assertEquals("按住 [Shift] 展开技能与属性", blast.get().shiftHint());

        Optional<ItemTooltipBindings.BindingEntry> furnace = bindings.resolve("minecraft:furnace");
        assertTrue(furnace.isPresent());
        assertEquals("local:furnace_tip", furnace.get().resourceId());
        assertEquals(220, furnace.get().width());
    }

    @Test
    void instanceIdWinsOverExactItemAndTag() {
        var bindings = new ItemTooltipBindings(ItemTooltipBindings.parseJson("local", """
                {
                  "items": {
                    "id:solaris_riftblade": { "resource": "local:tooltip_diamond_sword", "mode": "replace", "width": 244 },
                    "minecraft:diamond_sword": { "resource": "local:generic_diamond", "mode": "append" },
                    "#minecraft:swords": { "resource": "local:tooltip_sword", "mode": "replace_attributes" }
                  }
                }
                """));

        var special = bindings.resolve("minecraft:diamond_sword", "solaris_riftblade", "minecraft:swords"::equals);
        assertTrue(special.isPresent());
        assertEquals("local:tooltip_diamond_sword", special.get().resourceId());
        assertEquals(ItemTooltipBindings.Mode.REPLACE, special.get().mode());

        var normalDiamond = bindings.resolve("minecraft:diamond_sword", null, "minecraft:swords"::equals);
        assertTrue(normalDiamond.isPresent());
        assertEquals("local:generic_diamond", normalDiamond.get().resourceId());

        var ironSword = bindings.resolve("minecraft:iron_sword", null, "minecraft:swords"::equals);
        assertTrue(ironSword.isPresent());
        assertEquals("local:tooltip_sword", ironSword.get().resourceId());
    }

    @Test
    void runtimeApiBindingsOverrideJsonAndClearCleanly() {
        var json = new ItemTooltipBindings(ItemTooltipBindings.parseJson("local", """
                {
                  "items": {
                    "#minecraft:swords": { "resource": "local:tooltip_sword", "mode": "replace_attributes" }
                  }
                }
                """));
        try {
            io.github._1nsaneeee.mcmc.api.McmcTooltipApi.bindItem(
                    "minecraft:iron_sword",
                    io.github._1nsaneeee.mcmc.api.McmcTooltipApi.TooltipSpec.replace("kjs:iron_blade", 230)
            );
            var resolved = io.github._1nsaneeee.mcmc.api.McmcTooltipApi.resolveBinding(
                    null, "minecraft:iron_sword", "minecraft:swords"::equals, json
            );
            assertTrue(resolved.isPresent());
            assertEquals("kjs:iron_blade", resolved.get().resourceId());
            assertEquals(ItemTooltipBindings.Mode.REPLACE, resolved.get().mode());
            assertEquals(230, resolved.get().width());
        } finally {
            io.github._1nsaneeee.mcmc.api.McmcTooltipApi.clearRuntimeRegistrations();
        }
        var afterClear = io.github._1nsaneeee.mcmc.api.McmcTooltipApi.resolveBinding(
                null, "minecraft:iron_sword", "minecraft:swords"::equals, json
        );
        assertTrue(afterClear.isPresent());
        assertEquals("local:tooltip_sword", afterClear.get().resourceId());
    }
}
