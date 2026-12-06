package io.github._1nsaneeee.mcmc.integration.kubejs;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.api.McmcTooltipApi;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Global {@code Mcmc} binding exposed to KubeJS scripts.
 * Thin, zero-logic facade delegating directly to MCMC's public Java APIs.
 */
public final class McmcKubeJSBindings {
    public static final McmcKubeJSBindings INSTANCE = new McmcKubeJSBindings();

    private McmcKubeJSBindings() {
    }

    // ---- Tooltip bindings ----

    public void bindItem(String itemId, String docId) {
        McmcTooltipApi.bindItem(itemId, docId, "replace", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public void bindItem(String itemId, String docId, String mode, int width) {
        McmcTooltipApi.bindItem(itemId, docId, mode, width);
    }

    public void bindItem(String itemId, Map<String, Object> options) {
        McmcTooltipApi.bindItem(itemId, McmcTooltipApi.TooltipSpec.fromMap(options));
    }

    public void unbindItem(String itemId) {
        McmcTooltipApi.unbindItem(itemId);
    }

    public void bindTag(String tagId, String docId) {
        McmcTooltipApi.bindTag(tagId, docId, "replace_attributes", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public void bindTag(String tagId, String docId, String mode, int width) {
        McmcTooltipApi.bindTag(tagId, docId, mode, width);
    }

    public void bindTag(String tagId, Map<String, Object> options) {
        McmcTooltipApi.bindTag(tagId, McmcTooltipApi.TooltipSpec.fromMap(options));
    }

    public void unbindTag(String tagId) {
        McmcTooltipApi.unbindTag(tagId);
    }

    public void bindInstance(String instanceId, String docId) {
        McmcTooltipApi.bindInstanceId(instanceId, docId, "replace", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public void bindInstance(String instanceId, String docId, String mode, int width) {
        McmcTooltipApi.bindInstanceId(instanceId, docId, mode, width);
    }

    public void bindInstance(String instanceId, Map<String, Object> options) {
        McmcTooltipApi.bindInstanceId(instanceId, McmcTooltipApi.TooltipSpec.fromMap(options));
    }

    public void unbindInstance(String instanceId) {
        McmcTooltipApi.unbindInstanceId(instanceId);
    }

    public void bindWhen(Predicate<ItemStack> matcher, String docId, String mode, int width) {
        McmcTooltipApi.bindPredicate(matcher, docId, mode, width);
    }

    public void bindWhen(Predicate<ItemStack> matcher, Map<String, Object> options) {
        McmcTooltipApi.bindPredicate(matcher, McmcTooltipApi.TooltipSpec.fromMap(options));
    }

    public ItemStack tagInstance(ItemStack stack, String instanceId) {
        return McmcTooltipApi.tagInstance(stack, instanceId);
    }

    public ItemStack attachDocument(ItemStack stack, String docId, String mode, int width) {
        return McmcTooltipApi.attachDocument(stack, docId, mode, width);
    }

    public void addItemVariables(Function<ItemStack, Map<String, Object>> provider) {
        McmcTooltipApi.registerContextProvider(provider);
    }

    // ---- Tag presets ----

    public void registerPreset(String tag, String base, Map<String, Object> defaults) {
        McmcTagPresetApi.register(tag, base, defaults);
    }

    public void unregisterPreset(String tag) {
        McmcTagPresetApi.unregister(tag);
    }

    // ---- Themes & host bindings ----

    public void registerTheme(String themeId, Map<String, Object> themeSpec) {
        McmcDocumentApi.registerTheme(themeId, themeSpec);
    }

    public void registerThemeJson(String themeId, String json) {
        McmcDocumentApi.registerTheme(themeId, json);
    }

    public void unregisterTheme(String themeId) {
        McmcDocumentApi.unregisterTheme(themeId);
    }

    public void bindFtbQuest(String questId, String docId) {
        McmcDocumentApi.bindFtbQuest(questId, docId, "mcmc:dark_host", 280);
    }

    public void bindFtbQuest(String questId, String docId, String themeId, int width) {
        McmcDocumentApi.bindFtbQuest(questId, docId, themeId, width);
    }

    public void bindPatchouli(String pageKey, String docId) {
        McmcDocumentApi.bindPatchouliPage(pageKey, docId, "mcmc:vanilla", false);
    }

    public void bindPatchouli(String pageKey, String docId, String themeId, boolean spanBoth) {
        McmcDocumentApi.bindPatchouliPage(pageKey, docId, themeId, spanBoth);
    }

    public void bindGuideMe(String pageId, String docId) {
        McmcDocumentApi.bindGuideMePage(pageId, docId, "mcmc:dark_host");
    }

    public void bindGuideMe(String pageId, String docId, String themeId) {
        McmcDocumentApi.bindGuideMePage(pageId, docId, themeId);
    }

    // ---- Documents, templates, globals, custom links ----

    public void registerDocument(String docId, String markdown) {
        McmcDocumentApi.registerDocument(docId, markdown);
    }

    public void unregisterDocument(String docId) {
        McmcDocumentApi.unregisterDocument(docId);
    }

    public void registerTemplate(String templateId, String markdown) {
        McmcDocumentApi.registerTemplate(templateId, markdown);
    }

    public void setGlobal(String namespace, String key, Object value) {
        McmcDocumentApi.setGlobal(namespace, key, value);
    }

    public void onLink(String targetOrPrefix, Consumer<String> handler) {
        McmcDocumentApi.registerLinkHandler(targetOrPrefix, handler);
    }

    public void onDocLink(String docId, String targetOrPrefix, Consumer<String> handler) {
        McmcDocumentApi.registerDocumentLinkHandler(docId, targetOrPrefix, handler);
    }

    public void open(String docId) {
        McmcDocumentApi.openDocument(docId);
    }

    public void openMarkdown(String title, String markdown) {
        McmcDocumentApi.openMarkdown(title, markdown);
    }

    public void clearAll() {
        McmcTooltipApi.clearRuntimeRegistrations();
        McmcTagPresetApi.clearRuntimeRegistrations();
        McmcDocumentApi.clearRuntimeRegistrations();
    }
}
