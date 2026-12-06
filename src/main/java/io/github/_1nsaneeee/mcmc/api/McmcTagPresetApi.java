package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.data.TagPreset;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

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
    private static final AtomicInteger REVISION = new AtomicInteger(0);

    private McmcTagPresetApi() {
    }

    public static int revision() {
        return REVISION.get();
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
        REVISION.incrementAndGet();
    }

    public static void unregister(String tag) {
        if (tag != null && RUNTIME_PRESETS.remove(tag.trim()) != null) {
            REVISION.incrementAndGet();
        }
    }

    public static void clearRuntimeRegistrations() {
        if (!RUNTIME_PRESETS.isEmpty()) {
            RUNTIME_PRESETS.clear();
            REVISION.incrementAndGet();
        }
    }

    public static Map<String, TagPreset> snapshot() {
        return Map.copyOf(RUNTIME_PRESETS);
    }
}
