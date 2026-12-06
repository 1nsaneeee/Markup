package io.github._1nsaneeee.mcmc.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Generic data-driven tag preset loaded from {@code mcmc/tokens/*.json} or registered at runtime.
 *
 * <p>Java hardcodes zero component-specific fields here: a preset only declares its custom
 * {@code tag} name, the {@code base} component it delegates to (any inline or block component such
 * as {@code Stat}, {@code Span}, {@code Icon}, {@code Box}, {@code Callout}), and a free-form
 * {@code defaults} attribute map. Call-site attributes always override defaults (including passing
 * {@code ""} to suppress a default).
 */
public record TagPreset(
        String tag,
        String base,
        Map<String, String> defaults
) {
    public TagPreset {
        tag = tag == null ? "" : tag.trim();
        base = base == null ? "" : base.trim();
        defaults = defaults == null ? Map.of() : Map.copyOf(defaults);
    }

    public TagNode.Element applyTo(TagNode.Element callSite) {
        Map<String, String> merged = new LinkedHashMap<>(defaults);
        merged.putAll(callSite.attributes());
        return new TagNode.Element(
                base,
                merged,
                callSite.children(),
                callSite.rawInnerText(),
                callSite.selfClosing(),
                callSite.span(),
                callSite.bodyStartLine(),
                callSite.startOffset(),
                callSite.bodyOffset(),
                callSite.endOffset()
        );
    }

    public static TagPreset parseJson(String fallbackFileName, String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Empty tag preset JSON");
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                throw new IllegalArgumentException("Tag preset JSON must be an object");
            }
            JsonObject obj = root.getAsJsonObject();
            String tag = optString(obj, "tag", toPascalCase(fallbackFileName));
            String base = optString(obj, "base", "");
            if (tag.isBlank() || !Character.isUpperCase(tag.charAt(0))) {
                throw new IllegalArgumentException("Tag preset 'tag' must start with an uppercase letter: " + tag);
            }
            if (base.isBlank()) {
                throw new IllegalArgumentException("Tag preset '" + tag + "' requires a 'base' component name");
            }
            Map<String, String> defaults = new LinkedHashMap<>();
            if (obj.has("defaults") && obj.get("defaults").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("defaults").entrySet()) {
                    JsonElement val = entry.getValue();
                    if (val != null && val.isJsonPrimitive()) {
                        defaults.put(entry.getKey(), val.getAsString());
                    }
                }
            }
            return new TagPreset(tag, base, defaults);
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("Invalid tag preset JSON: " + ex.getMessage(), ex);
        }
    }

    public static String toPascalCase(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        int slash = raw.lastIndexOf('/');
        String name = slash >= 0 ? raw.substring(slash + 1) : raw;
        StringBuilder sb = new StringBuilder(name.length());
        boolean upperNext = true;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '_' || c == '-' || c == ' ') {
                upperNext = true;
            } else if (upperNext) {
                sb.append(Character.toUpperCase(c));
                upperNext = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString())
                ? el.getAsString().trim()
                : fallback;
    }
}
