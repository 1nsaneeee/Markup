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
 * Declarative item-ID-to-MCMC-document bindings for native Minecraft item tooltips.
 * Loaded from assets/<ns>/mcmc/bindings/tooltips.json and config/mcmc/bindings/tooltips.json.
 */
public final class ItemTooltipBindings {
    public static final ItemTooltipBindings EMPTY = new ItemTooltipBindings(Map.of());
    public static final int DEFAULT_WIDTH = 216;

    public enum Mode {
        APPEND,
        REPLACE;

        public static Mode parse(String raw, Mode fallback) {
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            String norm = raw.trim().toLowerCase(Locale.ROOT);
            return switch (norm) {
                case "replace", "takeover", "override" -> REPLACE;
                case "append", "below", "attach" -> APPEND;
                default -> fallback;
            };
        }
    }

    public record BindingEntry(
            String resourceId,
            String themeId,
            String namespace,
            Mode mode,
            int width,
            boolean requireShift,
            String shiftHint
    ) {
    }

    private final Map<String, BindingEntry> byItemId;

    public ItemTooltipBindings(Map<String, BindingEntry> byItemId) {
        Map<String, BindingEntry> normalized = new LinkedHashMap<>();
        byItemId.forEach((k, v) -> {
            if (k != null && !k.isBlank() && v != null) {
                normalized.put(k.trim().toLowerCase(Locale.ROOT), v);
            }
        });
        this.byItemId = Collections.unmodifiableMap(normalized);
    }

    public Optional<BindingEntry> resolve(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byItemId.get(itemId.trim().toLowerCase(Locale.ROOT)));
    }

    public int size() {
        return byItemId.size();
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

            String defTheme = "mcmc:dark_host";
            String defNs = (defaultNamespace == null || defaultNamespace.isBlank()) ? "mcmc" : defaultNamespace;
            Mode defMode = Mode.APPEND;
            int defWidth = DEFAULT_WIDTH;
            boolean defRequireShift = false;
            String defShiftHint = null;

            if (obj.has("defaults") && obj.get("defaults").isJsonObject()) {
                JsonObject defaults = obj.getAsJsonObject("defaults");
                defTheme = optString(defaults, "theme", defTheme);
                defNs = optString(defaults, "namespace", defNs);
                defMode = Mode.parse(optString(defaults, "mode", null), defMode);
                defWidth = clampWidth(optInt(defaults, "width", defWidth));
                defRequireShift = optBoolean(defaults, "requireShift", defRequireShift);
                defShiftHint = optString(defaults, "shiftHint", defShiftHint);
            }

            if (obj.has("items") && obj.get("items").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("items").entrySet()) {
                    String itemId = entry.getKey();
                    JsonElement val = entry.getValue();
                    if (itemId == null || itemId.isBlank() || val == null || val.isJsonNull()) {
                        continue;
                    }
                    String normId = itemId.trim().toLowerCase(Locale.ROOT);
                    if (val.isJsonPrimitive() && val.getAsJsonPrimitive().isString()) {
                        String res = val.getAsString().trim();
                        if (!res.isEmpty()) {
                            out.put(normId, new BindingEntry(
                                    res, defTheme, defNs, defMode, defWidth, defRequireShift, defShiftHint
                            ));
                        }
                    } else if (val.isJsonObject()) {
                        JsonObject iObj = val.getAsJsonObject();
                        String res = optString(iObj, "resource", optString(iObj, "document", optString(iObj, "doc", null)));
                        if (res == null || res.isBlank()) {
                            continue;
                        }
                        String theme = optString(iObj, "theme", defTheme);
                        String ns = optString(iObj, "namespace", defNs);
                        Mode mode = Mode.parse(optString(iObj, "mode", null), defMode);
                        int width = clampWidth(optInt(iObj, "width", defWidth));
                        boolean requireShift = optBoolean(iObj, "requireShift", defRequireShift);
                        String shiftHint = optString(iObj, "shiftHint", defShiftHint);
                        out.put(normId, new BindingEntry(
                                res.trim(), theme, ns, mode, width, requireShift, shiftHint
                        ));
                    }
                }
            }
            return out;
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("Invalid tooltips.json bindings: " + ex.getMessage(), ex);
        }
    }

    private static int clampWidth(int w) {
        return Math.max(120, Math.min(360, w));
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) ? el.getAsString() : fallback;
    }

    private static int optInt(JsonObject obj, String key, int fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) ? el.getAsInt() : fallback;
    }

    private static boolean optBoolean(JsonObject obj, String key, boolean fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) ? el.getAsBoolean() : fallback;
    }
}
