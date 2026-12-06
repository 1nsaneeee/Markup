package io.github._1nsaneeee.mcmc.data;

import io.github._1nsaneeee.mcmc.document.parser.TagNode;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Registry of author-defined {@link TagPreset} aliases keyed by PascalCase tag name.
 * Supports chained presets up to {@link #MAX_CHAIN_DEPTH} with cycle protection.
 */
public final class TagPresetRegistry {
    public static final TagPresetRegistry EMPTY = new TagPresetRegistry(Map.of());
    public static final int MAX_CHAIN_DEPTH = 4;

    private final Map<String, TagPreset> presets;

    public TagPresetRegistry(Map<String, TagPreset> presets) {
        Map<String, TagPreset> copy = new LinkedHashMap<>();
        if (presets != null) {
            presets.forEach((k, v) -> {
                if (k != null && !k.isBlank() && v != null && !v.base().isBlank()) {
                    copy.put(k, v);
                }
            });
        }
        this.presets = Map.copyOf(copy);
    }

    public Optional<TagPreset> get(String tagName) {
        if (tagName == null || tagName.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(presets.get(tagName));
    }

    public int size() {
        return presets.size();
    }

    public Map<String, TagPreset> all() {
        return presets;
    }

    /**
     * Expands {@code element} through registered presets until a built-in component is reached,
     * no matching preset exists, or a cycle / depth cap is hit. Built-in components always win.
     */
    public TagNode.Element expand(TagNode.Element element, Predicate<String> isBuiltin) {
        if (element == null || presets.isEmpty()) {
            return element;
        }
        TagNode.Element current = element;
        Set<String> visited = null;
        for (int depth = 0; depth < MAX_CHAIN_DEPTH; depth++) {
            String name = current.name();
            if (isBuiltin != null && isBuiltin.test(name)) {
                return current;
            }
            TagPreset preset = presets.get(name);
            if (preset == null) {
                return current;
            }
            if (visited == null) {
                visited = new HashSet<>();
            }
            if (!visited.add(name)) {
                return current;
            }
            current = preset.applyTo(current);
        }
        return current;
    }

    public TagPresetRegistry withOverrides(Map<String, TagPreset> overrides) {
        if (overrides == null || overrides.isEmpty()) {
            return this;
        }
        Map<String, TagPreset> merged = new LinkedHashMap<>(this.presets);
        merged.putAll(overrides);
        return new TagPresetRegistry(merged);
    }
}
