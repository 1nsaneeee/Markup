package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;

import java.util.Optional;

/**
 * Factory for inline-level XML-style component tags.
 * Returning Optional.empty() signals unavailability/invalid attributes and triggers the Fallback/ignore contract.
 */
@FunctionalInterface
public interface InlineTagFactory {
    Optional<InlineNode> create(TagNode.Element element, TextStyle inheritedStyle, CompileContext context);
}
