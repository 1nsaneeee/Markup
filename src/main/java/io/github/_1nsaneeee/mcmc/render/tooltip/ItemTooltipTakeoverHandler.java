package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

import java.util.Optional;

/**
 * Hooks NeoForge's native RenderTooltipEvent.GatherComponents so any ItemStack bound in
 * assets/<ns>/mcmc/bindings/tooltips.json or config/mcmc/bindings/tooltips.json
 * renders a rich MCMC declarative card (append or replace mode, with optional Shift expand).
 */
public final class ItemTooltipTakeoverHandler {
    private static final String DEFAULT_SHIFT_HINT = "按住 [Shift] 查看完整属性与技能";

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
        Optional<ItemTooltipBindings.BindingEntry> bindingOpt = McmcResourceManager.INSTANCE
                .itemTooltipBindings()
                .resolve(itemKey.toString());
        if (bindingOpt.isEmpty()) {
            return;
        }

        ItemTooltipBindings.BindingEntry binding = bindingOpt.get();
        if (binding.requireShift() && !Screen.hasShiftDown()) {
            String hint = (binding.shiftHint() != null && !binding.shiftHint().isBlank())
                    ? binding.shiftHint()
                    : DEFAULT_SHIFT_HINT;
            event.getTooltipElements().add(Either.left(
                    Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
            ));
            return;
        }

        Optional<Document> docOpt = McmcResourceManager.INSTANCE.loadDocument(binding.resourceId());
        if (docOpt.isEmpty()) {
            return;
        }

        DocumentTheme theme = McmcResourceManager.INSTANCE.getTheme(binding.themeId());
        int availableW = event.getScreenWidth() > 0 ? Math.max(140, event.getScreenWidth() - 32) : binding.width();
        int width = Math.min(binding.width(), availableW);

        if (binding.mode() == ItemTooltipBindings.Mode.REPLACE) {
            event.getTooltipElements().clear();
        }
        event.getTooltipElements().add(Either.right(new McmcTooltipData(
                docOpt.get(),
                theme,
                width,
                McmcResourceManager.INSTANCE.reloadGeneration()
        )));
    }
}
