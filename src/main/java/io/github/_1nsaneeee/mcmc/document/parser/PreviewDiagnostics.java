package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/** Per-compilation author feedback. Kept separate from the IR and compatibility parser warnings. */
public final class PreviewDiagnostics {
    private static final Map<String, Set<String>> BUILTINS = attributes();
    private final List<String> chain = new ArrayList<>();
    private final Set<String> messages = new LinkedHashSet<>();
    private final ComponentRegistry registry;
    private final UnaryOperator<String> templateSource;
    private String source;
    private int failures;

    public PreviewDiagnostics(String source, ComponentRegistry registry, UnaryOperator<String> templateSource) {
        this.templateSource = templateSource;
        this.source = source;
        this.registry = registry;
    }

    private static Map<String, Set<String>> attributes() {
        Map<String, Set<String>> result = new HashMap<>();
        for (var spec : BuiltinComponents.createDefaultRegistry().componentSpecs()) {
            if (spec.scope().equals("property")) continue;
            var keys = result.computeIfAbsent(spec.name(), ignored -> new LinkedHashSet<>());
            for (var attribute : spec.attributes()) keys.add(attribute.name());
        }
        return result;
    }

    static boolean builtin(String tag) {
        return BUILTINS.containsKey(tag);
    }

    void attribute(String tag, String name, SourceSpan span, boolean duplicate) {
        if (duplicate) report(Diagnostic.warn("DUPLICATE_ATTRIBUTE", tag + " @" + name, span));
        var keys = BUILTINS.get(tag);
        if (keys == null || name.equals("class") || keys.contains(name) || registry.propertyHandlers().containsKey(name)) return;
        String hint = keys.stream().filter(k -> similar(name, k)).findFirst().orElse("");
        report(Diagnostic.warn("UNKNOWN_ATTRIBUTE", tag + " @" + name + (hint.isEmpty() ? "" : " → " + hint), span));
    }

    private static boolean similar(String a, String b) {
        if (a.equalsIgnoreCase(b)) return true;
        if (a.length() > b.length()) return similar(b, a);
        if (a.length() < 2 || b.length() - a.length() > 1) return false;
        int i = 0;
        while (i < a.length() && a.charAt(i) == b.charAt(i)) i++;
        if (i == a.length()) return true;
        if (a.substring(i + (a.length() == b.length() ? 1 : 0)).equals(b.substring(i + 1))) return true;
        return a.length() == b.length() && i + 1 < a.length() && a.charAt(i) == b.charAt(i + 1)
                && a.charAt(i + 1) == b.charAt(i) && a.substring(i + 2).equals(b.substring(i + 2));
    }

    void enter(String template, SourceSpan span) {
        chain.add(source + ":" + span.startLine() + ":" + span.startColumn());
        source = templateSource.apply(template);
    }

    void leave(String previous) {
        chain.removeLast();
        source = previous;
    }

    void restoreSource(String location) {
        source = location;
    }

    String source() {
        return source;
    }

    public void report(Diagnostic d) {
        if (d.severity() == Diagnostic.Severity.ERROR || switch (d.code()) {
            case "UNCLOSED_TAG", "UNEXPECTED_CLOSING_TAG", "MALFORMED_TAG", "UNCLOSED_ATTRIBUTE_QUOTE",
                    "MISSING_TEMPLATE", "INVALID_TEMPLATE", "INVALID_TEMPLATE_ID", "INVALID_TEMPLATE_PARAMETER",
                    "INCLUDE_LIMIT", "INCLUDE_CYCLE" -> true;
            default -> false;
        }) failures++;
        if (messages.size() < 64) {
            // Include argument diagnostics carry the caller's span, even while binding a template.
            boolean argument = d.code().equals("INVALID_TEMPLATE_PARAMETER") && !chain.isEmpty();
            String location = argument ? chain.getLast() : source + ":" + d.span().startLine() + ":" + d.span().startColumn();
            messages.add(location + "  "
                    + d.code() + "  " + d.message() + (argument ? " (" + source + ")" : "")
                    + (chain.isEmpty() ? "" : "\n↳ " + String.join(" → ", chain)));
        }
    }

    int checkpoint() {
        return failures;
    }

    void recovered(int checkpoint) {
        failures = checkpoint;
    }

    public boolean failed() {
        return failures > 0;
    }

    public List<String> messages() {
        return List.copyOf(messages);
    }
}
