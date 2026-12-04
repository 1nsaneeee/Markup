package io.github._1nsaneeee.mcmc.document.ir;

import java.util.List;

/**
 * Minimal, indivisible inline-level atomic primitives.
 * Higher-level tags (<Token>, <Stat>, <Span>, <Link>, <Tooltip>) lower into compositions of
 * Group, Icon, TextSpan, Item, InlineImage, and ExternalInline.
 */
public sealed interface InlineNode permits
        InlineNode.TextSpan,
        InlineNode.SoftBreak,
        InlineNode.HardBreak,
        InlineNode.Item,
        InlineNode.Icon,
        InlineNode.InlineImage,
        InlineNode.ExternalInline,
        InlineNode.Group {

    record TextSpan(
            String text,
            TextStyle style,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
        public TextSpan(String text, TextStyle style) {
            this(text, style, null, null);
        }
    }

    record SoftBreak() implements InlineNode {
        public static final SoftBreak INSTANCE = new SoftBreak();
    }

    record HardBreak() implements InlineNode {
        public static final HardBreak INSTANCE = new HardBreak();
    }

    /**
     * Pure ItemStack visual primitive (no implicit frame, tooltip, or recipe binding).
     */
    record Item(
            String itemId,
            int count,
            boolean slotFrame,
            float scale,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
    }

    /**
     * Atomic 3-in-1 inline icon primitive ("icon:<builtin>", "item:<id>", or "<ns>:<texture>",
     * or "theme:<styleKey>" to pull icon dynamically from the active Theme).
     */
    record Icon(
            String iconSpec,
            int size,
            String colorRef,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
    }

    /**
     * Inline local resource-pack image primitive.
     */
    record InlineImage(
            String textureId,
            int width,
            int height,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
    }

    /**
     * Inline extensible native canvas primitive (e.g. providerId="recipe").
     */
    record ExternalInline(
            String providerId,
            String targetId,
            float scale,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
    }

    /**
     * Orthogonal inline grouping primitive attaching optional semantic theme style + hover/click
     * to any sequence of child primitives.
     */
    record Group(
            List<InlineNode> children,
            String tokenStyleKey,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
        public Group {
            children = List.copyOf(children);
        }

        public Group(List<InlineNode> children, HoverAttachment hover, ClickAttachment click) {
            this(children, null, hover, click);
        }
    }
}
