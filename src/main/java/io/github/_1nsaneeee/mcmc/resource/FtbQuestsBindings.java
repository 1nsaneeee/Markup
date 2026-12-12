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
 * Declarative zero-intrusion quest-ID-to-document bindings loaded from
 * assets/<ns>/markup/bindings/ftbquests.json and config/markup/bindings/ftbquests.json.
 */
public final class FtbQuestsBindings {
    public static final FtbQuestsBindings EMPTY = new FtbQuestsBindings(Map.of());

    private final Map<String, BindingEntry> byQuestId;

    public FtbQuestsBindings(Map<String, BindingEntry> byQuestId) {
        Map<String, BindingEntry> normalized = new LinkedHashMap<>();
        byQuestId.forEach((k, v) -> {
            if (k != null && !k.isBlank() && v != null) {
                normalized.put(k.trim().toUpperCase(Locale.ROOT), v);
            }
        });
        this.byQuestId = Collections.unmodifiableMap(normalized);
    }

    public record BindingEntry(String resourceId, String themeId, int preferredWidth, String namespace) {
    }

    public Optional<BindingEntry> resolve(String questCodeString) {
        if (questCodeString == null || questCodeString.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byQuestId.get(questCodeString.trim().toUpperCase(Locale.ROOT)));
    }

    Map<String, BindingEntry> entries() {
        return byQuestId;
    }

    public int size() {
        return byQuestId.size();
    }

    public FtbQuestsBindings withOverrides(Map<String, BindingEntry> overrides) {
        if (overrides == null || overrides.isEmpty()) {
            return this;
        }
        Map<String, BindingEntry> merged = new LinkedHashMap<>(this.byQuestId);
        merged.putAll(overrides);
        return new FtbQuestsBindings(merged);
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
            int defWidth = 0;
            String defNs = (defaultNamespace == null || defaultNamespace.isBlank()) ? "markup" : defaultNamespace;
            if (obj.has("defaults") && obj.get("defaults").isJsonObject()) {
                JsonObject defaults = obj.getAsJsonObject("defaults");
                defTheme = optString(defaults, "theme", null);
                defWidth = clampWidth(optInt(defaults, "width", 0));
                defNs = optString(defaults, "namespace", defNs);
            }

            if (obj.has("quests") && obj.get("quests").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("quests").entrySet()) {
                    String questId = entry.getKey();
                    JsonElement val = entry.getValue();
                    if (questId == null || questId.isBlank() || val == null || val.isJsonNull()) {
                        continue;
                    }
                    if (val.isJsonPrimitive() && val.getAsJsonPrimitive().isString()) {
                        String res = val.getAsString().trim();
                        if (!res.isEmpty()) {
                            out.put(questId.trim().toUpperCase(Locale.ROOT), new BindingEntry(res, defTheme, defWidth, defNs));
                        }
                    } else if (val.isJsonObject()) {
                        JsonObject qObj = val.getAsJsonObject();
                        String res = optString(qObj, "resource", optString(qObj, "doc", null));
                        if (res == null || res.isBlank()) {
                            continue;
                        }
                        String theme = optString(qObj, "theme", defTheme);
                        int width = clampWidth(optInt(qObj, "width", defWidth));
                        String ns = optString(qObj, "namespace", defNs);
                        out.put(questId.trim().toUpperCase(Locale.ROOT), new BindingEntry(res.trim(), theme, width, ns));
                    }
                }
            }
            return out;
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("Invalid ftbquests.json bindings: " + ex.getMessage(), ex);
        }
    }

    private static int clampWidth(int w) {
        if (w <= 0) {
            return 0;
        }
        return Math.max(160, Math.min(640, w));
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) ? el.getAsString() : fallback;
    }

    private static int optInt(JsonObject obj, String key, int fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) ? el.getAsInt() : fallback;
    }
}
