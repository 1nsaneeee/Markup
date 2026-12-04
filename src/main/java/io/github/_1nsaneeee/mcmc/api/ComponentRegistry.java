package io.github._1nsaneeee.mcmc.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registry of block and inline component tag factories.
 * Core and optional integrations register capabilities here at startup.
 */
public final class ComponentRegistry {
    private final Map<String, BlockTagFactory> blockFactories = new LinkedHashMap<>();
    private final Map<String, InlineTagFactory> inlineFactories = new LinkedHashMap<>();

    public void registerBlock(String tagName, BlockTagFactory factory) {
        blockFactories.put(tagName, factory);
    }

    public void registerInline(String tagName, InlineTagFactory factory) {
        inlineFactories.put(tagName, factory);
    }

    public Optional<BlockTagFactory> getBlockFactory(String tagName) {
        return Optional.ofNullable(blockFactories.get(tagName));
    }

    public Optional<InlineTagFactory> getInlineFactory(String tagName) {
        return Optional.ofNullable(inlineFactories.get(tagName));
    }

    public Map<String, BlockTagFactory> blockFactories() {
        return Collections.unmodifiableMap(blockFactories);
    }

    public Map<String, InlineTagFactory> inlineFactories() {
        return Collections.unmodifiableMap(inlineFactories);
    }
}
