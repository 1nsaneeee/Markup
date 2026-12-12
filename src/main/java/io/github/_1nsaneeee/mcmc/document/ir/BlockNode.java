package io.github._1nsaneeee.mcmc.document.ir;

import java.util.List;

/**
 * Indivisible block-level layout primitives.
 * The entire document system lowers into 4 layout primitives (Box, Flex, Grid, Flow)
 * plus External (native third-party canvas) and Empty (zero-space sentinel).
 */
public sealed interface BlockNode permits
        BlockNode.Box,
        BlockNode.Flex,
        BlockNode.Grid,
        BlockNode.Flow,
        BlockNode.External,
        BlockNode.Empty {

    /**
     * Atomic styled container (background, border, left accent, padding, optional hover/click).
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
     * Unified 1D layout primitive (Axis.HORIZONTAL == Row, Axis.VERTICAL == Column).
     * Supports fixed-width slots (e.g. list marker, copy button) alongside flexible remaining space.
     */
    record Flex(
            Axis axis,
            int gap,
            List<FlexChild> children,
            boolean alignFirstLineBaseline,
            RowOptions rowOptions,
            Sizing sizing
    ) implements BlockNode {
        public enum Align { START, CENTER, END }
        public enum Justify { START, CENTER, END, SPACE_BETWEEN }
        public record RowOptions(Align align, Justify justify, boolean wrap) {}
        public record Sizing(int grow, int minWidth, int maxWidth) {}

        public Flex(Axis axis, int gap, List<FlexChild> children, boolean alignFirstLineBaseline) {
            this(axis, gap, children, alignFirstLineBaseline, null, null);
        }

        public enum Axis {
            HORIZONTAL,
            VERTICAL
        }

        public record FlexChild(BlockNode node, int fixedWidth) {
            public static final int FIT_CONTENT = -1;

            public FlexChild(BlockNode node) {
                this(node, 0);
            }
        }

        public Flex {
            axis = axis == null ? Axis.VERTICAL : axis;
            children = List.copyOf(children);
        }

        public static Flex row(int gap, List<BlockNode> nodes) {
            return new Flex(Axis.HORIZONTAL, gap, nodes.stream().map(FlexChild::new).toList(), false);
        }

        public static Flex column(int gap, List<BlockNode> nodes) {
            return new Flex(Axis.VERTICAL, gap, nodes.stream().map(FlexChild::new).toList(), false);
        }
    }

    /**
     * Unified 2D grid layout primitive (powers both <Grid> and lowered Markdown tables).
     */
    record Grid(
            int cols,
            int gap,
            boolean drawTableLines,
            int headerRowCount,
            List<BlockNode> children
    ) implements BlockNode {
        public Grid {
            cols = Math.max(1, cols);
            children = List.copyOf(children);
        }

        public static Grid simple(int cols, int gap, List<BlockNode> children) {
            return new Grid(cols, gap, false, 0, children);
        }
    }

    /**
     * Atomic inline-wrapping flow (Paragraph, Heading, Code lines, Graphic blocks, etc.).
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
     * Extensible native canvas primitive (e.g. providerId="recipe", future "ponder", "model").
     */
    record External(
            String providerId,
            String targetId,
            float scale,
            HoverAttachment hover,
            ClickAttachment click,
            List<BlockNode> fallback
    ) implements BlockNode {
        public External {
            fallback = List.copyOf(fallback);
        }

        public External(String providerId, String targetId, float scale, HoverAttachment hover, ClickAttachment click) {
            this(providerId, targetId, scale, hover, click, List.of());
        }
    }

    /**
     * Sentinel node for ignored unknown/invalid tags without Fallback; takes zero layout space.
     */
    record Empty() implements BlockNode {
        public static final Empty INSTANCE = new Empty();
    }
}
