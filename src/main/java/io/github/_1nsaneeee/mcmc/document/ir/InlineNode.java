package io.github._1nsaneeee.mcmc.document.ir;

import java.util.List;

/**
 * Inline IR nodes inside paragraphs, headings, table cells, or tooltip triggers.
 */
public sealed interface InlineNode permits
        InlineNode.TextSpan,
        InlineNode.SoftBreak,
        InlineNode.HardBreak,
        InlineNode.Item,
        InlineNode.InlineRecipe,
        InlineNode.SemanticSpan,
        InlineNode.StatBadge,
        InlineNode.InlineImage,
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
     * Pure ItemStack visual carrier.
     * By default renders without slot frame and without any implicit tooltip or recipe binding.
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
     * Inline-embedded Recipe visual carrier with configurable scale.
     */
    record InlineRecipe(
            String recipeId,
            float scale,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
    }

    /**
     * Inline semantic token span whose visual styling is resolved from the active Theme.
     */
    record SemanticSpan(
            String tokenId,
            String styleName,
            List<InlineNode> children,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
        public SemanticSpan {
            children = List.copyOf(children);
        }
    }

    /**
     * Semantic numeric/value stat combining icon, value, unit, and theme-driven color.
     * By default omits label text inline (showing it in hover tooltip) unless showLabel is true.
     */
    record StatBadge(
            String tokenId,
            String styleName,
            String value,
            String unit,
            String label,
            boolean showLabel,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
    }

    /**
     * Inline local resource-pack image/icon.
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
     * Orthogonal wrapper that attaches hover/click behavior to an arbitrary sequence of inline children.
     */
    record Group(
            List<InlineNode> children,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
        public Group {
            children = List.copyOf(children);
        }
    }
}
