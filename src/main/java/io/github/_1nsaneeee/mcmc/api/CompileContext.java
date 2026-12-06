package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.NodeAttachments;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;
import io.github._1nsaneeee.mcmc.semantic.SemanticToken;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Context passed to TagFactories and TagPropertyHandlers during document compilation.
 */
public interface CompileContext {
    String documentNamespace();

    void report(Diagnostic diagnostic);

    List<BlockNode> parseBlocks(String markdownFragment, int baseLine);

    List<InlineNode> parseInlines(String markdownFragment, int baseLine, TextStyle baseStyle);

    List<InlineNode> compileTagChildrenAsInlines(List<TagNode> children, TextStyle baseStyle);

    List<BlockNode> compileTagChildrenAsBlocks(List<TagNode> children);

    boolean isKnownItemId(String itemId);

    boolean isValidResourceId(String resourceId);

    Optional<TypedValue> resolveTypedAttr(String rawAttr, SourceSpan span);

    default Optional<TypedValue> lookupVariable(String name) {
        return Optional.empty();
    }

    default List<BlockNode> expandTemplate(String templateRef, Map<String, String> rawParams, SourceSpan span) {
        return List.of();
    }

    String resolveStringAttr(String rawAttr, SourceSpan span);

    Optional<SemanticToken> resolveSemanticToken(String tokenId);

    default Locale locale() {
        return Locale.ROOT;
    }

    default String translate(String key) {
        return key;
    }

    NodeAttachments resolveProperties(TagNode.Element element);
}
