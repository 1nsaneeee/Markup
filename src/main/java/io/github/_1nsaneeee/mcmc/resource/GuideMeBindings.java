package io.github._1nsaneeee.mcmc.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Declarative zero-intrusion GuideME page-ID-to-document bindings loaded from
 * assets/<ns>/markup/bindings/guideme.json and config/markup/bindings/guideme.json.
 *
 * Keys are GuideME page ResourceLocations (with or without trailing ".md"), e.g.:
 *   "ae2:index.md" -> "local:ae2_welcome"
 *   "ae2:items-blocks-machines/charger" -> { "resource": "markup:demo", "theme": "markup:dark_host" }
 */
public final class GuideMeBindings {
    public static final GuideMeBindings EMPTY = new GuideMeBindings(Map.of());

    private final Map<String, BindingEntry> byPageId;

    public GuideMeBindings(Map<String, BindingEntry> byPageId) {
        Map<String, BindingEntry> normalized = new LinkedHashMap<>();
        byPageId.forEach((k, v) -> {
            if (k != null && !k.isBlank() && v != null) {
                normalized.put(normalizePageId(k), v);
            }
        });
        this.byPageId = Collections.unmodifiableMap(normalized);
    }

    public record BindingEntry(String resourceId, String themeId, String namespace) {
    }

    public Optional<BindingEntry> resolve(String pageId) {
        if (pageId == null || pageId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byPageId.get(normalizePageId(pageId)));
    }

    Map<String, BindingEntry> entries() {
        return byPageId;
    }

    public int size() {
        return byPageId.size();
    }

    public GuideMeBindings withOverrides(Map<String, BindingEntry> overrides) {
        if (overrides == null || overrides.isEmpty()) {
            return this;
        }
        Map<String, BindingEntry> merged = new LinkedHashMap<>(this.byPageId);
        merged.putAll(overrides);
        return new GuideMeBindings(merged);
    }

    public static Map<String, BindingEntry> parseJson(String defaultNamespace, String json) {
        Map<String, BindingEntry> out = new LinkedHashMap<>();
        if (json == null || json.isBlank()) {
            return out;
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                return out;
            }
            JsonObject obj = root.getAsJsonObject();

            String defTheme = null;
            String defNs = (defaultNamespace == null || defaultNamespace.isBlank()) ? "markup" : defaultNamespace;
            if (obj.has("defaults") && obj.get("defaults").isJsonObject()) {
                JsonObject defaults = obj.getAsJsonObject("defaults");
                defTheme = optString(defaults, "theme", null);
                defNs = optString(defaults, "namespace", defNs);
            }

            if (obj.has("pages") && obj.get("pages").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("pages").entrySet()) {
                    String key = entry.getKey();
                    JsonElement val = entry.getValue();
                    if (key == null || key.isBlank() || val == null || val.isJsonNull()) {
                        continue;
                    }
                    String normKey = normalizePageId(key);
                    if (val.isJsonPrimitive() && val.getAsJsonPrimitive().isString()) {
                        String res = val.getAsString().trim();
                        if (!res.isEmpty()) {
                            out.put(normKey, new BindingEntry(res, defTheme, defNs));
                        }
                    } else if (val.isJsonObject()) {
                        JsonObject pObj = val.getAsJsonObject();
                        String res = optString(pObj, "resource", optString(pObj, "document", optString(pObj, "doc", null)));
                        if (res == null || res.isBlank()) {
                            continue;
                        }
                        String theme = optString(pObj, "theme", defTheme);
                        String ns = optString(pObj, "namespace", defNs);
                        out.put(normKey, new BindingEntry(res.trim(), theme, ns));
                    }
                }
            }
            return out;
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("Invalid guideme.json bindings: " + ex.getMessage(), ex);
        }
    }

    private static String normalizePageId(String id) {
        String norm = id.trim().toLowerCase(Locale.ROOT);
        if (norm.endsWith(".md")) {
            norm = norm.substring(0, norm.length() - 3);
        }
        return norm;
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) ? el.getAsString() : fallback;
    }
}
