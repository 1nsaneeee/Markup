package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.data.TagPreset;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Public, script-friendly (KubeJS / Java mod) API for registering custom tag presets at runtime.
 *
 * <p>Example:
 * <pre>{@code
 * McmcTagPresetApi.register("Energy", "Stat", Map.of("icon", "energy", "color", "energy", "unit", "FE/t"));
 * }</pre>
 */
public final class McmcTagPresetApi {
    private static final Map<String, TagPreset> RUNTIME_PRESETS = new ConcurrentHashMap<>();

    private McmcTagPresetApi() {
    }

    public static void register(String tag, String base, Map<String, Object> defaults) {
        if (tag == null || tag.isBlank() || base == null || base.isBlank()) {
            return;
        }
        String cleanTag = tag.trim();
        if (!Character.isUpperCase(cleanTag.charAt(0))) {
            return;
        }
        Map<String, String> strDefaults = new LinkedHashMap<>();
        if (defaults != null) {
            defaults.forEach((k, v) -> {
                if (k != null && !k.isBlank() && v != null) {
                    strDefaults.put(k, String.valueOf(v));
                }
            });
        }
        RUNTIME_PRESETS.put(cleanTag, new TagPreset(cleanTag, base.trim(), strDefaults));
    }

    public static void unregister(String tag) {
        if (tag != null) {
            RUNTIME_PRESETS.remove(tag.trim());
        }
    }

    public static void clearRuntimeRegistrations() {
        RUNTIME_PRESETS.clear();
    }

    public static Map<String, TagPreset> snapshot() {
        return Map.copyOf(RUNTIME_PRESETS);
    }
}
