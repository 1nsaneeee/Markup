package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.api.McmcTooltipApi;
import io.github._1nsaneeee.mcmc.data.ItemContextData;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.render.VanillaTextRenderBackend;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.neoforged.neoforge.client.event.AddAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Hooks NeoForge's native RenderTooltipEvent.GatherComponents so any ItemStack bound in
 * assets/<ns>/markup/bindings/tooltips.json or config/markup/bindings/tooltips.json
 * renders a rich Markup declarative card (append or replace mode, with optional Shift expand).
 */
public final class ItemTooltipTakeoverHandler {
    private static final int MAX_CACHED_CARDS = 128;
    // Accessed on the client render thread, before updating the host tooltip.
    private static final Map<CardKey, Optional<McmcTooltipData>> CARDS =
            new LinkedHashMap<>(16, 0.75f, true);
    // The skip and add events share one context per tooltip build (even for nested builds).
    private static final Map<AttributeTooltipContext, Component> ATTRIBUTE_LINES = new WeakHashMap<>();

    private ItemTooltipTakeoverHandler() {
    }

    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(McmcTooltipData.class, McmcClientTooltipComponent::new);
    }

    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        if (PreparedAttributeLine.appendPreparedCard(event.getTooltipElements())) {
            return;
        }
        ItemStack stack = event.getItemStack();
        loadTooltip(stack, binding -> true).ifPresent(resolved -> {
            var card = prepareForHost(resolved, stack, event.getScreenWidth(), event.getScreenHeight(),
                    event.getTooltipElements().size());
            apply(event.getTooltipElements(), resolved.binding(), Screen.hasShiftDown(), card);
        });
    }

    public static void onGatherSkippedAttributes(GatherSkippedAttributeTooltipsEvent event) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || !client.isSameThread() || client.level == null || event.isSkippingAll()
                || event.getContext().flag().shouldDisplayAllInformation()) {
            return;
        }
        boolean shift = Screen.hasShiftDown();
        ItemStack stack = event.getStack();
        loadTooltip(stack, binding -> binding.mode() == ItemTooltipBindings.Mode.REPLACE_ATTRIBUTES
                && (!binding.requireShift() || shift)).ifPresent(resolved -> {
            var window = client.getWindow();
            var card = prepareForHost(resolved, stack, window.getGuiScaledWidth(), window.getGuiScaledHeight(), 0);
            if (ItemTooltipTakeoverPlanner.shouldSkipVanillaAttributes(resolved.binding(),
                    card.map(McmcTooltipData::tree).orElse(null), shift)) {
                ATTRIBUTE_LINES.put(event.getContext(), PreparedAttributeLine.of(card.orElseThrow()));
                event.setSkipAll(true);
            }
        });
    }

    public static void onAddAttributeTooltips(AddAttributeTooltipsEvent event) {
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.isSameThread()) {
            var line = ATTRIBUTE_LINES.remove(event.getContext());
            if (line != null) {
                event.addTooltipLines(line);
            }
        }
    }

    private static Optional<McmcResourceManager.BoundItemTooltip> loadTooltip(
            ItemStack stack, Predicate<ItemTooltipBindings.BindingEntry> needed) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (itemKey == null) {
            return Optional.empty();
        }
        String itemId = itemKey.toString();
        try {
            return McmcResourceManager.INSTANCE.loadHostItemTooltip(bindings ->
                    McmcTooltipApi.resolveBinding(stack, itemId, tag -> hasTag(stack, tag), bindings).filter(needed),
                    () -> itemVariables(itemId, stack));
        } catch (RuntimeException ex) {
            McmcMod.LOGGER.warn("Cannot compile Markup tooltip for {}", itemId, ex);
            return Optional.empty();
        }
    }

    private static boolean hasTag(ItemStack stack, String tag) {
        var id = ResourceLocation.tryParse(tag);
        return id != null && stack.is(TagKey.create(Registries.ITEM, id));
    }

    private static Optional<McmcTooltipData> prepareForHost(McmcResourceManager.BoundItemTooltip resolved,
                                                            ItemStack stack, int screenWidth, int screenHeight, int hostLines) {
        var binding = resolved.binding();
        TextRenderBackend backend = VanillaTextRenderBackend.getDefault();
        int availableW = screenWidth > 0 ? screenWidth - 24 : binding.width();
        int width = Math.min(binding.width(), availableW);
        int hostTextHeight = binding.mode() == ItemTooltipBindings.Mode.REPLACE ? 0 : hostLines * 10;
        return prepareCard(resolved, backend, width, screenHeight - 24 - hostTextHeight)
                .map(card -> card.withStack(stack));
    }

    static Optional<McmcTooltipData> prepareCard(McmcResourceManager.BoundItemTooltip resolved,
                                                 TextRenderBackend backend, int width, int height) {
        DocumentTheme theme = resolved.theme();
        CardKey key = new CardKey(resolved.generation(), ExternalContent.revision(),
                McmcTagPresetApi.revision(), McmcDocumentApi.revision(),
                resolved.document().sourceHash(), theme.id(), backend, width, height);
        Optional<McmcTooltipData> card = CARDS.computeIfAbsent(key, ignored -> {
            try {
                return McmcTooltipData.prepare(resolved.document(), theme, backend, width, height);
            } catch (RuntimeException ex) {
                McmcMod.LOGGER.warn("Cannot prepare Markup tooltip {}", resolved.binding().documentId(), ex);
                return Optional.empty();
            }
        });
        if (CARDS.size() > MAX_CACHED_CARDS) {
            CARDS.remove(CARDS.keySet().iterator().next());
        }
        return card;
    }

    public static Map<String, TypedValue> itemVariables(String itemId, ItemStack stack) {
        var modifiers = new ArrayList<ItemContextData.ModifierEntry>();
        for (var group : EquipmentSlotGroup.values()) {
            stack.forEachModifier(group, (attribute, modifier) -> {
                String key = attribute.value().getDescriptionId();
                String id = attribute.unwrapKey().map(k -> k.location().toString()).orElse(key);
                modifiers.add(new ItemContextData.ModifierEntry(id, key, true, group.getSerializedName(),
                        modifier.amount(), ItemContextData.Operation.valueOf(modifier.operation().name())));
            });
        }
        Map<String, TypedValue> base = new ItemContextData(itemId, stack.getHoverName().getString(), stack.getCount(),
                stack.getDamageValue(), stack.getMaxDamage(), stack.isEnchanted(), modifiers).variables();
        Map<String, TypedValue> extra = McmcTooltipApi.collectExtraVariables(stack);
        if (extra.isEmpty()) {
            return base;
        }
        Map<String, TypedValue> merged = new LinkedHashMap<>(base);
        merged.putAll(extra);
        return merged;
    }

    static void apply(
            List<Either<FormattedText, TooltipComponent>> entries, ItemTooltipBindings.BindingEntry binding,
            boolean shiftDown, Optional<McmcTooltipData> card
    ) {
        var decision = ItemTooltipTakeoverPlanner.plan(binding, card.map(McmcTooltipData::tree).orElse(null), shiftDown);
        switch (decision) {
            case PASS_THROUGH -> { }
            case APPEND_SHIFT_HINT -> {
                Component hint = binding.shiftHint() == null || binding.shiftHint().isBlank()
                        ? Component.translatable("markup.tooltip.shift_hint")
                        : Component.literal(binding.shiftHint());
                entries.add(Either.left(hint.copy().withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
            }
            case APPEND_CARD -> entries.add(Either.right(card.orElseThrow()));
            case REPLACE_WITH_CARD -> {
                entries.clear();
                entries.add(Either.right(card.orElseThrow()));
            }
        }
    }

    private record CardKey(int generation, int externalRevision, int presetRevision, int documentRevision,
                           String sourceHash, String themeId,
                           TextRenderBackend backend, int width, int height) {
    }
}
