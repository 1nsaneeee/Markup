package io.github._1nsaneeee.mcmc.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Stores static pack.* variables per namespace loaded from assets/<ns>/markup/data/globals.json.
 * No implicit cross-namespace fallback: each document resolves pack.* strictly within its own namespace.
 */
public final class VariableStore {
    public static final VariableStore EMPTY = new VariableStore(Map.of());

    // namespace -> ("reactor.output" -> TypedValue)
    private final Map<String, Map<String, TypedValue>> byNamespace;

    public VariableStore(Map<String, Map<String, TypedValue>> byNamespace) {
        Map<String, Map<String, TypedValue>> copy = new LinkedHashMap<>();
        byNamespace.forEach((ns, map) -> copy.put(ns, Map.copyOf(map)));
        this.byNamespace = Collections.unmodifiableMap(copy);
    }

    public Optional<TypedValue> resolve(String documentNamespace, String expression) {
        if (expression == null || expression.isBlank()) {
            return Optional.empty();
        }
        String trimmed = expression.trim();
        if (!trimmed.startsWith("pack.")) {
            return Optional.empty();
        }
        String keyPath = trimmed.substring("pack.".length());
        Map<String, TypedValue> nsMap = byNamespace.get(documentNamespace);
        if (nsMap == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(nsMap.get(keyPath));
    }

    public static Map<String, TypedValue> parseGlobalsJson(String json) {
        Map<String, TypedValue> flat = new LinkedHashMap<>();
        if (json == null || json.isBlank()) {
            return flat;
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                return flat;
            }
            flatten("", root.getAsJsonObject(), flat, 0);
            return flat;
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("Invalid globals.json: " + ex.getMessage(), ex);
        }
    }

    private static void flatten(String prefix, JsonObject obj, Map<String, TypedValue> out, int depth) {
        if (depth > 8) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            JsonElement el = entry.getValue();
            if (el == null || el.isJsonNull()) {
                continue;
            }
            if (el.isJsonObject()) {
                flatten(key, el.getAsJsonObject(), out, depth + 1);
            } else if (el.isJsonArray()) {
                var rows = new ArrayList<Map<String, TypedValue>>();
                for (var element : el.getAsJsonArray()) {
                    Map<String, TypedValue> row = new LinkedHashMap<>();
                    if (element.isJsonObject()) flatten("", element.getAsJsonObject(), row, depth + 1);
                    else if (element.isJsonPrimitive()) putPrimitive(row, "value", element);
                    else continue;
                    rows.add(row);
                }
                out.put(key, new TypedValue.Rows(rows));
            } else if (el.isJsonPrimitive()) {
                putPrimitive(out, key, el);
            }
        }
    }

    private static void putPrimitive(Map<String, TypedValue> out, String key, JsonElement el) {
        JsonPrimitive p = el.getAsJsonPrimitive();
        if (p.isBoolean()) {
            out.put(key, new TypedValue.BoolVal(p.getAsBoolean()));
        } else if (p.isNumber()) {
            String raw = p.getAsString();
            if (!raw.contains(".") && !raw.contains("e") && !raw.contains("E")) {
                try {
                    out.put(key, new TypedValue.IntVal(Long.parseLong(raw)));
                    return;
                } catch (NumberFormatException ignored) {
                    // Integers outside long range use the decimal representation below.
                }
            }
            out.put(key, new TypedValue.DecimalVal(p.getAsDouble()));
        } else if (p.isString()) {
            out.put(key, new TypedValue.TextVal(p.getAsString()));
        }
    }
}
