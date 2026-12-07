package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.document.ir.NodeAttachments;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of block/inline component tag factories and orthogonal TagPropertyHandlers.
 * Core and optional integrations register capabilities here at startup.
 */
public final class ComponentRegistry {
    /** XML attribute defaults are lexical values. defaultFrom describes a context-dependent default. */
    public record Attribute(String name, String type, String defaultValue, String defaultFrom, List<String> choices) {
        public Attribute {
            Objects.requireNonNull(name);
            Objects.requireNonNull(type);
            choices = choices == null ? null : List.copyOf(choices);
        }

        public static Attribute attr(String name, String type) {
            return attr(name, type, null);
        }

        public static Attribute attr(String name, String type, String defaultValue) {
            return new Attribute(name, type, defaultValue, null, null);
        }

        public static Attribute derived(String name, String type, String defaultFrom) {
            return new Attribute(name, type, null, defaultFrom, null);
        }

        public static Attribute oneOf(String name, String defaultValue, String... choices) {
            return new Attribute(name, "enum", defaultValue, null, List.of(choices));
        }
    }

    public record ComponentSpec(String scope, String name, String bodyKind, List<Attribute> attributes) {
        public ComponentSpec {
            bodyKind = bodyKind == null ? "none" : bodyKind;
            attributes = List.copyOf(attributes);
        }
    }

    private final List<ComponentSpec> specs = new ArrayList<>();
    private final Map<String, BlockTagFactory> blockFactories = new LinkedHashMap<>();
    private final Map<String, InlineTagFactory> inlineFactories = new LinkedHashMap<>();
    private final Map<String, TagPropertyHandler> propertyHandlers = new LinkedHashMap<>();

    public void registerBlock(String tagName, BlockTagFactory factory) {
        registerBlock(tagName, "blocks", factory, new Attribute[0]);
    }

    public void registerBlock(String tagName, BlockTagFactory factory, Attribute... attributes) {
        registerBlock(tagName, "blocks", factory, attributes);
    }

    public void registerBlock(String tagName, String bodyKind, BlockTagFactory factory, Attribute... attributes) {
        register(blockFactories, "block", tagName, bodyKind, factory, attributes);
    }

    public void registerInline(String tagName, InlineTagFactory factory) {
        registerInline(tagName, "inlines", factory, new Attribute[0]);
    }

    public void registerInline(String tagName, InlineTagFactory factory, Attribute... attributes) {
        registerInline(tagName, "inlines", factory, attributes);
    }

    public void registerInline(String tagName, String bodyKind, InlineTagFactory factory, Attribute... attributes) {
        register(inlineFactories, "inline", tagName, bodyKind, factory, attributes);
    }

    public void registerProperty(String attributeName, TagPropertyHandler handler) {
        registerProperty(attributeName, handler, "string");
    }

    public void registerProperty(String attributeName, TagPropertyHandler handler, String valueType) {
        register(propertyHandlers, "property", attributeName, "none", handler, Attribute.attr(attributeName, valueType));
    }

    private <T> void register(Map<String, T> entries, String scope, String name, String bodyKind, T handler, Attribute... attributes) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(handler, "handler");
        var spec = new ComponentSpec(scope, name, bodyKind, List.of(attributes));
        if (entries.putIfAbsent(name, handler) != null) {
            throw new IllegalArgumentException("Markup handler already registered: " + name);
        }
        specs.add(spec);
    }

    public List<ComponentSpec> componentSpecs() {
        return List.copyOf(specs);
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
