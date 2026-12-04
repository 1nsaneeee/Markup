package io.github._1nsaneeee.mcmc.semantic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

/**
 * Data-driven semantic token definition loaded from assets/<ns>/mcmc/tokens/<name>.json.
 * Separates game meaning (label, unit, tooltip, style key) from visual Theme presentation.
 */
public record SemanticToken(
        String id,
        String kind,
        String label,
        String unit,
        String tooltip,
        String style
) {
    public static SemanticToken parseJson(String id, String json) {
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                throw new IllegalArgumentException("Token definition must be a JSON object");
            }
            JsonObject obj = root.getAsJsonObject();
            String kind = optString(obj, "kind", "inline");
            String label = optString(obj, "label", "");
            String unit = optString(obj, "unit", "");
            String tooltip = optString(obj, "tooltip", "");
            String style = optString(obj, "style", extractLocalName(id));
            return new SemanticToken(id, kind, label, unit, tooltip, style);
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("Invalid semantic token JSON: " + ex.getMessage(), ex);
        }
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            return el.getAsString();
        }
        return fallback;
    }

    private static String extractLocalName(String id) {
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }
}
