package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.data.TagPreset;
import io.github._1nsaneeee.mcmc.data.TypedValue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Public, script-friendly (KubeJS / Java mod) API for registering custom tag presets at runtime.
 */
public final class McmcTagPresetApi {
    private static final AtomicLong NEXT_TOKEN = new AtomicLong(1);
    private static final Map<String, StampedPreset> RUNTIME_PRESETS = new ConcurrentHashMap<>();
    private static final AtomicInteger REVISION = new AtomicInteger(0);

    private record StampedPreset(long token, TagPreset preset) {
    }

    private McmcTagPresetApi() {
    }

    public static int revision() {
        return REVISION.get();
    }

    public static Runnable register(String tag, String base, Map<String, Object> defaults) {
        if (tag == null || tag.isBlank() || base == null || base.isBlank()) {
            return () -> { };
        }
        String cleanTag = tag.trim();
        if (!Character.isUpperCase(cleanTag.charAt(0))) {
            return () -> { };
        }
        Map<String, String> strDefaults = new LinkedHashMap<>();
        if (defaults != null) {
            defaults.forEach((k, v) -> {
                if (k != null && !k.isBlank() && v != null) {
                    String text = v instanceof Number && McmcTooltipApi.toTypedValue(v) instanceof TypedValue.IntVal number
                            ? number.asDisplayString() : String.valueOf(v);
                    strDefaults.put(k, text);
                }
            });
        }
        StampedPreset entry = new StampedPreset(NEXT_TOKEN.getAndIncrement(), new TagPreset(cleanTag, base.trim(), strDefaults));
        RUNTIME_PRESETS.put(cleanTag, entry);
        REVISION.incrementAndGet();
        return () -> {
            if (RUNTIME_PRESETS.remove(cleanTag, entry)) {
                REVISION.incrementAndGet();
            }
        };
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
        if (RUNTIME_PRESETS.isEmpty()) {
            return Map.of();
        }
        Map<String, TagPreset> out = new LinkedHashMap<>(RUNTIME_PRESETS.size());
        RUNTIME_PRESETS.forEach((k, v) -> out.put(k, v.preset()));
        return Map.copyOf(out);
    }
}
