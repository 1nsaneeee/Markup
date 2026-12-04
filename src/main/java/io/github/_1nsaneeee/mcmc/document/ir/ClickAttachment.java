package io.github._1nsaneeee.mcmc.document.ir;

/**
 * Orthogonal click interaction attachment for inline/block carriers (links, clipboard copy, future JEI actions).
 */
public sealed interface ClickAttachment permits ClickAttachment.DocumentLink, ClickAttachment.CopyText {
    record DocumentLink(String target) implements ClickAttachment {
    }

    record CopyText(String text) implements ClickAttachment {
    }
}
