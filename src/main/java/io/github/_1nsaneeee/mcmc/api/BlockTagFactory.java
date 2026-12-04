package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;

import java.util.Optional;

/**
 * Factory for block-level XML-style component tags.
 * Returning Optional.empty() signals unavailability/invalid attributes and triggers the Fallback/ignore contract.
 */
@FunctionalInterface
public interface BlockTagFactory {
    Optional<BlockNode> create(TagNode.Element element, CompileContext context);
}
