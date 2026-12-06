package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.render.VanillaTextRenderBackend;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Hooks NeoForge's native RenderTooltipEvent.GatherComponents so any ItemStack bound in
 * assets/<ns>/mcmc/bindings/tooltips.json or config/mcmc/bindings/tooltips.json
 * renders a rich MCMC declarative card (append or replace mode, with optional Shift expand).
 */
public final class ItemTooltipTakeoverHandler {
    private static final String DEFAULT_SHIFT_HINT = "按住 [Shift] 查看完整属性与技能";
    private static final int MAX_CACHED_CARDS = 128;
    // Accessed on the client render thread, before updating the host tooltip.
    private static final Map<CardKey, Optional<McmcTooltipData>> CARDS =
            new LinkedHashMap<>(16, 0.75f, true);

    private ItemTooltipTakeoverHandler() {
    }

    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(McmcTooltipData.class, McmcClientTooltipComponent::new);
    }

    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (itemKey == null) {
            return;
        }
        String itemId = itemKey.toString();
        Optional<McmcResourceManager.BoundItemTooltip> tooltip;
        try {
            tooltip = McmcResourceManager.INSTANCE.loadItemTooltip(itemId);
        } catch (RuntimeException ex) {
            McmcMod.LOGGER.warn("Cannot compile MCMC tooltip for {}", itemId, ex);
            return;
        }
        if (tooltip.isEmpty()) {
            return;
        }

        var resolved = tooltip.get();
        var binding = resolved.binding();
        TextRenderBackend backend = VanillaTextRenderBackend.getDefault();
        int availableW = event.getScreenWidth() > 0 ? event.getScreenWidth() - 24 : binding.width();
        int width = Math.min(binding.width(), availableW);
        int hostTextHeight = binding.mode() == ItemTooltipBindings.Mode.APPEND
                ? event.getTooltipElements().size() * 10 : 0;
        int height = Minecraft.getInstance().getWindow().getGuiScaledHeight() - 24 - hostTextHeight;
        var card = prepareCard(resolved, backend, width, height);
        apply(event.getTooltipElements(), binding, Screen.hasShiftDown(), card);
    }

    static Optional<McmcTooltipData> prepareCard(McmcResourceManager.BoundItemTooltip resolved,
                                                 TextRenderBackend backend, int width, int height) {
        DocumentTheme theme = resolved.theme();
        CardKey key = new CardKey(resolved.generation(), resolved.document().sourceHash(),
                theme.id(), backend, width, height);
        Optional<McmcTooltipData> card = CARDS.computeIfAbsent(key, ignored -> {
            try {
                return McmcTooltipData.prepare(resolved.document(), theme, backend, width, height);
            } catch (RuntimeException ex) {
                McmcMod.LOGGER.warn("Cannot prepare MCMC tooltip {}", resolved.binding().resourceId(), ex);
                return Optional.empty();
            }
        });
        if (CARDS.size() > MAX_CACHED_CARDS) {
            CARDS.remove(CARDS.keySet().iterator().next());
        }
        return card;
    }

    static void apply(
            List<Either<FormattedText, TooltipComponent>> entries, ItemTooltipBindings.BindingEntry binding,
            boolean shiftDown, Optional<McmcTooltipData> card
    ) {
        var decision = ItemTooltipTakeoverPlanner.plan(binding, card.map(McmcTooltipData::tree).orElse(null), shiftDown);
        switch (decision) {
            case PASS_THROUGH -> { }
            case APPEND_SHIFT_HINT -> {
                String hint = binding.shiftHint() == null || binding.shiftHint().isBlank()
                        ? DEFAULT_SHIFT_HINT : binding.shiftHint();
                entries.add(Either.left(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
            }
            case APPEND_CARD -> entries.add(Either.right(card.orElseThrow()));
            case REPLACE_WITH_CARD -> {
                entries.clear();
                entries.add(Either.right(card.orElseThrow()));
            }
        }
    }

    private record CardKey(int generation, String sourceHash, String themeId,
                           TextRenderBackend backend, int width, int height) {
    }
}
