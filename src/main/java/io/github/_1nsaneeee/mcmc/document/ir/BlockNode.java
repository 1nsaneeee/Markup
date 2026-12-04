package io.github._1nsaneeee.mcmc.document.ir;

import java.util.List;

/**
 * Minimal, indivisible block-level atomic primitives.
 * All higher-level constructs (Callout, BlockQuote, ThematicBreak, Heading, Paragraph, Recipe)
 * compile down to compositions of these primitives.
 */
public sealed interface BlockNode permits
        BlockNode.Box,
        BlockNode.Flow,
        BlockNode.Row,
        BlockNode.Column,
        BlockNode.Grid,
        BlockNode.ListStack,
        BlockNode.Table,
        BlockNode.CodeBlock,
        BlockNode.ImageBlock,
        BlockNode.ExternalBlock,
        BlockNode.Empty {

    /**
     * Atomic styled container (background, border, left accent, padding, optional hover/click).
     * Used directly via <Box> and as the lowered form of <Callout>, BlockQuote, dividers, etc.
     */
    record Box(
            BoxStyle style,
            List<BlockNode> children,
            HoverAttachment hover,
            ClickAttachment click
    ) implements BlockNode {
        public Box {
            style = style == null ? BoxStyle.PLAIN : style;
            children = List.copyOf(children);
        }

        public Box(BoxStyle style, List<BlockNode> children) {
            this(style, children, null, null);
        }
    }

    /**
     * Atomic inline-wrapping text/object flow (Paragraph, Heading, etc.).
     */
    record Flow(
            List<InlineNode> children,
            String defaultColorRef,
            float scale,
            boolean bottomDivider,
            boolean isSectionHeader
    ) implements BlockNode {
        public Flow {
            children = List.copyOf(children);
            defaultColorRef = defaultColorRef == null ? "text" : defaultColorRef;
        }

        public static Flow paragraph(List<InlineNode> children) {
            return new Flow(children, "text", 1.0f, false, false);
        }

        public static Flow heading(int level, List<InlineNode> children) {
            String colorRef = level <= 2 ? "heading" : "text";
            return new Flow(children, colorRef, 1.0f, level == 1, true);
        }
    }

    /**
     * Horizontal multi-column layout primitive.
     */
    record Row(int gap, List<BlockNode> children) implements BlockNode {
        public Row {
            children = List.copyOf(children);
        }
    }

    /**
     * Vertical grouping layout primitive.
     */
    record Column(int gap, List<BlockNode> children) implements BlockNode {
        public Column {
            children = List.copyOf(children);
        }
    }

    /**
     * Fixed-column grid layout primitive.
     */
    record Grid(int cols, int gap, List<BlockNode> children) implements BlockNode {
        public Grid {
            children = List.copyOf(children);
        }
    }

    /**
     * Ordered or unordered list with first-line optical marker alignment.
     */
    record ListStack(boolean ordered, int startNumber, List<List<BlockNode>> items) implements BlockNode {
        public ListStack {
            items = items.stream().map(List::copyOf).toList();
        }
    }

    /**
     * Adaptive multi-column table layout primitive.
     */
    record Table(List<List<List<InlineNode>>> headerRows, List<List<List<InlineNode>>> bodyRows) implements BlockNode {
        public Table {
            headerRows = copyRows(headerRows);
            bodyRows = copyRows(bodyRows);
        }

        private static List<List<List<InlineNode>>> copyRows(List<List<List<InlineNode>>> rows) {
            return rows.stream()
                    .map(row -> row.stream().map(List::copyOf).toList())
                    .toList();
        }
    }

    /**
     * Syntax-highlighted code block primitive with built-in copy header.
     */
    record CodeBlock(String info, String literal) implements BlockNode {
    }

    /**
     * Local resource-pack texture image primitive (external URLs disallowed).
     */
    record ImageBlock(String textureId, int width, int height, HoverAttachment hover, ClickAttachment click) implements BlockNode {
    }

    /**
     * Extensible native canvas primitive (e.g. providerId="recipe", future "ponder", "model").
     * Keeps the layout engine completely decoupled from specific game systems.
     */
    record ExternalBlock(
            String providerId,
            String targetId,
            float scale,
            HoverAttachment hover,
            ClickAttachment click
    ) implements BlockNode {
    }

    /**
     * Sentinel node for ignored unknown/invalid tags without Fallback; takes zero layout space.
     */
    record Empty() implements BlockNode {
        public static final Empty INSTANCE = new Empty();
    }
}
