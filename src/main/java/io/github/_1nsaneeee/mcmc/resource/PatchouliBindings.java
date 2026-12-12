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
 * Declarative zero-intrusion Patchouli entry/page-to-document bindings loaded from
 * assets/<ns>/markup/bindings/patchouli.json and config/markup/bindings/patchouli.json.
 *
 * Key formats supported under "pages":
 *   - "modid:entry_id#0"  -> targets specific 0-based page index in that entry
 *   - "modid:entry_id"    -> targets page 0 of that entry
 */
public final class PatchouliBindings {
    public static final PatchouliBindings EMPTY = new PatchouliBindings(Map.of());

    private final Map<String, BindingEntry> byPageKey;

    public PatchouliBindings(Map<String, BindingEntry> byPageKey) {
        Map<String, BindingEntry> normalized = new LinkedHashMap<>();
        byPageKey.forEach((k, v) -> {
            if (k != null && !k.isBlank() && v != null) {
                normalized.put(normalizeKey(k), v);
            }
        });
        this.byPageKey = Collections.unmodifiableMap(normalized);
    }

    public record BindingEntry(String resourceId, String themeId, String namespace, boolean spanBoth) {
    }

    public Optional<BindingEntry> resolve(String entryId, int pageIndex) {
        if (entryId == null || entryId.isBlank() || pageIndex < 0) {
            return Optional.empty();
        }
        String normEntry = normalizeKey(entryId);
        BindingEntry exact = byPageKey.get(normEntry + "#" + pageIndex);
        if (exact != null) {
            return Optional.of(exact);
        }
        if (pageIndex == 0) {
            return Optional.ofNullable(byPageKey.get(normEntry));
        }
        return Optional.empty();
    }

    Map<String, BindingEntry> entries() {
        return byPageKey;
    }

    public int size() {
        return byPageKey.size();
    }

    public PatchouliBindings withOverrides(Map<String, BindingEntry> overrides) {
        if (overrides == null || overrides.isEmpty()) {
            return this;
        }
        Map<String, BindingEntry> merged = new LinkedHashMap<>(this.byPageKey);
        merged.putAll(overrides);
        return new PatchouliBindings(merged);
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
            boolean defSpanBoth = false;
            if (obj.has("defaults") && obj.get("defaults").isJsonObject()) {
                JsonObject defaults = obj.getAsJsonObject("defaults");
                defTheme = optString(defaults, "theme", null);
                defNs = optString(defaults, "namespace", defNs);
                defSpanBoth = parseSpanBoth(optString(defaults, "span", "single"));
            }

            JsonObject pagesObj = null;
            if (obj.has("pages") && obj.get("pages").isJsonObject()) {
                pagesObj = obj.getAsJsonObject("pages");
            } else if (obj.has("entries") && obj.get("entries").isJsonObject()) {
                pagesObj = obj.getAsJsonObject("entries");
            }

            if (pagesObj != null) {
                for (Map.Entry<String, JsonElement> entry : pagesObj.entrySet()) {
                    String key = entry.getKey();
                    JsonElement val = entry.getValue();
                    if (key == null || key.isBlank() || val == null || val.isJsonNull()) {
                        continue;
                    }
                    String normKey = normalizeKey(key);
                    if (val.isJsonPrimitive() && val.getAsJsonPrimitive().isString()) {
                        String res = val.getAsString().trim();
                        if (!res.isEmpty()) {
                            out.put(normKey, new BindingEntry(res, defTheme, defNs, defSpanBoth));
                        }
                    } else if (val.isJsonObject()) {
                        JsonObject pObj = val.getAsJsonObject();
                        String res = optString(pObj, "resource", optString(pObj, "document", optString(pObj, "doc", null)));
                        if (res == null || res.isBlank()) {
                            continue;
                        }
                        String theme = optString(pObj, "theme", defTheme);
                        String ns = optString(pObj, "namespace", defNs);
                        boolean spanBoth = pObj.has("span")
                                ? parseSpanBoth(optString(pObj, "span", "single"))
                                : defSpanBoth;
                        out.put(normKey, new BindingEntry(res.trim(), theme, ns, spanBoth));
                    }
                }
            }
            return out;
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("Invalid patchouli.json bindings: " + ex.getMessage(), ex);
        }
    }

    public static boolean parseSpanBoth(String span) {
        if (span == null) {
            return false;
        }
        String norm = span.trim().toLowerCase(Locale.ROOT);
        return norm.equals("both") || norm.equals("double") || norm.equals("spread") || norm.equals("full");
    }

    private static String normalizeKey(String key) {
        return key.trim().toLowerCase(Locale.ROOT);
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) ? el.getAsString() : fallback;
    }
}
