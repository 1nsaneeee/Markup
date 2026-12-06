package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.document.ir.NodeAttachments;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of block/inline component tag factories and orthogonal TagPropertyHandlers.
 * Core and optional integrations register capabilities here at startup.
 */
public final class ComponentRegistry {
    private final Map<String, BlockTagFactory> blockFactories = new LinkedHashMap<>();
    private final Map<String, InlineTagFactory> inlineFactories = new LinkedHashMap<>();
    private final Map<String, TagPropertyHandler> propertyHandlers = new LinkedHashMap<>();

    public void registerBlock(String tagName, BlockTagFactory factory) {
        register(blockFactories, tagName, factory);
    }

    public void registerInline(String tagName, InlineTagFactory factory) {
        register(inlineFactories, tagName, factory);
    }

    public void registerProperty(String attributeName, TagPropertyHandler handler) {
        register(propertyHandlers, attributeName, handler);
    }

    private static <T> void register(Map<String, T> entries, String name, T handler) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(handler, "handler");
        if (entries.putIfAbsent(name, handler) != null) {
            throw new IllegalArgumentException("MCMC handler already registered: " + name);
        }
    }

    public Optional<BlockTagFactory> getBlockFactory(String tagName) {
        return Optional.ofNullable(blockFactories.get(tagName));
    }

    public Optional<InlineTagFactory> getInlineFactory(String tagName) {
        return Optional.ofNullable(inlineFactories.get(tagName));
    }

    public NodeAttachments resolveProperties(TagNode.Element element, CompileContext context) {
        NodeAttachments acc = NodeAttachments.NONE;
        for (Map.Entry<String, String> entry : element.attributes().entrySet()) {
            TagPropertyHandler handler = propertyHandlers.get(entry.getKey());
            if (handler != null) {
                acc = handler.apply(element, entry.getValue(), acc, context);
            }
        }
        return acc;
    }

    public Map<String, BlockTagFactory> blockFactories() {
        return Collections.unmodifiableMap(blockFactories);
    }

    public Map<String, InlineTagFactory> inlineFactories() {
        return Collections.unmodifiableMap(inlineFactories);
    }

    public Map<String, TagPropertyHandler> propertyHandlers() {
        return Collections.unmodifiableMap(propertyHandlers);
    }
}
