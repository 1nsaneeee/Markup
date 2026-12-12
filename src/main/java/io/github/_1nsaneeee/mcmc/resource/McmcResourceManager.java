package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.data.TagPreset;
import io.github._1nsaneeee.mcmc.data.TagPresetRegistry;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.document.parser.PreviewDiagnostics;
import io.github._1nsaneeee.mcmc.render.BuiltinPixelIcons;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import io.github._1nsaneeee.mcmc.render.McmcImageManager;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import io.github._1nsaneeee.mcmc.theme.ThemeJsonLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Client-side resource manager loading external pack documents, globals.json, semantic tokens,
 * JSON themes, and FTB Quests bindings from BOTH:
 *   1. Resource packs: assets/<ns>/markup/...
 *   2. Local config directory (higher priority, no pack.mcmeta required): config/markup/... (namespace "local")
 * Fully supports F3+T hot-reload cache invalidation.
 */
public final class McmcResourceManager implements ResourceManagerReloadListener {
    public static final McmcResourceManager INSTANCE = new McmcResourceManager();
    public static final String LOCAL_NAMESPACE = "local";
    private static final Pattern LANG_PREFIX_PATTERN = Pattern.compile("^[a-z]{2}_[a-z]{2}/");
    private static final int MAX_COMPILED_DOCUMENTS = 256;
    private static final int MAX_RESOURCE_BYTES = 1_048_576;

    private final ComponentRegistry componentRegistry = BuiltinComponents.createDefaultRegistry();
    private volatile Snapshot snapshot = new Snapshot(
            0, VariableStore.EMPTY, TagPresetRegistry.EMPTY,
            FtbQuestsBindings.EMPTY, PatchouliBindings.EMPTY, GuideMeBindings.EMPTY, ItemTooltipBindings.EMPTY,
            Map.of(), Map.of(DocumentTheme.VANILLA.id(), DocumentTheme.VANILLA, DocumentTheme.DARK_HOST.id(), DocumentTheme.DARK_HOST),
            Map.of(), Map.of(), Map.of(), Map.of(), new LinkedHashMap<>(16, 0.75f, true)
    );
    private volatile int cachedRuntimeThemeRev = -1;
    private volatile int cachedRuntimeThemeGen = -1;
    private volatile Map<String, DocumentTheme> cachedRuntimeThemes = Map.of();

    private McmcResourceManager() {
    }

    public ComponentRegistry componentRegistry() {
        return componentRegistry;
    }

    public int reloadGeneration() {
        return snapshot.generation() * 1_000_003
                + McmcDocumentApi.revision() * 97
                + McmcTagPresetApi.revision();
    }

    public VariableStore variableStore() {
        return snapshot.variables();
    }

    public FtbQuestsBindings ftbQuestsBindings() {
        return snapshot.ftbQuests().withOverrides(McmcDocumentApi.runtimeFtbQuestBindings());
    }

    public PatchouliBindings patchouliBindings() {
        return snapshot.patchouli().withOverrides(McmcDocumentApi.runtimePatchouliBindings());
    }

    public GuideMeBindings guideMeBindings() {
        return snapshot.guideMe().withOverrides(McmcDocumentApi.runtimeGuideMeBindings());
    }

    public ItemTooltipBindings itemTooltipBindings() {
        return snapshot.itemTooltips();
    }

    public List<DocumentTheme> availableThemes() {
        Snapshot current = this.snapshot;
        Map<String, String> runtime = McmcDocumentApi.runtimeThemeJsons();
        if (runtime.isEmpty()) {
            return current.themes().values().stream().sorted(Comparator.comparing(DocumentTheme::id)).toList();
        }
        resolveTheme(current, null, DocumentTheme.VANILLA);
        return cachedRuntimeThemes.values().stream().sorted(Comparator.comparing(DocumentTheme::id)).toList();
    }

    public DocumentTheme getTheme(String themeId) {
        return getTheme(themeId, DocumentTheme.VANILLA);
    }

    public DocumentTheme getTheme(String themeId, DocumentTheme hostFallback) {
        return resolveTheme(this.snapshot, themeId, hostFallback);
    }

    private DocumentTheme resolveTheme(Snapshot current, String themeId, DocumentTheme hostFallback) {
        String key = McmcDocumentApi.normalizeId(themeId);
        String configured = McmcDocumentApi.normalizeId(McmcClientConfig.active().defaultTheme());
        Map<String, String> runtime = McmcDocumentApi.runtimeThemeJsons();
        if (runtime.isEmpty()) {
            return selectTheme(current.themes(), key, configured, hostFallback);
        }
        int rev = McmcDocumentApi.revision();
        if (cachedRuntimeThemeRev != rev || cachedRuntimeThemeGen != current.generation()) {
            Map<String, String> merged = new LinkedHashMap<>(current.rawThemeJsons());
            merged.putAll(runtime);
            cachedRuntimeThemes = Map.copyOf(ThemeJsonLoader.loadAll(merged));
            cachedRuntimeThemeRev = rev;
            cachedRuntimeThemeGen = current.generation();
        }
        return selectTheme(cachedRuntimeThemes, key, configured, hostFallback);
    }

    /**
     * Resolves an explicitly requested theme first, then the player's configured default, then the host fallback.
     */
    static DocumentTheme selectTheme(Map<String, DocumentTheme> themes, String key, String configured, DocumentTheme fallback) {
        DocumentTheme explicit = key == null ? null : themes.get(key);
        if (explicit != null) {
            return explicit;
        }
        return configured == null ? fallback : themes.getOrDefault(configured, fallback);
    }

    /**
     * Lists all deduplicated, language-stripped document IDs (e.g. "local:guide", "markup:demo") sorted alphabetically.
     */
    public List<String> listAvailableDocumentIds() {
        return resourceIds(snapshot.documents(), McmcDocumentApi.runtimeDocumentIds());
    }

    private static List<String> resourceIds(Map<String, String> sources, Set<String> runtime) {
        Set<String> ids = new TreeSet<>(runtime);
        for (String key : sources.keySet()) {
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
        Map<String, TagPreset> loadedPresets = new LinkedHashMap<>();
        Map<String, String[]> loadedIcons = new LinkedHashMap<>();
        Map<String, String> rawThemeJsons = new LinkedHashMap<>();
        Map<String, String> loadedDocs = new LinkedHashMap<>();
        Map<String, String> loadedTemplates = new LinkedHashMap<>();
        Map<String, FtbQuestsBindings.BindingEntry> loadedBindings = new LinkedHashMap<>();
        Map<String, PatchouliBindings.BindingEntry> loadedPatchouliBindings = new LinkedHashMap<>();
        Map<String, GuideMeBindings.BindingEntry> loadedGuideMeBindings = new LinkedHashMap<>();
        Map<String, ItemTooltipBindings.BindingEntry> loadedItemTooltipBindings = new LinkedHashMap<>();

        // --- Phase 1: Resource packs (assets/<ns>/markup/...) ---
        loadFromResourcePacks(resourceManager, globalsByNs, loadedPresets, loadedIcons, rawThemeJsons, loadedDocs, loadedBindings, loadedPatchouliBindings, loadedGuideMeBindings, loadedItemTooltipBindings);
        for (var entry : resourceManager.listResources("markup/templates", rl -> rl.getPath().endsWith(".md")).entrySet()) {
            var resourceId = entry.getKey();
            String path = stripPrefixAndSuffix(resourceId.getPath(), "markup/templates/", ".md");
            readUtf8(entry.getValue()).ifPresent(md -> loadedTemplates.put(resourceId.getNamespace() + ":" + path, md));
        }

        // Preview overlays must be able to reveal the pack original when a local override disappears.
        var packDocs = Map.copyOf(loadedDocs);
        var packTemplates = Map.copyOf(loadedTemplates);
        // --- Phase 2: Local config/markup/ directory (overrides resource packs; no pack.mcmeta needed) ---
        loadFromConfigDirectory(globalsByNs, loadedPresets, loadedIcons, rawThemeJsons, loadedDocs, loadedTemplates, loadedBindings,
                loadedPatchouliBindings, loadedGuideMeBindings, loadedItemTooltipBindings);
        BuiltinPixelIcons.setResourceIcons(loadedIcons);

        Snapshot next = new Snapshot(
                this.snapshot.generation() + 1, new VariableStore(globalsByNs), new TagPresetRegistry(loadedPresets),
                new FtbQuestsBindings(loadedBindings), new PatchouliBindings(loadedPatchouliBindings),
                new GuideMeBindings(loadedGuideMeBindings), new ItemTooltipBindings(loadedItemTooltipBindings),
                Map.copyOf(rawThemeJsons), Map.copyOf(ThemeJsonLoader.loadAll(rawThemeJsons)), Map.copyOf(loadedDocs), Map.copyOf(loadedTemplates), packDocs, packTemplates,
                new LinkedHashMap<>(16, 0.75f, true)
        );
        this.snapshot = next;
        McmcImageManager.clearCache();
        ExternalContent.invalidate();

        McmcMod.LOGGER.info(
                "Markup resources reloaded (gen={}): docs={}, globalsNs={}, tagPresets={}, themes={}, ftbBindings={}, patchouliBindings={}, guideMeBindings={}, itemTooltips={}",
                next.generation(),
                loadedDocs.size(),
                globalsByNs.size(),
                loadedPresets.size(),
                next.themes().size(),
                loadedBindings.size(),
                loadedPatchouliBindings.size(),
                loadedGuideMeBindings.size(),
                loadedItemTooltipBindings.size()
        );
    }

    private void loadFromResourcePacks(
            ResourceManager resourceManager,
            Map<String, Map<String, TypedValue>> globalsByNs,
            Map<String, TagPreset> loadedPresets,
            Map<String, String[]> loadedIcons,
            Map<String, String> rawThemeJsons,
            Map<String, String> loadedDocs,
            Map<String, FtbQuestsBindings.BindingEntry> loadedBindings,
            Map<String, PatchouliBindings.BindingEntry> loadedPatchouliBindings,
            Map<String, GuideMeBindings.BindingEntry> loadedGuideMeBindings,
            Map<String, ItemTooltipBindings.BindingEntry> loadedItemTooltipBindings
    ) {
        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/data", rl -> rl.getPath().endsWith("/globals.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    globalsByNs.put(rl.getNamespace(), VariableStore.parseGlobalsJson(json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse Markup globals.json at {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/tokens", rl -> rl.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            String presetName = stripPrefixAndSuffix(rl.getPath(), "markup/tokens/", ".json");
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    TagPreset preset = TagPreset.parseJson(presetName, json);
                    loadedPresets.put(rl.getNamespace() + ":" + preset.tag(), preset);
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse Markup tag preset {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/icons", rl -> rl.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            String iconName = stripPrefixAndSuffix(rl.getPath(), "markup/icons/", ".json");
            readUtf8(entry.getValue()).ifPresent(json ->
                    BuiltinPixelIcons.parseIconJson(iconName, json)
                            .ifPresent(parsed -> loadedIcons.put(parsed.getKey(), parsed.getValue())));
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/themes", rl -> rl.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            String themeName = stripPrefixAndSuffix(rl.getPath(), "markup/themes/", ".json");
            String themeId = rl.getNamespace() + ":" + themeName;
            readUtf8(entry.getValue()).ifPresent(json -> rawThemeJsons.put(themeId, json));
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/documents", rl -> rl.getPath().endsWith(".md")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            String relPath = stripPrefixAndSuffix(rl.getPath(), "markup/documents/", ".md");
            readUtf8(entry.getValue()).ifPresent(md -> loadedDocs.put(rl.getNamespace() + ":" + relPath, md));
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/bindings", rl -> rl.getPath().endsWith("/ftbquests.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedBindings.putAll(FtbQuestsBindings.parseJson(rl.getNamespace(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse Markup bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/bindings", rl -> rl.getPath().endsWith("/patchouli.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedPatchouliBindings.putAll(PatchouliBindings.parseJson(rl.getNamespace(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse Markup Patchouli bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }

        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager.listResources("markup/bindings", rl -> rl.getPath().endsWith("/guideme.json")).entrySet()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedGuideMeBindings.putAll(GuideMeBindings.parseJson(rl.getNamespace(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse Markup GuideME bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }

        var tooltipResources = resourceManager.listResources("markup/bindings", rl -> rl.getPath().endsWith("/tooltips.json"));
        for (var entry : tooltipResources.entrySet().stream().sorted(Comparator.comparing(e -> e.getKey().toString())).toList()) {
            ResourceLocation rl = entry.getKey();
            readUtf8(entry.getValue()).ifPresent(json -> {
                try {
                    loadedItemTooltipBindings.putAll(ItemTooltipBindings.parseJson(rl.getNamespace(), rl.toString(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse Markup tooltip bindings at {}: {}", rl, ex.getMessage());
                }
            });
        }
    }

    private void loadFromConfigDirectory(
            Map<String, Map<String, TypedValue>> globalsByNs,
            Map<String, TagPreset> loadedPresets,
            Map<String, String[]> loadedIcons,
            Map<String, String> rawThemeJsons,
            Map<String, String> loadedDocs,
            Map<String, String> loadedTemplates,
            Map<String, FtbQuestsBindings.BindingEntry> loadedBindings,
            Map<String, PatchouliBindings.BindingEntry> loadedPatchouliBindings,
            Map<String, GuideMeBindings.BindingEntry> loadedGuideMeBindings,
            Map<String, ItemTooltipBindings.BindingEntry> loadedItemTooltipBindings
    ) {
        Path root;
        try {
            root = FMLPaths.CONFIGDIR.get().resolve(McmcMod.MOD_ID);
            Files.createDirectories(root.resolve("documents"));
        } catch (Throwable ex) {
            return;
        }
        if (!Files.isDirectory(root)) {
            return;
        }

        // config/markup/client.json (client-side image & security settings)
        Path clientConfigFile = root.resolve("client.json");
        if (Files.isRegularFile(clientConfigFile)) {
            readFileUtf8(clientConfigFile).ifPresent(json -> McmcClientConfig.setActive(McmcClientConfig.parseJson(json)));
        } else {
            McmcClientConfig.setActive(McmcClientConfig.DEFAULT);
        }

        // config/markup/data/globals.json -> namespace "local"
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

        // config/markup/tokens/*.json (author-defined tag presets)
        Path tokensDir = root.resolve("tokens");
        if (Files.isDirectory(tokensDir)) {
            walkFiles(tokensDir, ".json").forEach(file -> {
                String rel = normalizeRel(tokensDir, file, ".json");
                readFileUtf8(file).ifPresent(json -> {
                    try {
                        TagPreset preset = TagPreset.parseJson(rel, json);
                        loadedPresets.put(LOCAL_NAMESPACE + ":" + preset.tag(), preset);
                    } catch (Exception ex) {
                        McmcMod.LOGGER.warn("Failed to parse local tag preset {}: {}", file, ex.getMessage());
                    }
                });
            });
        }

        // config/markup/icons/*.json (author-defined 9x9 tintable pixel icons)
        Path iconsDir = root.resolve("icons");
        if (Files.isDirectory(iconsDir)) {
            walkFiles(iconsDir, ".json").forEach(file -> {
                String rel = normalizeRel(iconsDir, file, ".json");
                readFileUtf8(file).ifPresent(json ->
                        BuiltinPixelIcons.parseIconJson(rel, json)
                                .ifPresent(parsed -> loadedIcons.put(parsed.getKey(), parsed.getValue())));
            });
        }

        // config/markup/themes/*.json
        Path themesDir = root.resolve("themes");
        if (Files.isDirectory(themesDir)) {
            walkFiles(themesDir, ".json").forEach(file -> {
                String rel = normalizeRel(themesDir, file, ".json");
                readFileUtf8(file).ifPresent(json -> rawThemeJsons.put(LOCAL_NAMESPACE + ":" + rel, json));
            });
        }

        // config/markup/documents/**/*.md
        Path docsDir = root.resolve("documents");
        if (Files.isDirectory(docsDir)) {
            walkFiles(docsDir, ".md").forEach(file -> {
                String rel = normalizeRel(docsDir, file, ".md");
                readFileUtf8(file).ifPresent(md -> loadedDocs.put(LOCAL_NAMESPACE + ":" + rel, md));
            });
        }

        Path templatesDir = root.resolve("templates");
        if (Files.isDirectory(templatesDir)) {
            walkFiles(templatesDir, ".md").forEach(file -> {
                String rel = normalizeRel(templatesDir, file, ".md");
                readFileUtf8(file).ifPresent(md -> loadedTemplates.put(LOCAL_NAMESPACE + ":" + rel, md));
            });
        }

        // config/markup/bindings/ftbquests.json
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

        // config/markup/bindings/patchouli.json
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

        // config/markup/bindings/guideme.json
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

        // config/markup/bindings/tooltips.json
        Path tooltipsBindingsFile = root.resolve("bindings").resolve("tooltips.json");
        if (Files.isRegularFile(tooltipsBindingsFile)) {
            readFileUtf8(tooltipsBindingsFile).ifPresent(json -> {
                try {
                    loadedItemTooltipBindings.putAll(ItemTooltipBindings.parseJson(LOCAL_NAMESPACE, tooltipsBindingsFile.toString(), json));
                } catch (Exception ex) {
                    McmcMod.LOGGER.warn("Failed to parse {}: {}", tooltipsBindingsFile, ex.getMessage());
                }
            });
        }
    }

    /**
     * Loads and compiles a document by id (e.g. "markup:demo" or "local:my_guide"),
     * resolving current language -> en_us -> language-agnostic fallback.
     */
    public Optional<Document> loadDocument(String documentId) {
        return loadDocument(documentId, McmcMod.MOD_ID);
    }

    public Optional<Document> loadDocument(String documentId, String defaultNamespace) {
        return loadDocument(this.snapshot, documentId, defaultNamespace, Map.of());
    }

    public Optional<Document> loadDocument(String documentId, Map<String, TypedValue> itemVariables) {
        return loadDocument(this.snapshot, documentId, McmcMod.MOD_ID, itemVariables);
    }

    public Optional<Document> loadDocument(String documentId, String defaultNamespace, Map<String, TypedValue> contextVariables) {
        return loadDocument(this.snapshot, documentId, defaultNamespace, contextVariables != null ? contextVariables : Map.of());
    }

    public Optional<BoundItemTooltip> loadItemTooltip(String itemId) {
        return loadItemTooltip(itemId, Map.of());
    }

    public Optional<BoundItemTooltip> loadItemTooltip(String itemId, Map<String, TypedValue> variables) {
        return loadItemTooltip(itemId, () -> variables);
    }

    public Optional<BoundItemTooltip> loadItemTooltip(String itemId, Supplier<Map<String, TypedValue>> variables) {
        return loadItemTooltip(bindings -> bindings.resolve(itemId), variables);
    }

    public Optional<BoundItemTooltip> loadItemTooltip(Function<ItemTooltipBindings, Optional<ItemTooltipBindings.BindingEntry>> select,
                                                      Supplier<Map<String, TypedValue>> variables) {
        Snapshot current = this.snapshot;
        return select.apply(current.itemTooltips()).flatMap(binding ->
                loadDocument(current, binding.resourceId(), binding.namespace(), variables.get()).map(document ->
                        new BoundItemTooltip(binding, document, resolveTheme(current, binding.themeId(), DocumentTheme.DARK_HOST), current.generation())));
    }

    public Optional<BoundItemTooltip> loadHostItemTooltip(
            Function<ItemTooltipBindings, Optional<ItemTooltipBindings.BindingEntry>> select,
            Supplier<Map<String, TypedValue>> variables) {
        if (!McmcClientConfig.active().livePreview()) return loadItemTooltip(select, variables);
        Snapshot current = snapshot;
        return select.apply(current.itemTooltips()).flatMap(binding -> {
            var context = variables.get();
            var preview = HostPreviews.poll(binding.documentId(), binding.namespace(), null, context);
            return Optional.ofNullable(preview)
                    .or(() -> loadDocument(current, binding.resourceId(), binding.namespace(), context))
                    .map(doc -> new BoundItemTooltip(binding, doc,
                            resolveTheme(current, binding.themeId(), DocumentTheme.DARK_HOST), current.generation()));
        });
    }

    public record BoundItemTooltip(ItemTooltipBindings.BindingEntry binding, Document document, DocumentTheme theme, int generation) {
    }

    private Optional<Document> loadDocument(Snapshot current, String documentId, String defaultNamespace,
                                            Map<String, TypedValue> variables) {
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
        String id = ns + ":" + path;
        String raw = McmcDocumentApi.findRuntimeDocument(id).orElse(null);
        if (raw == null) {
            raw = findRawDocument(current.documents(), ns, path, lang);
        }
        if (raw == null) {
            return Optional.empty();
        }

        CompilationKey key = new CompilationKey(lang, id, McmcTagPresetApi.revision(), McmcDocumentApi.revision(), Map.copyOf(variables));
        Map<CompilationKey, Document> cache = current.compiled();
        synchronized (cache) {
            Document compiled = cache.get(key);
            if (compiled == null) {
                compiled = compileSource(current, raw, ns, lang, key.variables()).withDocumentId(id);
                cache.put(key, compiled);
                if (cache.size() > MAX_COMPILED_DOCUMENTS) {
                    cache.remove(cache.keySet().iterator().next());
                }
            }
            return Optional.of(compiled);
        }
    }

    public Document compileSource(String markdown, String namespace) {
        return compileSource(this.snapshot, markdown, namespace, currentClientLanguage(), Map.of());
    }

    public Document compileSource(String markdown, String namespace, Map<String, TypedValue> contextVariables) {
        return compileSource(this.snapshot, markdown, namespace, currentClientLanguage(),
                contextVariables != null ? contextVariables : Map.of());
    }

    private Document compileSource(Snapshot current, String markdown, String namespace, String language,
                                   Map<String, TypedValue> variables) {
        return compileSource(current, markdown, namespace, language, variables, null, null);
    }

    record Preview(Document document, List<String> messages) {}

    Preview preview(String id, String language, Map<String, TypedValue> variables, PreviewFiles files, String inline) {
        Snapshot current = snapshot;
        String raw = inline != null ? inline : McmcDocumentApi.findRuntimeDocument(id).orElseGet(
                () -> files.lookup("documents", id, language, current.packDocs()));
        if (raw == null) {
            return new Preview(null, files.errors().isEmpty() ? List.of("MISSING_DOCUMENT  " + id) : files.errors());
        }
        String source = files.origins().getOrDefault("documents/" + id, id);
        var trace = new PreviewDiagnostics(source, componentRegistry, files::templateSource);
        Document result = compileSource(current, raw, id.substring(0, id.indexOf(':')), language, variables, files, trace);
        var messages = new ArrayList<>(files.errors());
        messages.addAll(trace.messages());
        if (inline == null) result = result.withDocumentId(id);
        return new Preview(trace.failed() || !files.errors().isEmpty() ? null : result, List.copyOf(messages));
    }

    private Document compileSource(Snapshot current, String markdown, String namespace, String language,
                                   Map<String, TypedValue> variables, PreviewFiles files, PreviewDiagnostics trace) {
        Map<String, TypedValue> mergedVars = variables;
        Map<String, TypedValue> runtimeGlobals = McmcDocumentApi.runtimeGlobalsFor(namespace);
        if (!runtimeGlobals.isEmpty()) {
            mergedVars = new LinkedHashMap<>(runtimeGlobals);
            mergedVars.putAll(variables);
        }
        DocumentParser parser = new DocumentParser(
                this.componentRegistry,
                RecipeRenderer::isRegisteredItem,
                current.variables(),
                current.tagPresets().withOverrides(McmcTagPresetApi.snapshot()),
                id -> McmcDocumentApi.findRuntimeTemplate(id).or(() -> {
                    if (files != null) return Optional.ofNullable(files.lookup("templates", id, language, current.packTemplates()));
                    int separator = id.indexOf(':');
                    return Optional.ofNullable(findRawDocument(current.templates(), id.substring(0, separator),
                            id.substring(separator + 1), language));
                }),
                Locale.forLanguageTag(language.replace('_', '-')),
                key -> I18n.exists(key) ? I18n.get(key) : key
        );
        return parser.parse(markdown, namespace, mergedVars, trace);
    }

    public PackCheck.Report checkAll() {
        var current = snapshot;
        String language = currentClientLanguage();
        var check = new PackCheck(this);
        for (String id : resourceIds(current.templates(), McmcDocumentApi.runtimeTemplateIds())) {
            int colon = id.indexOf(':');
            String source = McmcDocumentApi.findRuntimeTemplate(id).orElseGet(() ->
                    findRawDocument(current.templates(), id.substring(0, colon), id.substring(colon + 1), language));
            if (source != null) check.template(id, source);
        }
        for (String id : resourceIds(current.documents(), McmcDocumentApi.runtimeDocumentIds())) {
            int colon = id.indexOf(':');
            String namespace = id.substring(0, colon);
            String source = McmcDocumentApi.findRuntimeDocument(id).orElseGet(() ->
                    findRawDocument(current.documents(), namespace, id.substring(colon + 1), language));
            if (source != null) {
                check.document(id, compileSource(current, source, namespace, language, Map.of(), null, check.trace(id)));
            }
        }
        return check.finish();
    }

    private static String findRawDocument(Map<String, String> documents, String ns, String path, String lang) {
        String byLang = documents.get(ns + ":" + lang + "/" + path);
        if (byLang != null) {
            return byLang;
        }
        String byEnUs = documents.get(ns + ":en_us/" + path);
        if (byEnUs != null) {
            return byEnUs;
        }
        return documents.get(ns + ":" + path);
    }

    private record CompilationKey(String language, String documentId, int presetRevision, int documentRevision, Map<String, TypedValue> variables) {
    }

    private record Snapshot(
            int generation, VariableStore variables, TagPresetRegistry tagPresets,
            FtbQuestsBindings ftbQuests, PatchouliBindings patchouli, GuideMeBindings guideMe, ItemTooltipBindings itemTooltips,
            Map<String, String> rawThemeJsons, Map<String, DocumentTheme> themes, Map<String, String> documents, Map<String, String> templates,
            Map<String, String> packDocs, Map<String, String> packTemplates,
            Map<CompilationKey, Document> compiled
    ) {
        DocumentTheme theme(String id) {
            return id == null ? DocumentTheme.VANILLA : themes.getOrDefault(id.trim(), DocumentTheme.VANILLA);
        }
    }

    private static List<Path> walkFiles(Path dir, String suffix) {
        List<Path> result = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(dir, 6)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(suffix))
                    .forEach(result::add);
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to scan local Markup directory {}: {}", dir, ex.getMessage());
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
        try (InputStream in = Files.newInputStream(path)) {
            return Optional.of(readBoundedUtf8(in));
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to read local Markup file {}: {}", path, ex.getMessage());
            return Optional.empty();
        }
    }

    static String currentClientLanguage() {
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
            return Optional.of(readBoundedUtf8(in));
        } catch (IOException ex) {
            McmcMod.LOGGER.warn("Failed to read Markup resource: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private static String readBoundedUtf8(InputStream in) throws IOException {
        return readBoundedUtf8(in, false);
    }

    static String readBoundedUtf8(InputStream in, boolean strict) throws IOException {
        byte[] bytes = in.readNBytes(MAX_RESOURCE_BYTES + 1);
        if (bytes.length > MAX_RESOURCE_BYTES) {
            throw new IOException("Markup resource exceeds " + MAX_RESOURCE_BYTES + " bytes");
        }
        String text = strict ? StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                : new String(bytes, StandardCharsets.UTF_8);
        return !text.isEmpty() && text.charAt(0) == '\uFEFF' ? text.substring(1) : text;
    }

    private static String stripPrefixAndSuffix(String path, String prefix, String suffix) {
        String s = path.startsWith(prefix) ? path.substring(prefix.length()) : path;
        if (s.endsWith(suffix)) {
            s = s.substring(0, s.length() - suffix.length());
        }
        return s;
    }
}
