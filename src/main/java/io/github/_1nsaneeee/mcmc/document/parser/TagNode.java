package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;

import java.util.List;
import java.util.Map;

/**
 * AST node produced by ControlledTagParser for XML-style component tags.
 */
public sealed interface TagNode permits TagNode.Element, TagNode.Text {
    SourceSpan span();

    record Element(
            String name,
            Map<String, String> attributes,
            List<TagNode> children,
            String rawInnerText,
            boolean selfClosing,
            SourceSpan span
    ) implements TagNode {
        public Element {
            attributes = Map.copyOf(attributes);
            children = List.copyOf(children);
        }

        public String attr(String key) {
            return attributes.get(key);
        }

        public String attrOrDefault(String key, String defaultValue) {
            return attributes.getOrDefault(key, defaultValue);
        }

        public Element findDirectChild(String tagName) {
            for (TagNode child : children) {
                if (child instanceof Element el && el.name().equals(tagName)) {
                    return el;
                }
            }
            return null;
        }
    }

    record Text(String content, SourceSpan span) implements TagNode {
    }
}
