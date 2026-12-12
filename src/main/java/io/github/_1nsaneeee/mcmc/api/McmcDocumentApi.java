package io.github._1nsaneeee.mcmc.api;

import com.google.gson.Gson;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.resource.FtbQuestsBindings;
import io.github._1nsaneeee.mcmc.resource.GuideMeBindings;
import io.github._1nsaneeee.mcmc.resource.PatchouliBindings;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Public, script-friendly (KubeJS / Java mod) API for runtime Markdown documents, templates,
 * themes, host bindings, dynamic global variables, custom link actions, and opening document screens.
 *
 * <p>Every registration returns an identity-safe {@link Runnable} undo handle that only removes
 * the exact entry it created (safe against overwrites and idempotent on repeated calls).
 */
public final class McmcDocumentApi {
    private static final Gson GSON = new Gson();
    private static final AtomicLong NEXT_TOKEN = new AtomicLong(1);
    private static final Map<String, Stamped<String>> RUNTIME_DOCUMENTS = new ConcurrentHashMap<>();
    private static final Map<String, Stamped<String>> RUNTIME_TEMPLATES = new ConcurrentHashMap<>();
    private static final Map<String, Stamped<String>> RUNTIME_THEMES = new ConcurrentHashMap<>();
    private static final Map<String, Stamped<FtbQuestsBindings.BindingEntry>> RUNTIME_FTB_QUESTS = new ConcurrentHashMap<>();
    private static final Map<String, Stamped<PatchouliBindings.BindingEntry>> RUNTIME_PATCHOULI = new ConcurrentHashMap<>();
    private static final Map<String, Stamped<GuideMeBindings.BindingEntry>> RUNTIME_GUIDEME = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, Stamped<TypedValue>>> RUNTIME_GLOBALS = new ConcurrentHashMap<>();
    private static final List<LinkRule> LINK_HANDLERS = new CopyOnWriteArrayList<>();
    private static final AtomicInteger REVISION = new AtomicInteger(0);

    private static volatile ClientOpener clientOpener;

    private record Stamped<T>(long token, T value) {
    }

    private record LinkRule(long token, String documentId, String pattern, boolean prefixMatch, Consumer<String> handler) {
    }

    private McmcDocumentApi() {
    }

    public interface ClientOpener {
        void openDocument(String documentId, String themeId, Map<String, TypedValue> variables);

        void openMarkdown(String title, String markdown, String themeId);
    }

    public static void installClientOpener(ClientOpener opener) {
        clientOpener = opener;
    }

    public static int revision() {
        return REVISION.get();
    }

    // ---- Dynamic documents & templates ----

    public static Runnable registerDocument(String documentId, String markdown) {
        String key = normalizeId(documentId);
        if (key == null || markdown == null) {
            return () -> { };
        }
        Stamped<String> entry = stamp(markdown);
        RUNTIME_DOCUMENTS.put(key, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (RUNTIME_DOCUMENTS.remove(key, entry)) {
                REVISION.incrementAndGet();
            }
        };
    }

    public static void unregisterDocument(String documentId) {
        String key = normalizeId(documentId);
        if (key != null && RUNTIME_DOCUMENTS.remove(key) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Runnable registerTemplate(String templateId, String markdown) {
        String key = normalizeId(templateId);
        if (key == null || markdown == null) {
            return () -> { };
        }
        Stamped<String> entry = stamp(markdown);
        RUNTIME_TEMPLATES.put(key, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (RUNTIME_TEMPLATES.remove(key, entry)) {
                REVISION.incrementAndGet();
            }
        };
    }

    public static void unregisterTemplate(String templateId) {
        String key = normalizeId(templateId);
        if (key != null && RUNTIME_TEMPLATES.remove(key) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Optional<String> findRuntimeDocument(String documentId) {
        String key = normalizeId(documentId);
        if (key == null) {
            return Optional.empty();
        }
        Stamped<String> entry = RUNTIME_DOCUMENTS.get(key);
        return entry == null ? Optional.empty() : Optional.of(entry.value());
    }

    public static Set<String> runtimeDocumentIds() {
        return RUNTIME_DOCUMENTS.isEmpty() ? Set.of() : Set.copyOf(RUNTIME_DOCUMENTS.keySet());
    }

    public static Set<String> runtimeTemplateIds() {
        return Set.copyOf(RUNTIME_TEMPLATES.keySet());
    }

    public static Optional<String> findRuntimeTemplate(String templateId) {
        String key = normalizeId(templateId);
        if (key == null) {
            return Optional.empty();
        }
        Stamped<String> entry = RUNTIME_TEMPLATES.get(key);
        return entry == null ? Optional.empty() : Optional.of(entry.value());
    }

    // ---- Dynamic themes (JSON string or script Map matching themes/*.json schema) ----

    public static Runnable registerTheme(String themeId, String themeJson) {
        String key = normalizeId(themeId);
        if (key == null || themeJson == null || themeJson.isBlank()) {
            return () -> { };
        }
        Stamped<String> entry = stamp(themeJson);
        RUNTIME_THEMES.put(key, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (RUNTIME_THEMES.remove(key, entry)) {
                REVISION.incrementAndGet();
            }
        };
    }

    public static Runnable registerTheme(String themeId, Map<String, Object> themeSpec) {
        if (themeSpec == null || themeSpec.isEmpty()) {
            return () -> { };
        }
        return registerTheme(themeId, GSON.toJson(themeSpec));
    }

    public static void unregisterTheme(String themeId) {
        String key = normalizeId(themeId);
        if (key != null && RUNTIME_THEMES.remove(key) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Map<String, String> runtimeThemeJsons() {
        if (RUNTIME_THEMES.isEmpty()) {
            return Map.of();
        }
        Map<String, String> out = new LinkedHashMap<>(RUNTIME_THEMES.size());
        RUNTIME_THEMES.forEach((k, v) -> out.put(k, v.value()));
        return Map.copyOf(out);
    }

    // ---- Dynamic host bindings (FTB Quests / Patchouli / GuideME) ----

    public static Runnable bindFtbQuest(String questId, String docId, String themeId, int preferredWidth) {
        String normDoc = normalizeId(docId);
        if (questId == null || questId.isBlank() || normDoc == null) {
            return () -> { };
        }
        String key = questId.trim().toUpperCase(Locale.ROOT);
        String theme = (themeId == null || themeId.isBlank()) ? "markup:dark_host" : themeId.trim();
        int width = preferredWidth > 0 ? Math.max(120, Math.min(640, preferredWidth)) : 280;
        Stamped<FtbQuestsBindings.BindingEntry> entry = stamp(new FtbQuestsBindings.BindingEntry(normDoc, theme, width, "local"));
        RUNTIME_FTB_QUESTS.put(key, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (RUNTIME_FTB_QUESTS.remove(key, entry)) {
                REVISION.incrementAndGet();
            }
        };
    }

    public static Runnable bindPatchouliPage(String pageKey, String docId, String themeId, boolean spanBoth) {
        String normDoc = normalizeId(docId);
        if (pageKey == null || pageKey.isBlank() || normDoc == null) {
            return () -> { };
        }
        String key = pageKey.trim().toLowerCase(Locale.ROOT);
        String theme = (themeId == null || themeId.isBlank()) ? "markup:vanilla" : themeId.trim();
        Stamped<PatchouliBindings.BindingEntry> entry = stamp(new PatchouliBindings.BindingEntry(normDoc, theme, "local", spanBoth));
        RUNTIME_PATCHOULI.put(key, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (RUNTIME_PATCHOULI.remove(key, entry)) {
                REVISION.incrementAndGet();
            }
        };
    }

    public static Runnable bindGuideMePage(String pageId, String docId, String themeId) {
        String normDoc = normalizeId(docId);
        if (pageId == null || pageId.isBlank() || normDoc == null) {
            return () -> { };
        }
        String key = pageId.trim().toLowerCase(Locale.ROOT);
        String theme = (themeId == null || themeId.isBlank()) ? "markup:dark_host" : themeId.trim();
        Stamped<GuideMeBindings.BindingEntry> entry = stamp(new GuideMeBindings.BindingEntry(normDoc, theme, "local"));
        RUNTIME_GUIDEME.put(key, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (RUNTIME_GUIDEME.remove(key, entry)) {
                REVISION.incrementAndGet();
            }
        };
    }

    public static void unbindFtbQuest(String questId) {
        if (questId != null && !questId.isBlank()
                && RUNTIME_FTB_QUESTS.remove(questId.trim().toUpperCase(Locale.ROOT)) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static void unbindPatchouliPage(String pageKey) {
        if (pageKey != null && !pageKey.isBlank()
                && RUNTIME_PATCHOULI.remove(pageKey.trim().toLowerCase(Locale.ROOT)) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static void unbindGuideMePage(String pageId) {
        if (pageId != null && !pageId.isBlank()
                && RUNTIME_GUIDEME.remove(pageId.trim().toLowerCase(Locale.ROOT)) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static Map<String, FtbQuestsBindings.BindingEntry> runtimeFtbQuestBindings() {
        return unwrap(RUNTIME_FTB_QUESTS);
    }

    public static Map<String, PatchouliBindings.BindingEntry> runtimePatchouliBindings() {
        return unwrap(RUNTIME_PATCHOULI);
    }

    public static Map<String, GuideMeBindings.BindingEntry> runtimeGuideMeBindings() {
        return unwrap(RUNTIME_GUIDEME);
    }

    // ---- Dynamic global variables ----

    public static Runnable setGlobal(String namespace, String key, Object value) {
        if (namespace == null || namespace.isBlank() || key == null || key.isBlank() || value == null) {
            return () -> { };
        }
        String ns = namespace.trim();
        String variableKey = packKey(key);
        Map<String, Stamped<TypedValue>> nsMap = RUNTIME_GLOBALS.computeIfAbsent(ns, ignored -> new ConcurrentHashMap<>());
        Stamped<TypedValue> entry = stamp(McmcTooltipApi.toTypedValue(value));
        nsMap.put(variableKey, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (nsMap.remove(variableKey, entry)) {
                REVISION.incrementAndGet();
            }
        };
    }

    public static void removeGlobal(String namespace, String key) {
        if (namespace == null || namespace.isBlank() || key == null || key.isBlank()) {
            return;
        }
        Map<String, Stamped<TypedValue>> nsMap = RUNTIME_GLOBALS.get(namespace.trim());
        if (nsMap != null) {
            if (nsMap.remove(packKey(key)) != null) {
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
        Map<String, Stamped<TypedValue>> nsMap = RUNTIME_GLOBALS.get(namespace.trim());
        if (nsMap == null || nsMap.isEmpty()) {
            return Map.of();
        }
        Map<String, TypedValue> out = new LinkedHashMap<>(nsMap.size());
        nsMap.forEach((k, v) -> out.put(k, v.value()));
        return out;
    }

    private static String packKey(String key) {
        String trimmed = key.trim();
        return trimmed.startsWith("pack.") ? trimmed : "pack." + trimmed;
    }

    // ---- Custom link handlers (per-document exact/prefix -> global exact -> global prefix) ----

    public static Runnable registerLinkHandler(String targetOrPrefix, Consumer<String> handler) {
        return addLinkRule(null, targetOrPrefix, handler);
    }

    /**
     * Registers a link callback scoped strictly to {@code documentId}.
     * Blank {@code documentId} is rejected (never silently widened to a global rule).
     */
    public static Runnable registerDocumentLinkHandler(String documentId, String targetOrPrefix, Consumer<String> handler) {
        String cleanDoc = normalizeId(documentId);
        if (cleanDoc == null) {
            McmcMod.LOGGER.warn("Ignoring onDocLink registration with blank documentId for target '{}'", targetOrPrefix);
            return () -> { };
        }
        return addLinkRule(cleanDoc, targetOrPrefix, handler);
    }

    private static Runnable addLinkRule(String cleanDoc, String targetOrPrefix, Consumer<String> handler) {
        if (targetOrPrefix == null || targetOrPrefix.isBlank() || handler == null) {
            return () -> { };
        }
        String cleanPattern = targetOrPrefix.trim();
        boolean isPrefix = cleanPattern.endsWith(":");
        LinkRule rule = new LinkRule(NEXT_TOKEN.getAndIncrement(), cleanDoc, cleanPattern, isPrefix, handler);
        LINK_HANDLERS.add(rule);
        return () -> LINK_HANDLERS.remove(rule);
    }

    /** Validation must never invoke a link's script or open another screen. */
    public static boolean hasCustomLink(String documentId, String target) {
        String id = normalizeId(documentId);
        return LINK_HANDLERS.stream().anyMatch(rule -> (rule.documentId() == null || rule.documentId().equals(id))
                && (rule.prefixMatch() ? target.startsWith(rule.pattern()) : target.equals(rule.pattern())));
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
                    return invokeLinkRule(rule, target);
                }
            }
            // Priority 2: Per-document prefix match
            for (LinkRule rule : LINK_HANDLERS) {
                if (cleanDoc.equals(rule.documentId()) && rule.prefixMatch() && target.startsWith(rule.pattern())) {
                    return invokeLinkRule(rule, target.substring(rule.pattern().length()));
                }
            }
        }
        // Priority 3: Global exact match
        for (LinkRule rule : LINK_HANDLERS) {
            if (rule.documentId() == null && !rule.prefixMatch() && target.equals(rule.pattern())) {
                return invokeLinkRule(rule, target);
            }
        }
        // Priority 4: Global prefix match
        for (LinkRule rule : LINK_HANDLERS) {
            if (rule.documentId() == null && rule.prefixMatch() && target.startsWith(rule.pattern())) {
                return invokeLinkRule(rule, target.substring(rule.pattern().length()));
            }
        }
        return false;
    }

    private static boolean invokeLinkRule(LinkRule rule, String arg) {
        try {
            rule.handler().accept(arg);
        } catch (RuntimeException ex) {
            McmcMod.LOGGER.warn("Custom Markup link handler failed (doc={}, pattern={}): {}",
                    rule.documentId(), rule.pattern(), ex.getMessage(), ex);
        }
        return true;
    }

    // ---- Opening documents on the client ----

    public static void openDocument(String documentId) {
        openDocument(documentId, "markup:dark_host", Map.of());
    }

    public static void openDocument(String documentId, String themeId) {
        openDocument(documentId, themeId, Map.of());
    }

    public static void openDocument(String documentId, String themeId, Map<String, Object> rawVariables) {
        ClientOpener opener = clientOpener;
        String normDoc = normalizeId(documentId);
        if (opener != null && normDoc != null) {
            Map<String, TypedValue> typed = new LinkedHashMap<>();
            if (rawVariables != null) {
                rawVariables.forEach((k, v) -> {
                    if (k != null && !k.isBlank() && v != null) {
                        typed.put(k.trim(), McmcTooltipApi.toTypedValue(v));
                    }
                });
            }
            opener.openDocument(normDoc, themeId, typed);
        }
    }

    public static void openMarkdown(String title, String markdown) {
        openMarkdown(title, markdown, "markup:dark_host");
    }

    public static void openMarkdown(String title, String markdown, String themeId) {
        ClientOpener opener = clientOpener;
        if (opener != null && markdown != null) {
            opener.openMarkdown(title == null ? "Markup" : title, markdown, themeId);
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

    /**
     * Unified document/template/theme ID normalization: strips trailing {@code .md} and defaults
     * bare paths to {@code local:<path>}.
     */
    public static String normalizeId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        String trimmed = id.trim();
        if (trimmed.endsWith(".md")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        if (trimmed.isEmpty() || trimmed.startsWith(":") || trimmed.endsWith(":")) {
            return null;
        }
        return trimmed.indexOf(':') >= 0 ? trimmed : "local:" + trimmed;
    }

    private static <T> Stamped<T> stamp(T value) {
        return new Stamped<>(NEXT_TOKEN.getAndIncrement(), value);
    }

    private static <T> Map<String, T> unwrap(Map<String, Stamped<T>> source) {
        if (source.isEmpty()) {
            return Map.of();
        }
        Map<String, T> out = new LinkedHashMap<>(source.size());
        source.forEach((k, v) -> out.put(k, v.value()));
        return Map.copyOf(out);
    }
}
