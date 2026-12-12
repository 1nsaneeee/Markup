package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;

import java.util.Collections;
import java.util.LinkedHashMap;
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
            SourceSpan span,
            int bodyStartLine,
            int startOffset,
            int bodyOffset,
            int endOffset
    ) implements TagNode {
        public Element(String name, Map<String, String> attributes, List<TagNode> children,
                       String rawInnerText, boolean selfClosing, SourceSpan span) {
            this(name, attributes, children, rawInnerText, selfClosing, span, span.startLine(), -1, -1, -1);
        }

        public Element {
            attributes = Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
            children = List.copyOf(children);
        }

        public String attr(String key) {
            return attributes.get(key);
        }

        public String attrOrDefault(String key, String defaultValue) {
            return attributes.getOrDefault(key, defaultValue);
        }

        public Element withNameAndAttributes(String newName, Map<String, String> newAttributes) {
            return new Element(newName, newAttributes, children, rawInnerText, selfClosing,
                    span, bodyStartLine, startOffset, bodyOffset, endOffset);
        }

        public Element findDirectChild(String tagName) {
            for (TagNode child : children) {
                if (child instanceof Element el && el.name().equals(tagName)) {
                    return el;
                }
            }
            return null;
        }

        String bodyWithoutFallback() {
            return bodyWithout("Fallback");
        }

        String bodyWithout(String... excluded) {
            List<String> names = List.of(excluded);
            if (bodyOffset < 0) {
                return names.stream().noneMatch(name -> findDirectChild(name) != null) ? rawInnerText : null;
            }
            StringBuilder text = new StringBuilder(rawInnerText);
            for (TagNode child : children) {
                if (child instanceof Element el && names.contains(el.name())) {
                    int start = el.startOffset() - bodyOffset;
                    int end = el.endOffset() - bodyOffset;
                    if (start >= 0 && end <= text.length()) {
                        for (int i = start; i < end; i++) {
                            if (text.charAt(i) != '\n') {
                                text.setCharAt(i, ' ');
                            }
                        }
                    }
                }
            }
            return text.toString();
        }
    }

    record Text(String content, SourceSpan span) implements TagNode {
    }
}
