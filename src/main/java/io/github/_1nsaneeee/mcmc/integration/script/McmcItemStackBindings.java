package io.github._1nsaneeee.mcmc.integration.script;

import io.github._1nsaneeee.mcmc.api.McmcTooltipApi;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * Server/startup-safe scripting helpers for mutating {@link ItemStack} {@code custom_data}.
 */
public class McmcItemStackBindings {
    public static final McmcItemStackBindings INSTANCE = new McmcItemStackBindings();

    McmcItemStackBindings() {
    }

    public ItemStack tagInstance(ItemStack stack, String instanceId) {
        return McmcTooltipApi.tagInstance(stack, instanceId);
    }

    public ItemStack untagInstance(ItemStack stack) {
        return McmcTooltipApi.untagInstance(stack);
    }

    public ItemStack attachDocument(ItemStack stack, String docId, String mode, int width) {
        return McmcTooltipApi.attachDocument(stack, docId, mode, width);
    }

    public ItemStack attachDocument(ItemStack stack, Map<String, Object> options) {
        return McmcTooltipApi.attachDocument(stack, options);
    }

    public ItemStack detachDocument(ItemStack stack) {
        return McmcTooltipApi.detachDocument(stack);
    }
}
