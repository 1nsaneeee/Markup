package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.document.DocumentIndex;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.parser.ControlledTagParser;
import io.github._1nsaneeee.mcmc.document.parser.PreviewDiagnostics;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;
import io.github._1nsaneeee.mcmc.render.ClientRecipeProbe;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic.Severity.*;

/** One read-only pass. Resolve links only after every target has been indexed. */
public final class PackCheck {
    public record Issue(Diagnostic.Severity severity, String location, String code, String detail) {
        public String text() {
            return severity + " " + location + " " + code + " " + detail;
        }
    }

    public record Report(int documents, int templates, int bindings, List<Issue> issues) {
        public long count(Diagnostic.Severity severity) {
            return issues.stream().filter(i -> i.severity() == severity).count();
        }
    }

    private record Link(String document, String location, String target) {}
    private final McmcResourceManager resources;
    private final ClientRecipeProbe.RecipeIndex recipes = ClientRecipeProbe.index();
    private final Set<Issue> issues = new LinkedHashSet<>();
    private final Set<Link> links = new LinkedHashSet<>();
    private final Map<String, DocumentIndex> documents = new HashMap<>();
    private final Map<String, List<Link>> templates = new LinkedHashMap<>();
    private final Set<String> themes = new HashSet<>();
    private final Set<String> contextual = new HashSet<>();
    private int bindings;

    PackCheck(McmcResourceManager resources) {
        this.resources = resources;
        resources.availableThemes().forEach(theme -> themes.add(theme.id()));
    }

    PreviewDiagnostics trace(String id) {
        return new PreviewDiagnostics(id, resources.componentRegistry(), key -> "template " + key)
                .inspect((location, d) -> {
                    String detail = d.message();
                    switch (d.code()) {
                        case "LINK" -> links.add(new Link(id, location, detail));
                        case "ITEM" -> item(location, detail);
                        case "RECIPE" -> recipe(location, detail);
                        default -> {
                            var severity = switch (d.code()) {
                                case "UNKNOWN_ITEM_ID", "INVALID_ITEM_ID" -> ERROR;
                                case "UNDEFINED_VARIABLE", "MISSING_COLLECTION" ->
                                        detail.contains("item.") || detail.contains("quest.") || detail.contains("custom.") ? INFO : WARNING;
                                default -> d.severity();
                            };
                            if (severity == INFO && d.code().equals("UNDEFINED_VARIABLE")) contextual.add(location);
                            if (contextual.contains(location) && switch (d.code()) {
                                case "INVALID_ITEM_ID", "INVALID_TEMPLATE_PARAMETER", "INVALID_TEMPLATE_ID",
                                        "INVALID_RECIPE_ID", "INVALID_LINK_TARGET" -> true;
                                default -> false;
                            }) severity = INFO;
                            issues.add(new Issue(severity, location, d.code(), detail));
                        }
                    }
                });
    }

    void document(String id, Document doc) {
        documents.put(id, DocumentIndex.of(id, doc));
    }

    void template(String id, String source) {
        var references = new ArrayList<Link>();
        templates.put(id, references);
        List<Diagnostic> diagnostics = new ArrayList<>();
        var roots = new ControlledTagParser(source, 1, diagnostics).parseAll().stream()
                .filter(n -> !(n instanceof TagNode.Text t) || !t.content().isBlank()).toList();
        for (var d : diagnostics) issues.add(new Issue(ERROR, "template " + id + ":" + d.span(), d.code(), d.message()));
        if (roots.size() != 1 || !(roots.getFirst() instanceof TagNode.Element root) || !root.name().equals("Template")) {
            issues.add(new Issue(ERROR, "template " + id + ":1:1", "INVALID_TEMPLATE", "Expected one Template root"));
            return;
        }
        collectIncludes(id, root.children(), references);
    }

    private void collectIncludes(String id, List<TagNode> children, List<Link> references) {
        for (var child : children) {
            if (!(child instanceof TagNode.Element el)) continue;
            if (el.name().equals("Include")) {
                String name = el.attrOrDefault("src", "").trim();
                if (!name.contains("{{")) {
                    if (name.endsWith(".md")) name = name.substring(0, name.length() - 3);
                    if (!name.contains(":")) name = id.substring(0, id.indexOf(':') + 1) + name;
                    references.add(new Link(id, "template " + id + ":" + el.span(), name));
                }
            }
            collectIncludes(id, el.children(), references);
        }
    }

    private void checkIncludes(String id, Set<String> path, Set<String> checked) {
        if (!checked.add(id)) return;
        path.add(id);
        for (Link link : templates.get(id)) {
            if (!templates.containsKey(link.target())) {
                issues.add(new Issue(WARNING, link.location(), "MISSING_TEMPLATE", link.target()));
            } else if (path.contains(link.target())) {
                issues.add(new Issue(ERROR, link.location(), "INCLUDE_CYCLE", link.target()));
            } else if (path.size() >= ControlledTagParser.MAX_DEPTH) {
                issues.add(new Issue(WARNING, link.location(), "INCLUDE_LIMIT", link.target()));
            } else {
                checkIncludes(link.target(), path, checked);
            }
        }
        path.remove(id);
    }

    private void item(String location, String id) {
        if (!RecipeRenderer.isRegisteredItem(id)) issues.add(new Issue(ERROR, location, "UNKNOWN_ITEM_ID", id));
    }

    private void recipe(String location, String id) {
        var key = Identifier.tryParse(id);
        if (key != null && recipes.contains(key)) return;
        if (key == null || recipes.complete()) {
            issues.add(new Issue(WARNING, location, "UNKNOWN_RECIPE", id));
        } else {
            issues.add(new Issue(INFO, location, "UNVERIFIED_RECIPE", id));
        }
    }

    void binding(String location, String namespace, String resource, String theme) {
        bindings++;
        String target = resource.contains(":") ? resource : namespace + ":" + resource;
        if (target.endsWith(".md")) target = target.substring(0, target.length() - 3);
        if (!documents.containsKey(target)) issues.add(new Issue(ERROR, location, "MISSING_DOCUMENT", target));
        if (theme != null && !theme.isBlank() && !themes.contains(McmcDocumentApi.normalizeId(theme))) {
            issues.add(new Issue(WARNING, location, "UNKNOWN_THEME", theme));
        }
    }

    Report finish() {
        Set<String> checked = new HashSet<>();
        for (String id : templates.keySet()) checkIncludes(id, new LinkedHashSet<>(), checked);
        for (var link : links) {
            String raw = link.target();
            if (McmcDocumentApi.hasCustomLink(link.document(), raw)) continue;
            if (raw.startsWith("guideme:") || raw.startsWith("patchouli:") || raw.contains("{{") || raw.contains("?")) {
                issues.add(new Issue(INFO, link.location(), "UNVERIFIED_LINK", raw));
                continue;
            }
            var target = DocumentIndex.Target.parse(raw, link.document());
            var doc = documents.get(target.id());
            if (doc == null) issues.add(new Issue(ERROR, link.location(), "MISSING_DOCUMENT", raw));
            else if (!target.anchor().isEmpty() && doc.blockFor(target.anchor()) < 0) {
                issues.add(new Issue(ERROR, link.location(), "MISSING_ANCHOR", raw));
            }
        }
        resources.ftbQuestsBindings().entries().forEach((key, b) -> binding("ftbquests/" + key, b.namespace(), b.resourceId(), b.themeId()));
        resources.patchouliBindings().entries().forEach((key, b) -> binding("patchouli/" + key, b.namespace(), b.resourceId(), b.themeId()));
        resources.guideMeBindings().entries().forEach((key, b) -> binding("guideme/" + key, b.namespace(), b.resourceId(), b.themeId()));
        resources.itemTooltipBindings().entries().forEach((key, b) -> {
            if (!b.enabled()) return;
            binding("tooltips/" + key, b.namespace(), b.resourceId(), b.themeId());
            if (!key.startsWith("#") && !key.startsWith(ItemTooltipBindings.INSTANCE_PREFIX)) item("tooltips/" + key, key);
        });
        return new Report(documents.size(), templates.size(), bindings,
                issues.stream().sorted((a, b) -> b.severity().compareTo(a.severity())).toList());
    }
}
