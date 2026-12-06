package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.api.CompileContext;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.data.VariableResolver;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

final class TemplateParameters {
    private static final Pattern NAME = Pattern.compile("[a-zA-Z][a-zA-Z0-9_-]*");

    private TemplateParameters() {
    }

    static Optional<Map<String, TypedValue>> bind(TagNode.Element template, TagNode.Element include, CompileContext context) {
        return bind(template, include, context, false);
    }

    static Optional<Map<String, TypedValue>> bind(
            TagNode.Element template,
            TagNode.Element include,
            CompileContext context,
            boolean ignoreUndeclared
    ) {
        Map<String, TypedValue> variables = new LinkedHashMap<>();
        String declaration = template.attrOrDefault("params", "");
        if (!declaration.isBlank()) {
            for (String entry : declaration.split(",", -1)) {
                String[] pair = entry.trim().split(":", -1);
                if (pair.length != 2 || !NAME.matcher(pair[0].trim()).matches()
                        || pair[0].trim().equals("src") || variables.containsKey("param." + pair[0].trim())) {
                    return fail(include, context, "Invalid or repeated parameter declaration '" + entry.trim() + "'.");
                }
                String name = pair[0].trim();
                String type = pair[1].trim();
                String argument = include.attr(name);
                String value = argument != null ? argument : template.attr("default-" + name);
                if (value == null) {
                    return fail(include, context, "Missing required parameter '" + name + "'.");
                }
                Optional<TypedValue> typed = argument != null && VariableResolver.isSinglePlaceholder(argument)
                        ? context.resolveTypedAttr(argument, include.span())
                        : optionalLiteral(value, type);
                if (typed.isEmpty() || !matches(typed.get(), type)) {
                    return fail(include, context, "Expected " + type + " for parameter '" + name + "'.");
                }
                variables.put("param." + name, typed.get());
            }
        }
        if (!ignoreUndeclared) {
            for (String attribute : include.attributes().keySet()) {
                if (!attribute.equals("src") && !variables.containsKey("param." + attribute)) {
                    return fail(include, context, "Undeclared template parameter '" + attribute + "'.");
                }
            }
        }
        return Optional.of(Map.copyOf(variables));
    }

    private static Optional<Map<String, TypedValue>> fail(TagNode.Element include, CompileContext context, String message) {
        context.report(Diagnostic.warn("INVALID_TEMPLATE_PARAMETER", message, include.span()));
        return Optional.empty();
    }

    private static Optional<TypedValue> optionalLiteral(String value, String type) {
        try {
            return switch (type) {
                case "text" -> Optional.of(new TypedValue.TextVal(value));
                case "int" -> Optional.of(new TypedValue.IntVal(Long.parseLong(value.trim())));
                case "number" -> {
                    double parsed = Double.parseDouble(value.trim());
                    yield Double.isFinite(parsed) ? Optional.of(new TypedValue.DecimalVal(parsed)) : Optional.empty();
                }
                case "bool" -> switch (value.trim()) {
                    case "true" -> Optional.of(new TypedValue.BoolVal(true));
                    case "false" -> Optional.of(new TypedValue.BoolVal(false));
                    default -> Optional.empty();
                };
                default -> Optional.empty();
            };
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    private static boolean matches(TypedValue value, String type) {
        return switch (type) {
            case "text" -> value instanceof TypedValue.TextVal;
            case "int" -> value instanceof TypedValue.IntVal;
            case "number" -> value instanceof TypedValue.IntVal
                    || value instanceof TypedValue.DecimalVal decimal && Double.isFinite(decimal.value());
            case "bool" -> value instanceof TypedValue.BoolVal;
            default -> false;
        };
    }
}
