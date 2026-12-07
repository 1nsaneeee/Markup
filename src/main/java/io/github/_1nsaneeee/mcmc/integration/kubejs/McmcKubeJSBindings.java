package io.github._1nsaneeee.mcmc.integration.kubejs;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.api.McmcTooltipApi;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.render.BuiltinPixelIcons;
import io.github._1nsaneeee.mcmc.render.tooltip.ItemTooltipTakeoverHandler;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Global {@code Mcmc} binding exposed to KubeJS scripts.
 * Every registration returns an identity-safe {@link Runnable} undo handle and is tracked so
 * client script reloads only remove entries created by KubeJS (never Java mod overrides).
 */
public final class McmcKubeJSBindings {
    public static final McmcKubeJSBindings INSTANCE = new McmcKubeJSBindings();
    public static final CommonBindings COMMON = new CommonBindings();

    private final List<OwnedRegistration> ownedRegistrations = new CopyOnWriteArrayList<>();

    private record OwnedRegistration(String kind, String id, Runnable undo) {
    }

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
        return track(null, null, undo);
    }

    private Runnable track(String kind, String id, Runnable undo) {
        var registration = new OwnedRegistration(kind, id, undo);
        ownedRegistrations.add(registration);
        return () -> dispose(registration);
    }

    private void dispose(OwnedRegistration registration) {
        if (ownedRegistrations.remove(registration)) {
            registration.undo().run();
        }
    }

    private void removeOwned(String kind, String id) {
        for (var registration : ownedRegistrations) {
            if (kind.equals(registration.kind()) && Objects.equals(id, registration.id())) {
                dispose(registration);
            }
        }
    }

    private static String matchKey(String id, String prefix) {
        String normalized = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        return normalized.startsWith(prefix) ? normalized.substring(prefix.length()) : normalized;
    }

    private static String globalKey(String namespace, String key) {
        String ns = namespace == null ? "" : namespace.trim();
        String name = key == null ? "" : key.trim();
        return ns + '\0' + (name.startsWith("pack.") ? name : "pack." + name);
    }

    // ---- Tooltip bindings ----

    public Runnable bindItem(String itemId, String docId) {
        return bindItem(itemId, docId, "replace", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public Runnable bindItem(String itemId, String docId, String mode, int width) {
        return track("item", matchKey(itemId, ""), McmcTooltipApi.bindItem(itemId, docId, mode, width));
    }

    public Runnable bindItem(String itemId, Map<String, Object> options) {
        return track("item", matchKey(itemId, ""),
                McmcTooltipApi.bindItem(itemId, McmcTooltipApi.TooltipSpec.fromMap(options, "replace")));
    }

    public void unbindItem(String itemId) {
        removeOwned("item", matchKey(itemId, ""));
    }

    public Runnable bindTag(String tagId, String docId) {
        return bindTag(tagId, docId, "replace_attributes", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public Runnable bindTag(String tagId, String docId, String mode, int width) {
        return track("tag", matchKey(tagId, "#"), McmcTooltipApi.bindTag(tagId, docId, mode, width));
    }

    public Runnable bindTag(String tagId, Map<String, Object> options) {
        return track("tag", matchKey(tagId, "#"),
                McmcTooltipApi.bindTag(tagId, McmcTooltipApi.TooltipSpec.fromMap(options, "replace_attributes")));
    }

    public void unbindTag(String tagId) {
        removeOwned("tag", matchKey(tagId, "#"));
    }

    public Runnable bindInstance(String instanceId, String docId) {
        return bindInstance(instanceId, docId, "replace", ItemTooltipBindings.DEFAULT_WIDTH);
    }

    public Runnable bindInstance(String instanceId, String docId, String mode, int width) {
        return track("instance", matchKey(instanceId, ItemTooltipBindings.INSTANCE_PREFIX),
                McmcTooltipApi.bindInstanceId(instanceId, docId, mode, width));
    }

    public Runnable bindInstance(String instanceId, Map<String, Object> options) {
        return track("instance", matchKey(instanceId, ItemTooltipBindings.INSTANCE_PREFIX),
                McmcTooltipApi.bindInstanceId(instanceId, McmcTooltipApi.TooltipSpec.fromMap(options, "replace")));
    }

    public void unbindInstance(String instanceId) {
        removeOwned("instance", matchKey(instanceId, ItemTooltipBindings.INSTANCE_PREFIX));
    }

    public Runnable bindWhen(Predicate<ItemStack> matcher, String docId, String mode, int width) {
        return track(McmcTooltipApi.bindPredicate(matcher, docId, mode, width));
    }

    public Runnable bindWhen(Predicate<ItemStack> matcher, Map<String, Object> options) {
        return track(McmcTooltipApi.bindPredicate(matcher, McmcTooltipApi.TooltipSpec.fromMap(options, "replace")));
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
        return track("preset", tag == null ? null : tag.trim(), McmcTagPresetApi.register(tag, base, defaults));
    }

    public void unregisterPreset(String tag) {
        removeOwned("preset", tag == null ? null : tag.trim());
    }

    // ---- Themes & host bindings ----

    public Runnable registerTheme(String themeId, Map<String, Object> themeSpec) {
        return track("theme", McmcDocumentApi.normalizeId(themeId), McmcDocumentApi.registerTheme(themeId, themeSpec));
    }

    public Runnable registerThemeJson(String themeId, String json) {
        return track("theme", McmcDocumentApi.normalizeId(themeId), McmcDocumentApi.registerTheme(themeId, json));
    }

    public void unregisterTheme(String themeId) {
        removeOwned("theme", McmcDocumentApi.normalizeId(themeId));
    }

    public Runnable bindFtbQuest(String questId, String docId) {
        return bindFtbQuest(questId, docId, "markup:dark_host", 280);
    }

    public Runnable bindFtbQuest(String questId, String docId, String themeId, int width) {
        return track("ftbQuest", matchKey(questId, ""), McmcDocumentApi.bindFtbQuest(questId, docId, themeId, width));
    }

    public void unbindFtbQuest(String questId) {
        removeOwned("ftbQuest", matchKey(questId, ""));
    }

    public Runnable bindPatchouli(String pageKey, String docId) {
        return bindPatchouli(pageKey, docId, "markup:vanilla", false);
    }

    public Runnable bindPatchouli(String pageKey, String docId, String themeId, boolean spanBoth) {
        return track("patchouli", matchKey(pageKey, ""),
                McmcDocumentApi.bindPatchouliPage(pageKey, docId, themeId, spanBoth));
    }

    public void unbindPatchouli(String pageKey) {
        removeOwned("patchouli", matchKey(pageKey, ""));
    }

    public Runnable bindGuideMe(String pageId, String docId) {
        return bindGuideMe(pageId, docId, "markup:dark_host");
    }

    public Runnable bindGuideMe(String pageId, String docId, String themeId) {
        return track("guideMe", matchKey(pageId, ""), McmcDocumentApi.bindGuideMePage(pageId, docId, themeId));
    }

    public void unbindGuideMe(String pageId) {
        removeOwned("guideMe", matchKey(pageId, ""));
    }

    // ---- Documents, templates, globals, custom links ----

    public Runnable registerDocument(String docId, String markdown) {
        return track("document", McmcDocumentApi.normalizeId(docId), McmcDocumentApi.registerDocument(docId, markdown));
    }

    public void unregisterDocument(String docId) {
        removeOwned("document", McmcDocumentApi.normalizeId(docId));
    }

    public Runnable registerTemplate(String templateId, String markdown) {
        return track("template", McmcDocumentApi.normalizeId(templateId),
                McmcDocumentApi.registerTemplate(templateId, markdown));
    }

    public void unregisterTemplate(String templateId) {
        removeOwned("template", McmcDocumentApi.normalizeId(templateId));
    }

    public Runnable registerIcon(String name, List<String> rows) {
        String key = BuiltinPixelIcons.normalizeName(name);
        if (key == null) {
            return () -> {};
        }
        return track("icon", key, BuiltinPixelIcons.registerRuntimeIcon(key, rows));
    }

    public void unregisterIcon(String name) {
        String key = BuiltinPixelIcons.normalizeName(name);
        if (key != null) {
            removeOwned("icon", key);
        }
    }

    public List<String> listIcons() {
        return BuiltinPixelIcons.listIconNames();
    }

    public Runnable setGlobal(String namespace, String key, Object value) {
        return track("global", globalKey(namespace, key), McmcDocumentApi.setGlobal(namespace, key, value));
    }

    public void removeGlobal(String namespace, String key) {
        removeOwned("global", globalKey(namespace, key));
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
                ? String.valueOf(options.get("theme")) : "markup:dark_host";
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

    // ---- Diagnostics & resource queries ----

    public List<String> listDocuments() {
        return McmcResourceManager.INSTANCE.listAvailableDocumentIds();
    }

    public List<String> listThemes() {
        return McmcResourceManager.INSTANCE.availableThemes().stream().map(DocumentTheme::id).toList();
    }

    public Map<String, Object> check(String docId) {
        String norm = McmcDocumentApi.normalizeId(docId);
        if (norm == null) {
            return Map.of("found", false, "document", String.valueOf(docId), "diagnostics", List.of());
        }
        var docOpt = McmcResourceManager.INSTANCE.loadDocument(norm);
        if (docOpt.isEmpty()) {
            return Map.of("found", false, "document", norm, "diagnostics", List.of());
        }
        var doc = docOpt.get();
        List<Map<String, Object>> diags = new ArrayList<>(doc.diagnostics().size());
        for (Diagnostic d : doc.diagnostics()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("severity", d.severity().name());
            row.put("code", d.code());
            row.put("message", d.message());
            row.put("line", d.span().startLine());
            row.put("column", d.span().startColumn());
            diags.add(row);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("found", true);
        out.put("document", norm);
        out.put("ok", diags.isEmpty());
        out.put("diagnostics", diags);
        return out;
    }

    public Map<String, Object> inspectTooltip(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Map.of("bound", false, "documentFound", false);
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
            return Map.of("bound", false, "documentFound", false, "item", itemId);
        }
        var b = bindingOpt.get();
        var docOpt = McmcResourceManager.INSTANCE.loadDocument(
                b.resourceId(), b.namespace(), ItemTooltipTakeoverHandler.itemVariables(itemId, stack));
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("bound", true);
        info.put("documentFound", docOpt.isPresent());
        info.put("diagnosticsCount", docOpt.map(d -> d.diagnostics().size()).orElse(-1));
        info.put("item", itemId);
        info.put("document", b.documentId());
        info.put("theme", b.themeId());
        info.put("mode", b.mode().name().toLowerCase(Locale.ROOT));
        info.put("width", b.width());
        info.put("requireShift", b.requireShift());
        info.put("shiftHint", b.shiftHint() == null ? "" : b.shiftHint());
        info.put("source", b.source());
        return info;
    }

    public void clearOwnedRegistrations() {
        for (var registration : ownedRegistrations) {
            dispose(registration);
        }
    }

    /**
     * Clears only registrations owned by KubeJS scripts (never wipes Java mod registrations).
     */
    public void clearAll() {
        clearOwnedRegistrations();
    }
}
