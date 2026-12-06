package io.github._1nsaneeee.mcmc.api;

import com.google.gson.Gson;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.resource.FtbQuestsBindings;
import io.github._1nsaneeee.mcmc.resource.GuideMeBindings;
import io.github._1nsaneeee.mcmc.resource.PatchouliBindings;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Public, script-friendly (KubeJS / Java mod) API for runtime Markdown documents, templates,
 * dynamic global variables, custom link actions, and opening document screens.
 */
public final class McmcDocumentApi {
    private static final Gson GSON = new Gson();
    private static final Map<String, String> RUNTIME_DOCUMENTS = new ConcurrentHashMap<>();
    private static final Map<String, String> RUNTIME_TEMPLATES = new ConcurrentHashMap<>();
    private static final Map<String, String> RUNTIME_THEMES = new ConcurrentHashMap<>();
    private static final Map<String, FtbQuestsBindings.BindingEntry> RUNTIME_FTB_QUESTS = new ConcurrentHashMap<>();
    private static final Map<String, PatchouliBindings.BindingEntry> RUNTIME_PATCHOULI = new ConcurrentHashMap<>();
    private static final Map<String, GuideMeBindings.BindingEntry> RUNTIME_GUIDEME = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, TypedValue>> RUNTIME_GLOBALS = new ConcurrentHashMap<>();
    private static final List<LinkRule> LINK_HANDLERS = new CopyOnWriteArrayList<>();
    private static final AtomicInteger REVISION = new AtomicInteger(0);

    private static volatile ClientOpener clientOpener;

    private McmcDocumentApi() {
    }

    public interface ClientOpener {
        void openDocument(String documentId, String themeId, Map<String, TypedValue> variables);

        void openMarkdown(String title, String markdown, String themeId);
    }

    private record LinkRule(String documentId, String pattern, boolean prefixMatch, Consumer<String> handler) {
    }

    public static void installClientOpener(ClientOpener opener) {
        clientOpener = opener;
    }

    public static int revision() {
        return REVISION.get();
    }

    // ---- Dynamic documents & templates ----

    public static void registerDocument(String documentId, String markdown) {
        String key = normalizeId(documentId);
        if (key != null && markdown != null) {
            RUNTIME_DOCUMENTS.put(key, markdown);
            REVISION.incrementAndGet();
        }
    }

    public static void unregisterDocument(String documentId) {
        String key = normalizeId(documentId);
        if (key != null && RUNTIME_DOCUMENTS.remove(key) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static void registerTemplate(String templateId, String markdown) {
        String key = normalizeId(templateId);
        if (key != null && markdown != null) {
            RUNTIME_TEMPLATES.put(key, markdown);
            REVISION.incrementAndGet();
        }
    }

    public static void unregisterTemplate(String templateId) {
        String key = normalizeId(templateId);
        if (key != null && RUNTIME_TEMPLATES.remove(key) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Optional<String> findRuntimeDocument(String documentId) {
        String key = normalizeId(documentId);
        return key == null ? Optional.empty() : Optional.ofNullable(RUNTIME_DOCUMENTS.get(key));
    }

    public static Optional<String> findRuntimeTemplate(String templateId) {
        String key = normalizeId(templateId);
        return key == null ? Optional.empty() : Optional.ofNullable(RUNTIME_TEMPLATES.get(key));
    }

    // ---- Dynamic themes (JSON string or script Map matching themes/*.json schema) ----

    public static void registerTheme(String themeId, String themeJson) {
        String key = normalizeId(themeId);
        if (key != null && themeJson != null && !themeJson.isBlank()) {
            RUNTIME_THEMES.put(key, themeJson);
            REVISION.incrementAndGet();
        }
    }

    public static void registerTheme(String themeId, Map<String, Object> themeSpec) {
        if (themeSpec != null && !themeSpec.isEmpty()) {
            registerTheme(themeId, GSON.toJson(themeSpec));
        }
    }

    public static void unregisterTheme(String themeId) {
        String key = normalizeId(themeId);
        if (key != null && RUNTIME_THEMES.remove(key) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Map<String, String> runtimeThemeJsons() {
        return RUNTIME_THEMES.isEmpty() ? Map.of() : Map.copyOf(RUNTIME_THEMES);
    }

    // ---- Dynamic host bindings (FTB Quests / Patchouli / GuideME) ----

    public static void bindFtbQuest(String questId, String docId, String themeId, int preferredWidth) {
        if (questId == null || questId.isBlank() || docId == null || docId.isBlank()) {
            return;
        }
        String theme = (themeId == null || themeId.isBlank()) ? "mcmc:dark_host" : themeId.trim();
        int width = preferredWidth > 0 ? Math.max(120, Math.min(640, preferredWidth)) : 280;
        RUNTIME_FTB_QUESTS.put(questId.trim().toUpperCase(java.util.Locale.ROOT),
                new FtbQuestsBindings.BindingEntry(docId.trim(), theme, width, "local"));
        REVISION.incrementAndGet();
    }

    public static void bindPatchouliPage(String pageKey, String docId, String themeId, boolean spanBoth) {
        if (pageKey == null || pageKey.isBlank() || docId == null || docId.isBlank()) {
            return;
        }
        String theme = (themeId == null || themeId.isBlank()) ? "mcmc:vanilla" : themeId.trim();
        RUNTIME_PATCHOULI.put(pageKey.trim().toLowerCase(java.util.Locale.ROOT),
                new PatchouliBindings.BindingEntry(docId.trim(), theme, "local", spanBoth));
        REVISION.incrementAndGet();
    }

    public static void bindGuideMePage(String pageId, String docId, String themeId) {
        if (pageId == null || pageId.isBlank() || docId == null || docId.isBlank()) {
            return;
        }
        String theme = (themeId == null || themeId.isBlank()) ? "mcmc:dark_host" : themeId.trim();
        RUNTIME_GUIDEME.put(pageId.trim().toLowerCase(java.util.Locale.ROOT),
                new GuideMeBindings.BindingEntry(docId.trim(), theme, "local"));
        REVISION.incrementAndGet();
    }

    public static void unbindFtbQuest(String questId) {
        if (questId != null && !questId.isBlank()
                && RUNTIME_FTB_QUESTS.remove(questId.trim().toUpperCase(java.util.Locale.ROOT)) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static void unbindPatchouliPage(String pageKey) {
        if (pageKey != null && !pageKey.isBlank()
                && RUNTIME_PATCHOULI.remove(pageKey.trim().toLowerCase(java.util.Locale.ROOT)) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static void unbindGuideMePage(String pageId) {
        if (pageId != null && !pageId.isBlank()
                && RUNTIME_GUIDEME.remove(pageId.trim().toLowerCase(java.util.Locale.ROOT)) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Map<String, FtbQuestsBindings.BindingEntry> runtimeFtbQuestBindings() {
        return RUNTIME_FTB_QUESTS.isEmpty() ? Map.of() : Map.copyOf(RUNTIME_FTB_QUESTS);
    }

    public static Map<String, PatchouliBindings.BindingEntry> runtimePatchouliBindings() {
        return RUNTIME_PATCHOULI.isEmpty() ? Map.of() : Map.copyOf(RUNTIME_PATCHOULI);
    }

    public static Map<String, GuideMeBindings.BindingEntry> runtimeGuideMeBindings() {
        return RUNTIME_GUIDEME.isEmpty() ? Map.of() : Map.copyOf(RUNTIME_GUIDEME);
    }

    // ---- Dynamic global variables ----

    public static void setGlobal(String namespace, String key, Object value) {
        if (namespace == null || namespace.isBlank() || key == null || key.isBlank() || value == null) {
            return;
        }
        String ns = namespace.trim();
        String fullKey = key.startsWith("pack.") ? key.trim() : "pack." + key.trim();
        RUNTIME_GLOBALS.computeIfAbsent(ns, ignored -> new ConcurrentHashMap<>())
                .put(fullKey, McmcTooltipApi.toTypedValue(value));
        REVISION.incrementAndGet();
    }

    public static void removeGlobal(String namespace, String key) {
        if (namespace == null || namespace.isBlank() || key == null || key.isBlank()) {
            return;
        }
        Map<String, TypedValue> nsMap = RUNTIME_GLOBALS.get(namespace.trim());
        if (nsMap != null) {
            String fullKey = key.startsWith("pack.") ? key.trim() : "pack." + key.trim();
            if (nsMap.remove(fullKey) != null) {
                REVISION.incrementAndGet();
            }
        }
    }

    public static void clearGlobals(String namespace) {
        if (namespace != null && RUNTIME_GLOBALS.remove(namespace.trim()) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Map<String, TypedValue> runtimeGlobalsFor(String namespace) {
        if (namespace == null || namespace.isBlank()) {
            return Map.of();
        }
        Map<String, TypedValue> nsMap = RUNTIME_GLOBALS.get(namespace.trim());
        if (nsMap == null || nsMap.isEmpty()) {
            return Map.of();
        }
        return new LinkedHashMap<>(nsMap);
    }

    // ---- Custom link handlers (per-document exact/prefix -> global exact -> global prefix) ----

    public static Runnable registerLinkHandler(String targetOrPrefix, Consumer<String> handler) {
        return registerDocumentLinkHandler(null, targetOrPrefix, handler);
    }

    public static Runnable registerDocumentLinkHandler(String documentId, String targetOrPrefix, Consumer<String> handler) {
        if (targetOrPrefix == null || targetOrPrefix.isBlank() || handler == null) {
            return () -> { };
        }
        String cleanDoc = normalizeId(documentId);
        String cleanPattern = targetOrPrefix.trim();
        boolean isPrefix = cleanPattern.endsWith(":");
        LinkRule rule = new LinkRule(cleanDoc, cleanPattern, isPrefix, handler);
        LINK_HANDLERS.add(rule);
        return () -> LINK_HANDLERS.remove(rule);
    }

    public static boolean dispatchCustomLink(String target) {
        return dispatchCustomLink(null, target);
    }

    public static boolean dispatchCustomLink(String documentId, String target) {
        if (target == null || target.isBlank()) {
            return false;
        }
        String cleanDoc = normalizeId(documentId);
        // Priority 1: Per-document exact match
        if (cleanDoc != null) {
            for (LinkRule rule : LINK_HANDLERS) {
                if (cleanDoc.equals(rule.documentId()) && !rule.prefixMatch() && target.equals(rule.pattern())) {
                    rule.handler().accept(target);
                    return true;
                }
            }
            // Priority 2: Per-document prefix match
            for (LinkRule rule : LINK_HANDLERS) {
                if (cleanDoc.equals(rule.documentId()) && rule.prefixMatch() && target.startsWith(rule.pattern())) {
                    rule.handler().accept(target.substring(rule.pattern().length()));
                    return true;
                }
            }
        }
        // Priority 3: Global exact match
        for (LinkRule rule : LINK_HANDLERS) {
            if (rule.documentId() == null && !rule.prefixMatch() && target.equals(rule.pattern())) {
                rule.handler().accept(target);
                return true;
            }
        }
        // Priority 4: Global prefix match
        for (LinkRule rule : LINK_HANDLERS) {
            if (rule.documentId() == null && rule.prefixMatch() && target.startsWith(rule.pattern())) {
                rule.handler().accept(target.substring(rule.pattern().length()));
                return true;
            }
        }
        return false;
    }

    // ---- Opening documents on the client ----

    public static void openDocument(String documentId) {
        openDocument(documentId, "mcmc:dark_host", Map.of());
    }

    public static void openDocument(String documentId, String themeId) {
        openDocument(documentId, themeId, Map.of());
    }

    public static void openDocument(String documentId, String themeId, Map<String, Object> rawVariables) {
        ClientOpener opener = clientOpener;
        if (opener != null && documentId != null && !documentId.isBlank()) {
            Map<String, TypedValue> typed = new LinkedHashMap<>();
            if (rawVariables != null) {
                rawVariables.forEach((k, v) -> {
                    if (k != null && !k.isBlank() && v != null) {
                        typed.put(k.trim(), McmcTooltipApi.toTypedValue(v));
                    }
                });
            }
            opener.openDocument(documentId.trim(), themeId, typed);
        }
    }

    public static void openMarkdown(String title, String markdown) {
        openMarkdown(title, markdown, "mcmc:dark_host");
    }

    public static void openMarkdown(String title, String markdown, String themeId) {
        ClientOpener opener = clientOpener;
        if (opener != null && markdown != null) {
            opener.openMarkdown(title == null ? "MCMC" : title, markdown, themeId);
        }
    }

    public static void clearRuntimeRegistrations() {
        boolean changed = !RUNTIME_DOCUMENTS.isEmpty() || !RUNTIME_TEMPLATES.isEmpty()
                || !RUNTIME_THEMES.isEmpty() || !RUNTIME_FTB_QUESTS.isEmpty()
                || !RUNTIME_PATCHOULI.isEmpty() || !RUNTIME_GUIDEME.isEmpty()
                || !RUNTIME_GLOBALS.isEmpty() || !LINK_HANDLERS.isEmpty();
        RUNTIME_DOCUMENTS.clear();
        RUNTIME_TEMPLATES.clear();
        RUNTIME_THEMES.clear();
        RUNTIME_FTB_QUESTS.clear();
        RUNTIME_PATCHOULI.clear();
        RUNTIME_GUIDEME.clear();
        RUNTIME_GLOBALS.clear();
        LINK_HANDLERS.clear();
        if (changed) {
            REVISION.incrementAndGet();
        }
    }

    private static String normalizeId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        String trimmed = id.trim();
        return trimmed.indexOf(':') >= 0 ? trimmed : "local:" + trimmed;
    }
}
