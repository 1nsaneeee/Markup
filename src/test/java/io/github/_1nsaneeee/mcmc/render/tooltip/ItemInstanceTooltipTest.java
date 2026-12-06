package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.data.ItemContextData;
import io.github._1nsaneeee.mcmc.data.ItemContextData.ModifierEntry;
import io.github._1nsaneeee.mcmc.data.ItemContextData.Operation;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.render.VanillaTextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.fml.loading.LoadingModList;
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
        String previousHash = null;
        for (int damage : List.of(10, 25)) {
            var entry = new ModifierEntry("test:power", "Power", false, "mainhand", damage, Operation.ADD_VALUE);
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
            assertTrue(rows.getFirst().toString().contains("Power: +" + damage));
            assertTrue(rows.getLast().toString().contains("+12.5%"));
            assertTrue(entry.isModifierValue());
            assertNotEquals(previousHash, doc.sourceHash());
            previousHash = doc.sourceHash();
        }
        assertTrue(parser.parse("<Item self=\"true\" />").blocks().stream().noneMatch(BlockNode.Flow.class::isInstance));
    }

    @Test
    void realStackModifiersAndEnchantmentStayWithTheCardThatWasPrepared() {
        if (LoadingModList.get() == null) {
            LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        }
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var first = new ItemStack(Items.DIAMOND_SWORD);
        var second = first.copy();
        var enchantment = Enchantment.enchantment(Enchantment.definition(HolderSet.direct(Items.DIAMOND_SWORD.builtInRegistryHolder()),
                1, 1, Enchantment.constantCost(1), Enchantment.constantCost(1), 1, EquipmentSlotGroup.MAINHAND))
                .build(ResourceLocation.parse("test:foil"));
        second.enchant(Holder.direct(enchantment), 1);
        assertFalse(first.hasFoil());
        assertTrue(second.hasFoil());

        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        var binding = new ItemTooltipBindings.BindingEntry("sword", null, "local",
                ItemTooltipBindings.Mode.REPLACE_ATTRIBUTES, 180, false, null);
        var foreign = Either.<FormattedText, TooltipComponent>right(new TooltipComponent() {});
        var name = Either.<FormattedText, TooltipComponent>left(Component.literal("Original name"));
        String previousHash = null;
        for (var stack : List.of(first, second)) {
            // Equal id, damage and count: only modifiers (and the live visual) distinguish these.
            stack.setDamageValue(41);
            int amount = stack == first ? 2 : 9;
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(ResourceLocation.parse("test:power"), amount, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND).build());
            var variables = ItemTooltipTakeoverHandler.itemVariables("minecraft:diamond_sword", stack);
            var list = assertInstanceOf(ItemContextData.ModifierList.class, variables.get("item.modifiers"));
            assertEquals(amount, list.entries().getFirst().amount());
            var document = parser.parse("<Item self=\"true\" />", "local", variables);
            assertNotEquals(previousHash, document.sourceHash());
            previousHash = document.sourceHash();
            var resolved = new McmcResourceManager.BoundItemTooltip(binding, document, DocumentTheme.VANILLA, 1);
            var layout = ItemTooltipTakeoverHandler.prepareCard(resolved, VanillaTextRenderBackend.INSTANCE, 180, 100).orElseThrow();
            assertNull(layout.contextStack());
            assertTrue(layout.tree().ops().stream().anyMatch(op -> op instanceof RenderTree.DrawOp.ItemDraw item
                    && item.itemId().equals("@self")));
            var card = layout.withStack(stack);
            var entries = new ArrayList<>(List.of(name, Either.<FormattedText, TooltipComponent>left(PreparedAttributeLine.of(card)), foreign));
            assertTrue(PreparedAttributeLine.appendPreparedCard(entries));
            assertEquals(List.of(name, foreign, Either.right(card)), entries);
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
        var binding = new ItemTooltipBindings.BindingEntry("sword", "mcmc:vanilla", "local",
                ItemTooltipBindings.Mode.parse("replace_attributes", null), 180, true, "Expand");
        var tree = new RenderTree(100, 8, List.of(new RenderTree.DrawOp.Rect(0, 0, 8, 8, -1)), List.of());
        assertFalse(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(binding, null, true));
        assertFalse(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(binding, tree, false));
        assertTrue(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(binding, tree, true));
        assertEquals(ItemTooltipTakeoverPlanner.Decision.APPEND_CARD, ItemTooltipTakeoverPlanner.plan(binding, tree, true));
        var append = new ItemTooltipBindings.BindingEntry("sword", null, "local", ItemTooltipBindings.Mode.APPEND, 180, false, null);
        assertFalse(ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(append, tree, true));
    }
}
