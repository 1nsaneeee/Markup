package io.github._1nsaneeee.mcmc.document.ir;

import java.util.List;

/**
 * Indivisible inline-level leaf & grouping primitives:
 * Leaves: TextSpan, Item, Graphic (unified icon/texture), External (native inline canvas).
 * Control: Group (style/hover/click), SoftBreak, HardBreak.
 */
public sealed interface InlineNode permits
        InlineNode.TextSpan,
        InlineNode.Item,
        InlineNode.Graphic,
        InlineNode.External,
        InlineNode.Group,
        InlineNode.SoftBreak,
        InlineNode.HardBreak {

    record TextSpan(
            String text,
            TextStyle style,
            String colorRef,
            String bgColorRef,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
        public TextSpan(String text, TextStyle style) {
            this(text, style, null, null, null, null);
        }

        public TextSpan(String text, TextStyle style, HoverAttachment hover, ClickAttachment click) {
            this(text, style, null, null, hover, click);
        }

        public TextSpan(String text, TextStyle style, String colorRef, HoverAttachment hover, ClickAttachment click) {
            this(text, style, colorRef, null, hover, click);
        }
    }

    /**
     * Pure ItemStack visual leaf (no implicit frame, tooltip, or recipe binding).
     */
    record Item(
            String itemId,
            int count,
            boolean slotFrame,
            float scale,
            String componentsSpec,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
        /** Resolved from the host stack at draw time, never via the item registry. */
        public static final String SELF = "@self";

        public Item(String itemId, int count, boolean slotFrame, float scale, HoverAttachment hover, ClickAttachment click) {
            this(itemId, count, slotFrame, scale, null, hover, click);
        }
    }

    /**
     * Unified visual graphic leaf: supports "icon:<builtin>", "item:<id>", "theme:<styleKey>",
     * or local resource-pack texture "<ns>:<path>". Replaces separate Icon/ImageBlock/InlineImage nodes.
     */
    record Graphic(
            String sourceSpec,
            int width,
            int height,
            String tintColorRef,
            HoverAttachment hover,
            ClickAttachment click
    ) implements InlineNode {
    }

    /**
     * Inline extensible native canvas leaf (e.g. providerId="recipe").
     */
    record External(
            String providerId,
            String targetId,
            float scale,
            HoverAttachment hover,
            ClickAttachment click,
            List<InlineNode> fallback
    ) implements InlineNode {
        public External {
            fallback = List.copyOf(fallback);
        }

        public External(String providerId, String targetId, float scale, HoverAttachment hover, ClickAttachment click) {
            this(providerId, targetId, scale, hover, click, List.of());
        }
    }

    /**
     * Orthogonal inline grouping primitive attaching optional theme style + hover/click.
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

    record SoftBreak() implements InlineNode {
        public static final SoftBreak INSTANCE = new SoftBreak();
    }

    record HardBreak() implements InlineNode {
        public static final HardBreak INSTANCE = new HardBreak();
    }
}
