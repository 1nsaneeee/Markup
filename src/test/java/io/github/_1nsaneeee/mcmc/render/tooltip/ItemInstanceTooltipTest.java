package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.api.McmcTooltipApi;
import io.github._1nsaneeee.mcmc.data.ItemContextData;
import io.github._1nsaneeee.mcmc.data.ItemContextData.ModifierEntry;
import io.github._1nsaneeee.mcmc.data.ItemContextData.Operation;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.integration.script.McmcItemStackBindings;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.render.VanillaTextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ItemInstanceTooltipTest {
    @Test
    void sameSwordTemplateUsesEachInstancesDurabilityAndApplicableModifiers() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        String source = """
                <Item self="true" /> {{ item.durability }}/{{ item.maxDamage }}

                <ItemModifiers slot="mainhand" />
                """;
        var hashes = new java.util.HashSet<String>();
        for (int amount : List.of(2, 9, 13)) {
            // The last two projections differ only by modifier amount.
            int damage = amount == 2 ? 10 : 25;
            var entry = new ModifierEntry("test:power", "Power", false, "mainhand", amount, Operation.ADD_VALUE);
            var context = new ItemContextData("minecraft:diamond_sword", "My sword", 1, damage, 100, List.of(
                    entry, new ModifierEntry("test:both", "Both hands", false, "hand", 0.125, Operation.ADD_MULTIPLIED_BASE),
                    new ModifierEntry("test:other", "Offhand only", false, "offhand", 7, Operation.ADD_VALUE)));
            var doc = parser.parse(source, "local", context.variables());
            assertTrue(doc.diagnostics().isEmpty(), doc.diagnostics().toString());
            var header = assertInstanceOf(BlockNode.Flow.class, doc.blocks().getFirst());
            assertEquals("@self", assertInstanceOf(InlineNode.Item.class, header.children().getFirst()).itemId());
            assertTrue(header.children().toString().contains((100 - damage) + "/100"));
            var rows = assertInstanceOf(BlockNode.Flex.class, doc.blocks().getLast()).children();
            assertEquals(2, rows.size());
            assertTrue(rows.getFirst().toString().contains("Power: +" + amount));
            assertTrue(rows.getLast().toString().contains("+12.5%"));
            assertTrue(entry.isModifierValue());
            assertTrue(hashes.add(doc.sourceHash()));
        }
        assertTrue(parser.parse("<Item self=\"true\" />").blocks().stream().noneMatch(BlockNode.Flow.class::isInstance));
    }

    @Test
    void aSharedLayoutRendersWithTheOriginalStackAndPreservesForeignLines() {
        // JUnit has no loaded world to bind the built-in holder's component defaults.
        var defaults = DataComponentMap.builder()
                .set(DataComponents.DAMAGE, 0)
                .set(DataComponents.MAX_DAMAGE, ToolMaterial.DIAMOND.durability())
                .set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                .set(DataComponents.ITEM_NAME, Component.translatable("item.minecraft.diamond_sword"))
                .build();
        var first = new ItemStack(Holder.direct(Items.DIAMOND_SWORD, defaults));
        var second = first.copy();
        var enchantment = Enchantment.enchantment(Enchantment.definition(HolderSet.direct(Items.DIAMOND_SWORD.builtInRegistryHolder()),
                1, 1, Enchantment.constantCost(1), Enchantment.constantCost(1), 1, EquipmentSlotGroup.MAINHAND))
                .build(Identifier.parse("test:foil"));
        second.enchant(Holder.direct(enchantment), 1);
        assertFalse(first.hasFoil());
        assertTrue(second.hasFoil());

        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        var binding = new ItemTooltipBindings.BindingEntry("sword", null, "local",
                ItemTooltipBindings.Mode.REPLACE_ATTRIBUTES, 180, false, null);
        var document = parser.parse("<Item self=\"true\" />", "local",
                Map.of("item.id", new TypedValue.TextVal("minecraft:diamond_sword")));
        var resolved = new McmcResourceManager.BoundItemTooltip(binding, document, DocumentTheme.VANILLA, 1);
        var layout = ItemTooltipTakeoverHandler.prepareCard(resolved, VanillaTextRenderBackend.INSTANCE, 180, 100).orElseThrow();
        assertNull(layout.contextStack());
        assertTrue(layout.tree().ops().stream().anyMatch(op -> op instanceof RenderTree.DrawOp.ItemDraw item
                && item.itemId().equals("@self")));
        var foreign = Either.<FormattedText, TooltipComponent>right(new TooltipComponent() {});
        var name = Either.<FormattedText, TooltipComponent>left(Component.literal("Original name"));
        for (var stack : List.of(first, second)) {
            int damage = stack == first ? 41 : 227;
            stack.setDamageValue(damage);
            assertEquals(damage, stack.getDamageValue());
            var card = layout.withStack(stack);
            var line = PreparedAttributeLine.of(card).copy().append("Other mod");
            var entries = new ArrayList<>(List.of(name, Either.<FormattedText, TooltipComponent>left(line), foreign));
            assertTrue(PreparedAttributeLine.appendPreparedCard(entries));
            assertEquals(4, entries.size());
            assertEquals(name, entries.getFirst());
            assertEquals("Other mod", entries.get(1).left().orElseThrow().getString());
            assertEquals(foreign, entries.get(2));
            assertEquals(Either.right(card), entries.getLast());
            assertSame(stack, card.contextStack());
            assertFalse(PreparedAttributeLine.appendPreparedCard(entries));
        }
    }

    @Test
    void exactMatchWinsAndOverlappingTagsHaveStablePriority() {
        var bindings = new ItemTooltipBindings(ItemTooltipBindings.parseJson("local", """
                {"items":{
                  "#test:first":"shared", "#test:second":"other",
                  "test:diamond_sword":"specific", "test:disabled":{"enabled":false}
                }}
                """));
        assertEquals("specific", bindings.resolve("test:diamond_sword", tag -> true).orElseThrow().resourceId());
        assertEquals("shared", bindings.resolve("test:iron_sword", tag -> true).orElseThrow().resourceId());
        assertEquals("other", bindings.resolve("test:iron_sword", "test:second"::equals).orElseThrow().resourceId());
        assertTrue(bindings.resolve("test:disabled", tag -> true).isEmpty());
        assertTrue(bindings.resolve("test:iron_sword", tag -> false).isEmpty());
    }

    @Test
    void onlyVisibleAndExpandedAttributeCardsCanSkipVanillaAttributes() {
        var binding = new ItemTooltipBindings.BindingEntry("sword", "markup:vanilla", "local",
                ItemTooltipBindings.Mode.parse("replace_attributes", null), 180, true, "Expand");
        var tree = new RenderTree(100, 8, List.of(new RenderTree.DrawOp.Rect(0, 0, 8, 8, -1)), List.of());
        assertFalse(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(binding, null, true));
        assertFalse(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(binding, tree, false));
        assertTrue(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(binding, tree, true));
        assertEquals(ItemTooltipTakeoverPlanner.Decision.APPEND_CARD, ItemTooltipTakeoverPlanner.plan(binding, tree, true));
        var append = new ItemTooltipBindings.BindingEntry("sword", null, "local", ItemTooltipBindings.Mode.APPEND, 180, false, null);
        assertFalse(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(append, tree, true));
    }

    @Test
    void cancellingOneOfTwoIdenticalItemCallbacksLeavesTheOtherRegistered() {
        var stack = new ItemStack(Holder.direct(Items.STICK));
        java.util.function.Predicate<ItemStack> matcher = item -> true;
        java.util.function.Function<ItemStack, Map<String, Object>> provider = item -> Map.of("custom.tier", "Rare");
        var firstRule = McmcTooltipApi.bindPredicate(matcher, "kjs:card", "replace", 200);
        var secondRule = McmcTooltipApi.bindPredicate(matcher, "kjs:card", "replace", 200);
        var firstProvider = McmcTooltipApi.registerContextProvider(provider);
        var secondProvider = McmcTooltipApi.registerContextProvider(provider);
        try {
            firstRule.run();
            firstRule.run();
            firstProvider.run();
            firstProvider.run();
            assertTrue(McmcTooltipApi.resolveBinding(stack, "minecraft:stick", null, ItemTooltipBindings.EMPTY).isPresent());
            assertEquals(new TypedValue.TextVal("Rare"), McmcTooltipApi.collectExtraVariables(stack).get("custom.tier"));
        } finally {
            secondRule.run();
            secondProvider.run();
        }
    }

    @Test
    void attachedDocumentsUseTheRegisteredTooltipWidthDefault() {
        var stack = new ItemStack(Holder.direct(Items.STICK));
        McmcItemStackBindings.INSTANCE.attachDocument(stack,
                Map.of("resource", "local:card", "width", 0, "requireShift", true, "shiftHint", "Expand"));

        var binding = McmcTooltipApi.resolveInlineCustomData(stack).orElseThrow();
        assertEquals(ItemTooltipBindings.DEFAULT_WIDTH, binding.width());
        assertTrue(binding.requireShift());
        assertEquals("Expand", binding.shiftHint());
    }
}
