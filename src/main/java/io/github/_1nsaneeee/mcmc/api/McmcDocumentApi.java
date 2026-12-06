package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.data.TypedValue;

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
    private static final Map<String, String> RUNTIME_DOCUMENTS = new ConcurrentHashMap<>();
    private static final Map<String, String> RUNTIME_TEMPLATES = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, TypedValue>> RUNTIME_GLOBALS = new ConcurrentHashMap<>();
    private static final List<LinkRule> LINK_HANDLERS = new CopyOnWriteArrayList<>();
    private static final AtomicInteger REVISION = new AtomicInteger(0);

    private static volatile ClientOpener clientOpener;

    private McmcDocumentApi() {
    }

    public interface ClientOpener {
        void openDocument(String documentId, String themeId);

        void openMarkdown(String title, String markdown, String themeId);
    }

    private record LinkRule(String prefix, Consumer<String> handler) {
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

    // ---- Custom link prefix handlers (e.g. "kjs:") ----

    public static void registerLinkHandler(String prefix, Consumer<String> handler) {
        if (prefix == null || prefix.isBlank() || handler == null) {
            return;
        }
        LINK_HANDLERS.add(new LinkRule(prefix.trim(), handler));
    }

    public static boolean dispatchCustomLink(String target) {
        if (target == null || target.isBlank()) {
            return false;
        }
        for (LinkRule rule : LINK_HANDLERS) {
            if (target.startsWith(rule.prefix())) {
                rule.handler().accept(target.substring(rule.prefix().length()));
                return true;
            }
        }
        return false;
    }

    // ---- Opening documents on the client ----

    public static void openDocument(String documentId) {
        openDocument(documentId, "mcmc:dark_host");
    }

    public static void openDocument(String documentId, String themeId) {
        ClientOpener opener = clientOpener;
        if (opener != null && documentId != null && !documentId.isBlank()) {
            opener.openDocument(documentId.trim(), themeId);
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
                || !RUNTIME_GLOBALS.isEmpty() || !LINK_HANDLERS.isEmpty();
        RUNTIME_DOCUMENTS.clear();
        RUNTIME_TEMPLATES.clear();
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
