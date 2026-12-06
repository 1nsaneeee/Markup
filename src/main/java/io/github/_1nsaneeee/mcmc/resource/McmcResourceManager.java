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
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Client-side resource manager loading external pack documents, globals.json, semantic tokens,
 * JSON themes, and FTB Quests bindings from BOTH:
 *   1. Resource packs: assets/<ns>/mcmc/...
 *   2. Local config directory (higher priority, no pack.mcmeta required): config/mcmc/... (namespace "local")
 * Fully supports F3+T hot-reload cache invalidation.
 */
public final class McmcResourceManager implements ResourceManagerReloadListener {
    public static final McmcResourceManager INSTANCE = new McmcResourceManager();
    public static final String LOCAL_NAMESPACE = "local";
    private static final Pattern LANG_PREFIX_PATTERN = Pattern.compile("^[a-z]{2}_[a-z]{2}/");

    private final ComponentRegistry componentRegistry = BuiltinComponents.createDefaultRegistry();
    private final AtomicInteger reloadGeneration = new AtomicInteger(0);

    private volatile VariableStore variableStore = VariableStore.EMPTY;
    private volatile SemanticTokenRegistry tokenRegistry = SemanticTokenRegistry.EMPTY;
    private volatile FtbQuestsBindings ftbQuestsBindings = FtbQuestsBindings.EMPTY;
    private volatile PatchouliBindings patchouliBindings = PatchouliBindings.EMPTY;
    private volatile GuideMeBindings guideMeBindings = GuideMeBindings.EMPTY;
    private volatile ItemTooltipBindings itemTooltipBindings = ItemTooltipBindings.EMPTY;
    private volatile Map<String, DocumentTheme> themes = Map.of(
            DocumentTheme.VANILLA.id(), DocumentTheme.VANILLA,
            DocumentTheme.DARK_HOST.id(), DocumentTheme.DARK_HOST
    );
    // key: "<ns>:<relativePathUnderDocuments>" (e.g. "mcmc:zh_cn/demo", "local:steam") -> raw markdown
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

    public FtbQuestsBindings ftbQuestsBindings() {
        return ftbQuestsBindings;
    }

    public PatchouliBindings patchouliBindings() {
        return patchouliBindings;
    }

    public GuideMeBindings guideMeBindings() {
        return guideMeBindings;
    }

    public ItemTooltipBindings itemTooltipBindings() {
        return itemTooltipBindings;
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

    /**
     * Lists all deduplicated, language-stripped document IDs (e.g. "local:guide", "mcmc:demo") sorted alphabetically.
     */
    public List<String> listAvailableDocumentIds() {
        Set<String> ids = new TreeSet<>();
        for (String key : rawDocuments.keySet()) {
            int colon = key.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String ns = key.substring(0, colon);
            String rel = key.substring(colon + 1);
            if (LANG_PREFIX_PATTERN.matcher(rel).find()) {
                rel = rel.substring(6); // strip "<xx_yy>/"
            }
            if (!rel.isBlank()) {
                ids.add(ns + ":" + rel);
            }
        }
        return new ArrayList<>(ids);
    }

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        Map<String, Map<String, TypedValue>> globalsByNs = new LinkedHashMap<>();
        Map<String, SemanticToken> loadedTokens = new LinkedHashMap<>();
        Map<String, String> rawThemeJsons = new LinkedHashMap<>();
        Map<String, String> loadedDocs = new LinkedHashMap<>();
        Map<String, FtbQuestsBindings.BindingEntry> loadedBindings = new LinkedHashMap<>();
        Map<String, PatchouliBindings.BindingEntry> loadedPatchouliBindings = new LinkedHashMap<>();
        Map<String, GuideMeBindings.BindingEntry> loadedGuideMeBindings = new LinkedHashMap<>();
        Map<String, ItemTooltipBindings.BindingEntry> loadedItemTooltipBindings = new LinkedHashMap<>();

        // --- Phase 1: Resource packs (assets/<ns>/mcmc/...) ---
        loadFromResourcePacks(resourceManager, globalsByNs, loadedTokens, rawThemeJsons, loadedDocs, loadedBindings, loadedPatchouliBindings, loadedGuideMeBindings, loadedItemTooltipBindings);

        // --- Phase 2: Local config/mcmc/ directory (overrides resource packs; no pack.mcmeta needed) ---
        loadFromConfigDirectory(globalsByNs, loadedTokens, rawThemeJsons, loadedDocs, loadedBindings, loadedPatchouliBindings, loadedGuideMeBindings, loadedItemTooltipBindings);

        this.variableStore = new VariableStore(globalsByNs);
        this.tokenRegistry = new SemanticTokenRegistry(loadedTokens);
        this.themes = ThemeJsonLoader.loadAll(rawThemeJsons);
        this.rawDocuments = Map.copyOf(loadedDocs);
        this.ftbQuestsBindings = new FtbQuestsBindings(loadedBindings);
        this.patchouliBindings = new PatchouliBindings(loadedPatchouliBindings);
        this.guideMeBindings = new GuideMeBindings(loadedGuideMeBindings);
        this.itemTooltipBindings = new ItemTooltipBindings(loadedItemTooltipBindings);
        this.compiledCache.clear();
        int gen = this.reloadGeneration.incrementAndGet();

        McmcMod.LOGGER.info(
                "MCMC resources reloaded (gen={}): docs={}, globalsNs={}, tokens={}, themes={}, ftbBindings={}, patchouliBindings={}, guideMeBindings={}, itemTooltips={}",
                gen,
                loadedDocs.size(),
                globalsByNs.size(),
                loadedTokens.size(),
                this.themes.size(),
                loadedBindings.size(),
                loadedPatchouliBindings.size(),
                loadedGuideMeBindings.size(),
                loadedItemTooltipBindings.size()
        );
    }

    private void loadFromResourcePacks(
            ResourceManager resourceManager,
            Map<String, Map<String, TypedValue>> globalsByNs,
            Map<String, SemanticToken> loadedTokens,
            Map<String, String> rawThemeJsons,
            Map<String, String> loadedDocs,
            Map<String, FtbQuestsBindings.BindingEntry> loadedBindings,
            Map<String, PatchouliBindings.BindingEntry> loadedPatchouliBindings,
            Map<String, GuideMeBindings.BindingEntry> loadedGuideMeBindings,
            Map<String, ItemTooltipBindings.BindingEntry> loadedItemTooltipBindings
    ) {
        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/data", rl -> rl.getPath().endsWith("/globals.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    globalsByNs.put(rl.getNamespace(), VariableStore.parseGlobalsJson(json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse MCMC globals.json at {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/tokens", rl -> rl.getPath().endsWith(".json")).entrySet()) {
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

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/themes", rl -> rl.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            String themeName = stripPrefixAndSuffix(rl.getPath(), "mcmc/themes/", ".json");
            String themeId = rl.getNamespace() + ":" + themeName;
            readUtf8(entry.getValue()).ifPresent(json -> rawThemeJsons.put(themeId, json));
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/documents", rl -> rl.getPath().endsWith(".md")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            String relPath = stripPrefixAndSuffix(rl.getPath(), "mcmc/documents/", ".md");
            readUtf8(entry.getValue()).ifPresent(md -> loadedDocs.put(rl.getNamespace() + ":" + relPath, md));
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/bindings", rl -> rl.getPath().endsWith("/ftbquests.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedBindings.putAll(FtbQuestsBindings.parseJson(rl.getNamespace(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse MCMC bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/bindings", rl -> rl.getPath().endsWith("/patchouli.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedPatchouliBindings.putAll(PatchouliBindings.parseJson(rl.getNamespace(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse MCMC Patchouli bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/bindings", rl -> rl.getPath().endsWith("/guideme.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedGuideMeBindings.putAll(GuideMeBindings.parseJson(rl.getNamespace(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse MCMC GuideME bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("mcmc/bindings", rl -> rl.getPath().endsWith("/tooltips.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedItemTooltipBindings.putAll(ItemTooltipBindings.parseJson(rl.getNamespace(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse MCMC tooltip bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }
    }

    private void loadFromConfigDirectory(
            Map<String, Map<String, TypedValue>> globalsByNs,
            Map<String, SemanticToken> loadedTokens,
            Map<String, String> rawThemeJsons,
            Map<String, String> loadedDocs,
            Map<String, FtbQuestsBindings.BindingEntry> loadedBindings,
            Map<String, PatchouliBindings.BindingEntry> loadedPatchouliBindings,
            Map<String, GuideMeBindings.BindingEntry> loadedGuideMeBindings,
            Map<String, ItemTooltipBindings.BindingEntry> loadedItemTooltipBindings
    ) {
        Path root;
        try {
            root = FMLPaths.CONFIGDIR.get().resolve("mcmc");
            Files.createDirectories(root.resolve("documents"));
        } catch (Throwable ex) {
            return;
        }
        if (!Files.isDirectory(root)) {
            return;
        }

        // config/mcmc/data/globals.json -> namespace "local"
        Path globalsFile = root.resolve("data").resolve("globals.json");
        if (Files.isRegularFile(globalsFile)) {
            readFileUtf8(globalsFile).ifPresent(json -> {
                try {
                    globalsByNs.put(LOCAL_NAMESPACE, VariableStore.parseGlobalsJson(json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse {}: {}", globalsFile, ex.getMessage());
                }
            });
        }

        // config/mcmc/tokens/*.json
        Path tokensDir = root.resolve("tokens");
        if (Files.isDirectory(tokensDir)) {
            walkFiles(tokensDir, ".json").forEach(file -> {
                String rel = normalizeRel(tokensDir, file, ".json");
                String tokenId = LOCAL_NAMESPACE + ":" + rel;
                readFileUtf8(file).ifPresent(json -> {
                    try {
                        loadedTokens.put(tokenId, SemanticToken.parseJson(tokenId, json));
                    } catch (Exception ex) {
                        McmcMod.LOGGER.warn("Failed to parse local token {}: {}", file, ex.getMessage());
                    }
                });
            });
        }

        // config/mcmc/themes/*.json
        Path themesDir = root.resolve("themes");
        if (Files.isDirectory(themesDir)) {
            walkFiles(themesDir, ".json").forEach(file -> {
                String rel = normalizeRel(themesDir, file, ".json");
                readFileUtf8(file).ifPresent(json -> rawThemeJsons.put(LOCAL_NAMESPACE + ":" + rel, json));
            });
        }

        // config/mcmc/documents/**/*.md
        Path docsDir = root.resolve("documents");
        if (Files.isDirectory(docsDir)) {
            walkFiles(docsDir, ".md").forEach(file -> {
                String rel = normalizeRel(docsDir, file, ".md");
                readFileUtf8(file).ifPresent(md -> loadedDocs.put(LOCAL_NAMESPACE + ":" + rel, md));
            });
        }

        // config/mcmc/bindings/ftbquests.json
        Path bindingsFile = root.resolve("bindings").resolve("ftbquests.json");
        if (Files.isRegularFile(bindingsFile)) {
            readFileUtf8(bindingsFile).ifPresent(json -> {
                try {
                    loadedBindings.putAll(FtbQuestsBindings.parseJson(LOCAL_NAMESPACE, json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse {}: {}", bindingsFile, ex.getMessage());
                }
            });
        }

        // config/mcmc/bindings/patchouli.json
        Path patchouliBindingsFile = root.resolve("bindings").resolve("patchouli.json");
        if (Files.isRegularFile(patchouliBindingsFile)) {
            readFileUtf8(patchouliBindingsFile).ifPresent(json -> {
                try {
                    loadedPatchouliBindings.putAll(PatchouliBindings.parseJson(LOCAL_NAMESPACE, json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse {}: {}", patchouliBindingsFile, ex.getMessage());
                }
            });
        }

        // config/mcmc/bindings/guideme.json
        Path guideMeBindingsFile = root.resolve("bindings").resolve("guideme.json");
        if (Files.isRegularFile(guideMeBindingsFile)) {
            readFileUtf8(guideMeBindingsFile).ifPresent(json -> {
                try {
                    loadedGuideMeBindings.putAll(GuideMeBindings.parseJson(LOCAL_NAMESPACE, json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse {}: {}", guideMeBindingsFile, ex.getMessage());
                }
            });
        }

        // config/mcmc/bindings/tooltips.json
        Path tooltipsBindingsFile = root.resolve("bindings").resolve("tooltips.json");
        if (Files.isRegularFile(tooltipsBindingsFile)) {
            readFileUtf8(tooltipsBindingsFile).ifPresent(json -> {
                try {
                    loadedItemTooltipBindings.putAll(ItemTooltipBindings.parseJson(LOCAL_NAMESPACE, json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse {}: {}", tooltipsBindingsFile, ex.getMessage());
                }
            });
        }
    }

    /**
     * Loads and compiles a document by id (e.g. "mcmc:demo" or "local:my_guide"),
     * resolving current language -> en_us -> language-agnostic fallback.
     */
    public Optional<Document> loadDocument(String documentId) {
        return loadDocument(documentId, McmcMod.MOD_ID);
    }

    public Optional<Document> loadDocument(String documentId, String defaultNamespace) {
        if (documentId == null || documentId.isBlank()) {
            return Optional.empty();
        }
        String normalized = documentId.trim();
        String ns = defaultNamespace == null || defaultNamespace.isBlank() ? McmcMod.MOD_ID : defaultNamespace.trim();
        String path = normalized;
        int colon = normalized.indexOf(':');
        if (colon == 0) {
            return Optional.empty();
        }
        if (colon > 0) {
            ns = normalized.substring(0, colon);
            path = normalized.substring(colon + 1);
        }
        if (path.endsWith(".md")) {
            path = path.substring(0, path.length() - 3);
        }
        if (path.isEmpty()) {
            return Optional.empty();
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

    public Optional<BoundItemTooltip> loadItemTooltip(String itemId) {
        return itemTooltipBindings().resolve(itemId).flatMap(binding ->
                loadDocument(binding.resourceId(), binding.namespace()).map(document ->
                        new BoundItemTooltip(binding, document, getTheme(binding.themeId()), reloadGeneration())));
    }

    public record BoundItemTooltip(ItemTooltipBindings.BindingEntry binding, Document document, DocumentTheme theme, int generation) {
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

    private static List<Path> walkFiles(Path dir, String suffix) {
        List<Path> result = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(dir, 6)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(suffix))
                    .forEach(result::add);
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to scan local MCMC directory {}: {}", dir, ex.getMessage());
        }
        return result;
    }

    private static String normalizeRel(Path baseDir, Path file, String suffix) {
        String rel = baseDir.relativize(file).toString().replace('\\', '/');
        if (rel.toLowerCase(Locale.ROOT).endsWith(suffix)) {
            rel = rel.substring(0, rel.length() - suffix.length());
        }
        return rel;
    }

    private static Optional<String> readFileUtf8(Path path) {
        try {
            return Optional.of(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to read local MCMC file {}: {}", path, ex.getMessage());
            return Optional.empty();
        }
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
