package io.github._1nsaneeee.mcmc.integration.kubejs;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.api.McmcTooltipApi;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Global {@code Mcmc} binding exposed to KubeJS scripts.
 * Tracks every registration owned by KubeJS so client script reloads only clean up KJS-owned rules
 * without wiping Java mod registrations or other script scopes.
 */
public final class McmcKubeJSBindings {
    public static final McmcKubeJSBindings INSTANCE = new McmcKubeJSBindings();
    public static final CommonBindings COMMON = new CommonBindings();

    private final List<Runnable> ownedCleanups = new CopyOnWriteArrayList<>();

    private McmcKubeJSBindings() {
    }

    /**
     * Server/startup-safe subset: only mutates {@link ItemStack} {@code custom_data} components.
     */
    public static final class CommonBindings {
        private CommonBindings() {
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

    private Runnable track(Runnable undo) {
        ownedCleanups.add(undo);
        return () -> {
            ownedCleanups.remove(undo);
            undo.run();
        };
    }

    // ---- Tooltip bindings ----

    public Runnable bindItem(String itemId, String docId) {
        return bindItem(itemId, docId, "replace", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public Runnable bindItem(String itemId, String docId, String mode, int width) {
        McmcTooltipApi.bindItem(itemId, docId, mode, width);
        return track(() -> McmcTooltipApi.unbindItem(itemId));
    }

    public Runnable bindItem(String itemId, Map<String, Object> options) {
        McmcTooltipApi.bindItem(itemId, McmcTooltipApi.TooltipSpec.fromMap(options));
        return track(() -> McmcTooltipApi.unbindItem(itemId));
    }

    public void unbindItem(String itemId) {
        McmcTooltipApi.unbindItem(itemId);
    }

    public Runnable bindTag(String tagId, String docId) {
        return bindTag(tagId, docId, "replace_attributes", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public Runnable bindTag(String tagId, String docId, String mode, int width) {
        McmcTooltipApi.bindTag(tagId, docId, mode, width);
        return track(() -> McmcTooltipApi.unbindTag(tagId));
    }

    public Runnable bindTag(String tagId, Map<String, Object> options) {
        McmcTooltipApi.bindTag(tagId, McmcTooltipApi.TooltipSpec.fromMap(options));
        return track(() -> McmcTooltipApi.unbindTag(tagId));
    }

    public void unbindTag(String tagId) {
        McmcTooltipApi.unbindTag(tagId);
    }

    public Runnable bindInstance(String instanceId, String docId) {
        return bindInstance(instanceId, docId, "replace", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public Runnable bindInstance(String instanceId, String docId, String mode, int width) {
        McmcTooltipApi.bindInstanceId(instanceId, docId, mode, width);
        return track(() -> McmcTooltipApi.unbindInstanceId(instanceId));
    }

    public Runnable bindInstance(String instanceId, Map<String, Object> options) {
        McmcTooltipApi.bindInstanceId(instanceId, McmcTooltipApi.TooltipSpec.fromMap(options));
        return track(() -> McmcTooltipApi.unbindInstanceId(instanceId));
    }

    public void unbindInstance(String instanceId) {
        McmcTooltipApi.unbindInstanceId(instanceId);
    }

    public Runnable bindWhen(Predicate<ItemStack> matcher, String docId, String mode, int width) {
        return track(McmcTooltipApi.bindPredicate(matcher, docId, mode, width));
    }

    public Runnable bindWhen(Predicate<ItemStack> matcher, Map<String, Object> options) {
        return track(McmcTooltipApi.bindPredicate(matcher, McmcTooltipApi.TooltipSpec.fromMap(options)));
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

    public Runnable addItemVariables(Function<ItemStack, Map<String, Object>> provider) {
        return track(McmcTooltipApi.registerContextProvider(provider));
    }

    // ---- Tag presets ----

    public Runnable registerPreset(String tag, String base, Map<String, Object> defaults) {
        McmcTagPresetApi.register(tag, base, defaults);
        return track(() -> McmcTagPresetApi.unregister(tag));
    }

    public void unregisterPreset(String tag) {
        McmcTagPresetApi.unregister(tag);
    }

    // ---- Themes & host bindings ----

    public Runnable registerTheme(String themeId, Map<String, Object> themeSpec) {
        McmcDocumentApi.registerTheme(themeId, themeSpec);
        return track(() -> McmcDocumentApi.unregisterTheme(themeId));
    }

    public Runnable registerThemeJson(String themeId, String json) {
        McmcDocumentApi.registerTheme(themeId, json);
        return track(() -> McmcDocumentApi.unregisterTheme(themeId));
    }

    public void unregisterTheme(String themeId) {
        McmcDocumentApi.unregisterTheme(themeId);
    }

    public Runnable bindFtbQuest(String questId, String docId) {
        return bindFtbQuest(questId, docId, "mcmc:dark_host", 280);
    }

    public Runnable bindFtbQuest(String questId, String docId, String themeId, int width) {
        McmcDocumentApi.bindFtbQuest(questId, docId, themeId, width);
        return track(() -> McmcDocumentApi.unbindFtbQuest(questId));
    }

    public void unbindFtbQuest(String questId) {
        McmcDocumentApi.unbindFtbQuest(questId);
    }

    public Runnable bindPatchouli(String pageKey, String docId) {
        return bindPatchouli(pageKey, docId, "mcmc:vanilla", false);
    }

    public Runnable bindPatchouli(String pageKey, String docId, String themeId, boolean spanBoth) {
        McmcDocumentApi.bindPatchouliPage(pageKey, docId, themeId, spanBoth);
        return track(() -> McmcDocumentApi.unbindPatchouliPage(pageKey));
    }

    public void unbindPatchouli(String pageKey) {
        McmcDocumentApi.unbindPatchouliPage(pageKey);
    }

    public Runnable bindGuideMe(String pageId, String docId) {
        return bindGuideMe(pageId, docId, "mcmc:dark_host");
    }

    public Runnable bindGuideMe(String pageId, String docId, String themeId) {
        McmcDocumentApi.bindGuideMePage(pageId, docId, themeId);
        return track(() -> McmcDocumentApi.unbindGuideMePage(pageId));
    }

    public void unbindGuideMe(String pageId) {
        McmcDocumentApi.unbindGuideMePage(pageId);
    }

    // ---- Documents, templates, globals, custom links ----

    public Runnable registerDocument(String docId, String markdown) {
        McmcDocumentApi.registerDocument(docId, markdown);
        return track(() -> McmcDocumentApi.unregisterDocument(docId));
    }

    public void unregisterDocument(String docId) {
        McmcDocumentApi.unregisterDocument(docId);
    }

    public Runnable registerTemplate(String templateId, String markdown) {
        McmcDocumentApi.registerTemplate(templateId, markdown);
        return track(() -> McmcDocumentApi.unregisterTemplate(templateId));
    }

    public void unregisterTemplate(String templateId) {
        McmcDocumentApi.unregisterTemplate(templateId);
    }

    public Runnable setGlobal(String namespace, String key, Object value) {
        McmcDocumentApi.setGlobal(namespace, key, value);
        return track(() -> McmcDocumentApi.removeGlobal(namespace, key));
    }

    public void removeGlobal(String namespace, String key) {
        McmcDocumentApi.removeGlobal(namespace, key);
    }

    public Runnable onLink(String targetOrPrefix, Consumer<String> handler) {
        return track(McmcDocumentApi.registerLinkHandler(targetOrPrefix, handler));
    }

    public Runnable onDocLink(String docId, String targetOrPrefix, Consumer<String> handler) {
        return track(McmcDocumentApi.registerDocumentLinkHandler(docId, targetOrPrefix, handler));
    }

    public void open(String docId) {
        McmcDocumentApi.openDocument(docId);
    }

    public void open(String docId, Map<String, Object> options) {
        String theme = options != null && options.get("theme") != null
                ? String.valueOf(options.get("theme")) : "mcmc:dark_host";
        @SuppressWarnings("unchecked")
        Map<String, Object> vars = options != null && options.get("variables") instanceof Map<?, ?> m
                ? (Map<String, Object>) m : Map.of();
        McmcDocumentApi.openDocument(docId, theme, vars);
    }

    public void openMarkdown(String title, String markdown) {
        McmcDocumentApi.openMarkdown(title, markdown);
    }

    public void openMarkdown(String title, String markdown, String themeId) {
        McmcDocumentApi.openMarkdown(title, markdown, themeId);
    }

    // ---- Diagnostics & inspection ----

    public Map<String, Object> inspectTooltip(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Map.of("bound", false);
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String itemId = key == null ? "" : key.toString();
        var bindingOpt = McmcTooltipApi.resolveBinding(
                stack,
                itemId,
                tag -> {
                    ResourceLocation id = ResourceLocation.tryParse(tag);
                    return id != null && stack.is(TagKey.create(Registries.ITEM, id));
                },
                McmcResourceManager.INSTANCE.itemTooltipBindings()
        );
        if (bindingOpt.isEmpty()) {
            return Map.of("bound", false, "item", itemId);
        }
        var b = bindingOpt.get();
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("bound", true);
        info.put("item", itemId);
        info.put("document", b.documentId());
        info.put("theme", b.themeId());
        info.put("mode", b.mode().name().toLowerCase(java.util.Locale.ROOT));
        info.put("width", b.width());
        info.put("requireShift", b.requireShift());
        info.put("source", b.source());
        return info;
    }

    public void clearOwnedRegistrations() {
        List<Runnable> snapshot = List.copyOf(ownedCleanups);
        ownedCleanups.clear();
        for (Runnable undo : snapshot) {
            undo.run();
        }
    }

    public void clearAll() {
        clearOwnedRegistrations();
        McmcTooltipApi.clearRuntimeRegistrations();
        McmcTagPresetApi.clearRuntimeRegistrations();
        McmcDocumentApi.clearRuntimeRegistrations();
    }
}
