package io.github._1nsaneeee.mcmc.document.ir;

import java.util.List;

/**
 * Block-level IR nodes.
 */
public sealed interface BlockNode permits
        BlockNode.Heading,
        BlockNode.Paragraph,
        BlockNode.ListBlock,
        BlockNode.BlockQuote,
        BlockNode.CodeBlock,
        BlockNode.ThematicBreak,
        BlockNode.Table,
        BlockNode.Callout,
        BlockNode.RecipeBlock,
        BlockNode.RowBlock,
        BlockNode.ColumnBlock,
        BlockNode.GridBlock,
        BlockNode.ImageBlock,
        BlockNode.Empty {

    record Heading(int level, List<InlineNode> children) implements BlockNode {
        public Heading {
            children = List.copyOf(children);
        }
    }

    record Paragraph(List<InlineNode> children) implements BlockNode {
        public Paragraph {
            children = List.copyOf(children);
        }
    }

    record ListBlock(boolean ordered, int startNumber, List<List<BlockNode>> items) implements BlockNode {
        public ListBlock {
            items = items.stream().map(List::copyOf).toList();
        }
    }

    record BlockQuote(List<BlockNode> children) implements BlockNode {
        public BlockQuote {
            children = List.copyOf(children);
        }
    }

    record CodeBlock(String info, String literal) implements BlockNode {
    }

    record ThematicBreak() implements BlockNode {
        public static final ThematicBreak INSTANCE = new ThematicBreak();
    }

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

    record Callout(String type, List<BlockNode> children) implements BlockNode {
        public Callout {
            children = List.copyOf(children);
        }
    }

    /**
     * Block-embedded recipe view with explicit scale and optional hover attachment.
     */
    record RecipeBlock(String recipeId, float scale, HoverAttachment hover) implements BlockNode {
    }

    /**
     * Horizontal multi-column layout container.
     */
    record RowBlock(int gap, List<BlockNode> children) implements BlockNode {
        public RowBlock {
            children = List.copyOf(children);
        }
    }

    /**
     * Vertical grouping layout container.
     */
    record ColumnBlock(int gap, List<BlockNode> children) implements BlockNode {
        public ColumnBlock {
            children = List.copyOf(children);
        }
    }

    /**
     * Fixed-column grid layout container.
     */
    record GridBlock(int cols, int gap, List<BlockNode> children) implements BlockNode {
        public GridBlock {
            children = List.copyOf(children);
        }
    }

    /**
     * Local resource-pack texture image block (external URLs disallowed).
     */
    record ImageBlock(String textureId, int width, int height, HoverAttachment hover) implements BlockNode {
    }

    /**
     * Sentinel node for ignored unknown/invalid tags without Fallback; takes zero layout space.
     */
    record Empty() implements BlockNode {
        public static final Empty INSTANCE = new Empty();
    }
}
