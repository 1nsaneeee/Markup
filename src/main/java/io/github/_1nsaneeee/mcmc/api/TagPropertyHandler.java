package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.document.ir.NodeAttachments;
import io.github._1nsaneeee.mcmc.document.parser.TagNode;

/**
 * Orthogonal extension point allowing Core or third-party mods to attach behaviors
 * (hover tooltips, click actions, etc.) to ANY tag via custom attributes without creating new tag types.
 */
@FunctionalInterface
public interface TagPropertyHandler {
    NodeAttachments apply(
            TagNode.Element element,
            String attrValue,
            NodeAttachments current,
            CompileContext context
    );
}
