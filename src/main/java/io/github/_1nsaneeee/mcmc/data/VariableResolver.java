package io.github._1nsaneeee.mcmc.data;

import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves {{ pack.* }} variable references into typed values or literal display text.
 * Text values are never re-parsed as Markdown/XML tags (injection-safe by construction).
 */
public final class VariableResolver {
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*}}");

    private VariableResolver() {
    }

    /**
     * Resolves an attribute value that may be a single typed variable reference like "{{ pack.furnace.cost }}".
     */
    public static Optional<TypedValue> resolveSingleExpression(
            String raw,
            String documentNamespace,
            VariableStore store,
            SourceSpan span,
            Consumer<Diagnostic> diagnostics
    ) {
        return resolveSingleExpression(raw, documentNamespace, expression -> store.resolve(documentNamespace, expression), span, diagnostics);
    }

    public static Optional<TypedValue> resolveSingleExpression(
            String raw,
            String documentNamespace,
            Function<String, Optional<TypedValue>> lookup,
            SourceSpan span,
            Consumer<Diagnostic> diagnostics
    ) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        Matcher m = PLACEHOLDER_PATTERN.matcher(trimmed);
        if (!m.matches()) {
            return Optional.empty();
        }
        String expr = m.group(1);
        Optional<TypedValue> val = lookup.apply(expr);
        if (val.isEmpty()) {
            diagnostics.accept(Diagnostic.warn(
                    "UNDEFINED_VARIABLE",
                    "Undefined variable '{{ " + expr + " }}' in namespace '" + documentNamespace + "'.",
                    span
            ));
        }
        return val;
    }

    public static boolean isSinglePlaceholder(String raw) {
        return raw != null && PLACEHOLDER_PATTERN.matcher(raw.trim()).matches();
    }

    /**
     * Interpolates {{ pack.* }} inside literal prose text. Undefined variables degrade to "?" with a diagnostic.
     */
    public static String interpolateText(
            String text,
            String documentNamespace,
            VariableStore store,
            SourceSpan span,
            Consumer<Diagnostic> diagnostics
    ) {
        return interpolateText(text, documentNamespace, expression -> store.resolve(documentNamespace, expression), span, diagnostics);
    }

    public static String interpolateText(
            String text,
            String documentNamespace,
            Function<String, Optional<TypedValue>> lookup,
            SourceSpan span,
            Consumer<Diagnostic> diagnostics
    ) {
        if (text == null || !text.contains("{{")) {
            return text;
        }
        Matcher m = PLACEHOLDER_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder(text.length());
        while (m.find()) {
            String expr = m.group(1);
            Optional<TypedValue> val = lookup.apply(expr);
            String replacement;
            if (val.isPresent()) {
                replacement = val.get().asDisplayString();
            } else {
                diagnostics.accept(Diagnostic.warn(
                        "UNDEFINED_VARIABLE",
                        "Undefined variable '{{ " + expr + " }}' in namespace '" + documentNamespace + "'.",
                        span
                ));
                replacement = "?";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
