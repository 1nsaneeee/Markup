package io.github._1nsaneeee.mcmc.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Loads whitelisted JSON themes from assets/<ns>/mcmc/themes/<name>.json with inheritance cycle detection.
 */
public final class ThemeJsonLoader {
    private ThemeJsonLoader() {
    }

    public static Map<String, DocumentTheme> loadAll(Map<String, String> rawThemeJsons) {
        Map<String, DocumentTheme> resolved = new LinkedHashMap<>();
        resolved.put(DocumentTheme.VANILLA.id(), DocumentTheme.VANILLA);
        resolved.put(DocumentTheme.DARK_HOST.id(), DocumentTheme.DARK_HOST);

        Map<String, JsonObject> parsedObjects = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : rawThemeJsons.entrySet()) {
            try {
                JsonElement el = JsonParser.parseString(entry.getValue());
                if (el.isJsonObject()) {
                    parsedObjects.put(entry.getKey(), el.getAsJsonObject());
                }
            } catch (JsonSyntaxException ignored) {
                // Invalid theme JSON degrades safely to built-in default
            }
        }

        for (String id : parsedObjects.keySet()) {
            resolveRecursive(id, parsedObjects, resolved, new HashSet<>());
        }
        return resolved;
    }

    private static DocumentTheme resolveRecursive(
            String id,
            Map<String, JsonObject> parsedObjects,
            Map<String, DocumentTheme> resolved,
            Set<String> visiting
    ) {
        if (resolved.containsKey(id)) {
            return resolved.get(id);
        }
        JsonObject obj = parsedObjects.get(id);
        if (obj == null || !visiting.add(id)) {
            // Cycle detected or missing parent -> safe fallback to VANILLA
            return DocumentTheme.VANILLA;
        }

        String parentId = optString(obj, "extends", DocumentTheme.VANILLA.id());
        DocumentTheme base = resolved.containsKey(parentId)
                ? resolved.get(parentId)
                : resolveRecursive(parentId, parsedObjects, resolved, visiting);

        DocumentTheme merged = applyOverlay(id, base, obj);
        visiting.remove(id);
        resolved.put(id, merged);
        return merged;
    }

    private static DocumentTheme applyOverlay(String id, DocumentTheme base, JsonObject obj) {
        ResourceLocation fontId = base.fontId();
        String fontStr = optString(obj, "font", null);
        if (fontStr != null && !fontStr.isBlank()) {
            ResourceLocation parsed = ResourceLocation.tryParse(fontStr.trim());
            if (parsed != null) {
                fontId = parsed;
            }
        }

        Map<String, Integer> namedColors = new LinkedHashMap<>(base.namedColors());
        if (obj.has("colors") && obj.get("colors").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : obj.getAsJsonObject("colors").entrySet()) {
                if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isString()) {
                    Integer argb = parseHexColor(e.getValue().getAsString());
                    if (argb != null) {
                        namedColors.put(e.getKey(), argb);
                    }
                }
            }
        }

        Map<String, TokenStyle> tokenStyles = new LinkedHashMap<>(base.tokenStyles());
        if (obj.has("styles") && obj.get("styles").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : obj.getAsJsonObject("styles").entrySet()) {
                if (e.getValue().isJsonObject()) {
                    JsonObject sObj = e.getValue().getAsJsonObject();
                    Integer color = resolveColorRef(optString(sObj, "color", null), namedColors);
                    String icon = optString(sObj, "icon", null);
                    boolean bold = optBool(sObj, "bold", false);
                    boolean italic = optBool(sObj, "italic", false);
                    tokenStyles.put(e.getKey(), new TokenStyle(color, icon, bold, italic));
                }
            }
        }

        int paragraphSpacing = base.paragraphSpacing();
        int sectionSpacing = base.sectionSpacing();
        if (obj.has("spacing") && obj.get("spacing").isJsonObject()) {
            JsonObject sp = obj.getAsJsonObject("spacing");
            paragraphSpacing = clampInt(optInt(sp, "paragraph", paragraphSpacing), 2, 24);
            sectionSpacing = clampInt(optInt(sp, "section", sectionSpacing), 4, 32);
        }

        int headingColor = namedColors.getOrDefault("heading", base.headingColor());
        int textColor = namedColors.getOrDefault("text", base.textColor());
        int linkColor = namedColors.getOrDefault("link", base.linkColor());

        return new DocumentTheme(
                id,
                fontId,
                base.panelBg(),
                base.panelHighlight(),
                base.panelShadow(),
                base.panelOuterBorder(),
                textColor,
                base.mutedTextColor(),
                headingColor,
                linkColor,
                base.textDropShadow(),
                base.dividerLight(),
                base.dividerDark(),
                base.codeBg(),
                base.codeBorder(),
                base.codeTextColor(),
                base.tableHeaderBg(),
                base.tableBorderColor(),
                base.slotBg(),
                base.slotBorderDark(),
                base.slotBorderLight(),
                paragraphSpacing,
                sectionSpacing,
                namedColors,
                tokenStyles
        );
    }

    public static Integer parseHexColor(String raw) {
        if (raw == null) {
            return null;
        }
        String hex = raw.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() == 6) {
            try {
                return (int) (0xFF000000L | Long.parseLong(hex, 16));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        if (hex.length() == 8) {
            try {
                return (int) Long.parseLong(hex, 16);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Integer resolveColorRef(String ref, Map<String, Integer> namedColors) {
        if (ref == null || ref.isBlank()) {
            return null;
        }
        Integer named = namedColors.get(ref.trim());
        if (named != null) {
            return named;
        }
        return parseHexColor(ref);
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) ? el.getAsString() : fallback;
    }

    private static boolean optBool(JsonObject obj, String key, boolean fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) ? el.getAsBoolean() : fallback;
    }

    private static int optInt(JsonObject obj, String key, int fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) ? el.getAsInt() : fallback;
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
