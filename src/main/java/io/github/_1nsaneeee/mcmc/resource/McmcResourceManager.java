package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.semantic.SemanticToken;
import io.github._1nsaneeee.mcmc.semantic.SemanticTokenRegistry;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import io.github._1nsaneeee.mcmc.theme.ThemeJsonLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client-side resource manager loading external pack documents, globals.json, semantic tokens,
 * and JSON themes from assets/<ns>/mcmc/, with full F3+T reload cache invalidation.
 */
public final class McmcResourceManager implements ResourceManagerReloadListener {
    public static final McmcResourceManager INSTANCE = new McmcResourceManager();

    private final ComponentRegistry componentRegistry = BuiltinComponents.createDefaultRegistry();
    private final AtomicInteger reloadGeneration = new AtomicInteger(0);

    private volatile VariableStore variableStore = VariableStore.EMPTY;
    private volatile SemanticTokenRegistry tokenRegistry = SemanticTokenRegistry.EMPTY;
    private volatile Map<String, DocumentTheme> themes = Map.of(
            DocumentTheme.VANILLA.id(), DocumentTheme.VANILLA,
            DocumentTheme.DARK_HOST.id(), DocumentTheme.DARK_HOST
    );
    // key: "<ns>:<relativePathUnderDocuments>" (e.g. "mcmc:zh_cn/demo" or "mcmc:demo") -> raw markdown
    private volatile Map<String, String> rawDocuments = Map.of();
    private final Map<String, Document> compiledCache = new ConcurrentHashMap<>();

    private McmcResourceManager() {
    }

    public ComponentRegistry componentRegistry() {
        return componentRegistry;
    }

    public int reloadGeneration() {
        return reloadGeneration.get();
    }

    public VariableStore variableStore() {
        return variableStore;
    }

    public SemanticTokenRegistry tokenRegistry() {
        return tokenRegistry;
    }

    public List<DocumentTheme> availableThemes() {
        return new ArrayList<>(themes.values());
    }

    public DocumentTheme getTheme(String themeId) {
        if (themeId == null || themeId.isBlank()) {
            return DocumentTheme.VANILLA;
        }
        return themes.getOrDefault(themeId.trim(), DocumentTheme.VANILLA);
    }

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        Map<String, Map<String, TypedValue>> globalsByNs = new LinkedHashMap<>();
        Map<String, SemanticToken> loadedTokens = new LinkedHashMap<>();
        Map<String, String> rawThemeJsons = new LinkedHashMap<>();
        Map<String, String> loadedDocs = new LinkedHashMap<>();

        // 1. Load assets/<ns>/mcmc/data/globals.json
        Map<ResourceLocation, Resource> dataResources = resourceManager.listResources(
                "mcmc/data",
                rl -> rl.getPath().endsWith("/globals.json")
        );
        for (Map.Entry<ResourceLocation, Resource> entry : dataResources.entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    globalsByNs.put(rl.getNamespace(), VariableStore.parseGlobalsJson(json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse MCMC globals.json at {}: {}", rl, ex.getMessage());
                }
            });
        }

        // 2. Load assets/<ns>/mcmc/tokens/*.json
        Map<ResourceLocation, Resource> tokenResources = resourceManager.listResources(
                "mcmc/tokens",
                rl -> rl.getPath().endsWith(".json")
        );
        for (Map.Entry<ResourceLocation, Resource> entry : tokenResources.entrySet()) {
            ResourceLocation rl = entry.getKey();
            String tokenName = stripPrefixAndSuffix(rl.getPath(), "mcmc/tokens/", ".json");
            String tokenId = rl.getNamespace() + ":" + tokenName;
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedTokens.put(tokenId, SemanticToken.parseJson(tokenId, json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse MCMC semantic token {}: {}", rl, ex.getMessage());
                }
            });
        }

        // 3. Load assets/<ns>/mcmc/themes/*.json
        Map<ResourceLocation, Resource> themeResources = resourceManager.listResources(
                "mcmc/themes",
                rl -> rl.getPath().endsWith(".json")
        );
        for (Map.Entry<ResourceLocation, Resource> entry : themeResources.entrySet()) {
            ResourceLocation rl = entry.getKey();
            String themeName = stripPrefixAndSuffix(rl.getPath(), "mcmc/themes/", ".json");
            String themeId = rl.getNamespace() + ":" + themeName;
            readUtf8(entry.getValue()).ifPresent(json -> rawThemeJsons.put(themeId, json));
        }

        // 4. Load assets/<ns>/mcmc/documents/**/*.md
        Map<ResourceLocation, Resource> docResources = resourceManager.listResources(
                "mcmc/documents",
                rl -> rl.getPath().endsWith(".md")
        );
        for (Map.Entry<ResourceLocation, Resource> entry : docResources.entrySet()) {
            ResourceLocation rl = entry.getKey();
            String relPath = stripPrefixAndSuffix(rl.getPath(), "mcmc/documents/", ".md");
            String docKey = rl.getNamespace() + ":" + relPath;
            readUtf8(entry.getValue()).ifPresent(md -> loadedDocs.put(docKey, md));
        }

        this.variableStore = new VariableStore(globalsByNs);
        this.tokenRegistry = new SemanticTokenRegistry(loadedTokens);
        this.themes = ThemeJsonLoader.loadAll(rawThemeJsons);
        this.rawDocuments = Map.copyOf(loadedDocs);
        this.compiledCache.clear();
        int gen = this.reloadGeneration.incrementAndGet();

        McmcMod.LOGGER.info(
                "MCMC resources reloaded (gen={}): docs={}, globalsNamespaces={}, tokens={}, themes={}",
                gen,
                loadedDocs.size(),
                globalsByNs.size(),
                loadedTokens.size(),
                this.themes.size()
        );
    }

    /**
     * Loads and compiles a resource-pack document by id (e.g. "mcmc:demo"),
     * resolving current language -> en_us -> language-agnostic fallback.
     */
    public Optional<Document> loadDocument(String documentId) {
        if (documentId == null || documentId.isBlank()) {
            return Optional.empty();
        }
        String normalized = documentId.trim();
        String ns = "mcmc";
        String path = normalized;
        int colon = normalized.indexOf(':');
        if (colon > 0) {
            ns = normalized.substring(0, colon);
            path = normalized.substring(colon + 1);
        }
        if (path.endsWith(".md")) {
            path = path.substring(0, path.length() - 3);
        }

        String lang = currentClientLanguage();
        String cacheKey = reloadGeneration.get() + "|" + lang + "|" + ns + ":" + path;
        Document cached = compiledCache.get(cacheKey);
        if (cached != null) {
            return Optional.of(cached);
        }

        String raw = findRawDocument(ns, path, lang);
        if (raw == null) {
            return Optional.empty();
        }

        Document compiled = compileSource(raw, ns);
        compiledCache.put(cacheKey, compiled);
        return Optional.of(compiled);
    }

    public Document compileSource(String markdown, String namespace) {
        DocumentParser parser = new DocumentParser(
                this.componentRegistry,
                RecipeRenderer::isRegisteredItem,
                this.variableStore,
                this.tokenRegistry
        );
        return parser.parse(markdown, namespace);
    }

    private String findRawDocument(String ns, String path, String lang) {
        String byLang = rawDocuments.get(ns + ":" + lang + "/" + path);
        if (byLang != null) {
            return byLang;
        }
        String byEnUs = rawDocuments.get(ns + ":en_us/" + path);
        if (byEnUs != null) {
            return byEnUs;
        }
        return rawDocuments.get(ns + ":" + path);
    }

    private static String currentClientLanguage() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getLanguageManager() != null) {
                return mc.getLanguageManager().getSelected().toLowerCase(Locale.ROOT);
            }
        } catch (Throwable ignored) {
        }
        return "en_us";
    }

    private static Optional<String> readUtf8(Resource resource) {
        try (InputStream in = resource.open()) {
            return Optional.of(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to read MCMC resource: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private static String stripPrefixAndSuffix(String path, String prefix, String suffix) {
        String s = path.startsWith(prefix) ? path.substring(prefix.length()) : path;
        if (s.endsWith(suffix)) {
            s = s.substring(0, s.length() - suffix.length());
        }
        return s;
    }
}
