package io.github._1nsaneeee.mcmc.document.layout;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.BoxStyle;
import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import io.github._1nsaneeee.mcmc.render.McmcImageManager;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.network.chat.Component;

import java.util.function.ObjIntConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Pure atomic layout engine (Measure -> Arrange) powered exclusively by 4 layout primitives
 * (Box, Flex, Grid, Flow) and 4 leaf primitives (TextSpan, Item, Graphic, External).
 * Zero knowledge of higher-level constructs (Callout, CodeBlock, List, Table, Stat, Token).
 */
public final class DocumentLayoutEngine {
    private static final int BASE_LINE_HEIGHT = 11;
    private static final int BASE_ITEM_SIZE = 16;
    private static final Pattern GRAPHEME = Pattern.compile("\\X");

    private DocumentLayoutEngine() {
    }

    public static RenderTree layout(Document document, int maxWidth, TextRenderBackend textBackend, DocumentTheme theme) {
        return layoutBlocks(document.blocks(), maxWidth, textBackend, theme);
    }

    public static RenderTree layoutBlocks(List<BlockNode> blocks, int maxWidth, TextRenderBackend textBackend, DocumentTheme theme) {
        return layoutBlocks(blocks, maxWidth, textBackend, theme, null);
    }

    public static RenderTree layoutBlocks(List<BlockNode> blocks, int maxWidth, TextRenderBackend textBackend,
                                          DocumentTheme theme, ObjIntConsumer<BlockNode> onBlock) {
        int safeWidth = Math.max(1, maxWidth);
        List<RenderTree.DrawOp> ops = new ArrayList<>();
        List<RenderTree.HitRegion> hits = new ArrayList<>();
        int cursorY = layoutBlockList(blocks, 0, 0, safeWidth, textBackend, theme, ops, hits, onBlock);
        return new RenderTree(safeWidth, Math.max(0, cursorY), ops, hits);
    }

    private static int layoutBlockList(
            List<BlockNode> blocks,
            int originX,
            int startY,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits,
            ObjIntConsumer<BlockNode> onBlock
    ) {
        int y = startY;
        boolean first = true;
        for (BlockNode block : blocks) {
            if (block instanceof BlockNode.Empty) {
                continue;
            }
            int start = y;
            if (!first) {
                boolean section = block instanceof BlockNode.Flow f && f.isSectionHeader();
                start += section ? theme.sectionSpacing() : theme.paragraphSpacing();
            }
            int next = layoutBlock(block, originX, start, maxWidth, font, theme, ops, hits);
            if (next > start) {
                if (onBlock != null) onBlock.accept(block, start);
                y = next;
                first = false;
            }
        }
        return y;
    }

    private static int layoutBlock(
            BlockNode block,
            int x,
            int y,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        if (block instanceof BlockNode.Box box) {
            return layoutBox(box, x, y, maxWidth, font, theme, ops, hits);
        }
        if (block instanceof BlockNode.Flex flex) {
            return layoutFlex(flex, x, y, maxWidth, font, theme, ops, hits);
        }
        if (block instanceof BlockNode.Grid grid) {
            return layoutGrid(grid, x, y, maxWidth, font, theme, ops, hits);
        }
        if (block instanceof BlockNode.Flow flow) {
            return layoutFlowBlock(flow, x, y, maxWidth, font, theme, ops, hits);
        }
        if (block instanceof BlockNode.External ext) {
            var prepared = ExternalContent.prepare(ext.providerId(), ext.targetId(), ext.scale(), maxWidth);
            if (prepared.isEmpty()) {
                if (isBareRecipe(ext.providerId(), ext.fallback())) {
                    var marker = new InlineNode.TextSpan(unavailableRecipe(ext.targetId()), TextStyle.PLAIN, ext.hover(), ext.click());
                    return layoutFlowBlock(BlockNode.Flow.paragraph(List.of(marker)), x, y, maxWidth, font, theme, ops, hits);
                }
                return layoutBlockList(ext.fallback(), x, y, maxWidth, font, theme, ops, hits, null);
            }
            ExternalContent content = prepared.get();
            ops.add(new RenderTree.DrawOp.ExternalDraw(x, y, content));
            if (ext.hover() != null || ext.click() != null) {
                hits.add(new RenderTree.HitRegion(x, y, content.width(), content.height(), ext.hover(), ext.click()));
            }
            return y + content.height();
        }
        return y;
    }

    private static boolean isBareRecipe(String providerId, List<?> fallback) {
        return fallback.isEmpty() && "recipe".equals(providerId);
    }

    private static String unavailableRecipe(String recipeId) {
        return Component.translatableWithFallback("markup.recipe.unavailable", "Recipe unavailable: %s", recipeId).getString();
    }

    private static int layoutBox(
            BlockNode.Box box,
            int x,
            int y,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        BoxStyle s = box.style();
        int leftPadding = Math.min(s.padLeft(), Math.max(0, maxWidth - 1));
        int innerX = x + leftPadding;
        int innerY = y + s.padTop();
        int innerW = Math.max(1, maxWidth - leftPadding - s.padRight());
        List<RenderTree.DrawOp> innerOps = new ArrayList<>();
        int firstChildHit = hits.size();
        int endY = box.children().isEmpty()
                ? innerY
                : layoutBlockList(box.children(), innerX, innerY, innerW, font, theme, innerOps, hits, null);
        int boxH = Math.max(s.minHeight(), (endY - y) + s.padBottom());

        Integer bg = theme.resolveColorRef(s.bgColorRef());
        if (bg != null) {
            ops.add(new RenderTree.DrawOp.Rect(x, y, maxWidth, boxH, bg));
        }
        if (s.leftAccentWidth() > 0) {
            Integer accent = theme.resolveColorRef(s.leftAccentColorRef());
            if (accent != null) {
                ops.add(new RenderTree.DrawOp.Rect(x, y, Math.min(s.leftAccentWidth(), maxWidth), boxH, accent));
            }
        }
        Integer border = theme.resolveColorRef(s.borderColorRef());
        if (border != null) {
            ops.add(new RenderTree.DrawOp.Outline(x, y, maxWidth, boxH, border));
        }
        ops.addAll(innerOps);
        if (box.hover() != null || box.click() != null) {
            hits.add(firstChildHit, new RenderTree.HitRegion(x, y, maxWidth, boxH, box.hover(), box.click()));
        }
        return y + boxH;
    }

    private static int layoutFlex(
            BlockNode.Flex flex,
            int x,
            int y,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        List<BlockNode.Flex.FlexChild> children = flex.children();
        if (children.isEmpty()) {
            return y;
        }
        if (flex.axis() == BlockNode.Flex.Axis.VERTICAL) {
            int curY = y;
            boolean first = true;
            for (BlockNode.Flex.FlexChild child : children) {
                if (child.node() instanceof BlockNode.Empty) {
                    continue;
                }
                if (!first) {
                    curY += flex.gap();
                }
                first = false;
                curY = layoutBlock(child.node(), x, curY, maxWidth, font, theme, ops, hits);
            }
            return curY;
        }

        if (flex.rowOptions() != null || children.stream().anyMatch(c -> sizing(c.node()) != null)) {
            return layoutRow(flex, x, y, maxWidth, font, theme, ops, hits);
        }

        // HORIZONTAL axis: compute shared widths across both normal rows and baseline-aligned rows
        int totalGaps = flex.gap() * Math.max(0, children.size() - 1);
        int[] resolvedFixed = new int[children.size()];
        boolean hasFitContent = false;
        int fixedTotal = 0;
        int minIntrinsicTotal = 0;
        int flexCount = 0;
        for (int i = 0; i < children.size(); i++) {
            BlockNode.Flex.FlexChild child = children.get(i);
            int minW = estimateMinBlockWidth(child.node());
            if (child.fixedWidth() == BlockNode.Flex.FlexChild.FIT_CONTENT) {
                hasFitContent = true;
                int fitW = Math.min(measureFitContentWidth(child.node(), font, theme), Math.max(12, maxWidth - totalGaps - 16));
                resolvedFixed[i] = Math.max(1, fitW);
                fixedTotal += resolvedFixed[i];
                minIntrinsicTotal += Math.max(resolvedFixed[i], minW);
            } else if (child.fixedWidth() > 0) {
                resolvedFixed[i] = child.fixedWidth();
                fixedTotal += child.fixedWidth();
                minIntrinsicTotal += Math.max(child.fixedWidth(), minW);
            } else {
                flexCount++;
                minIntrinsicTotal += minW;
            }
        }
        int flexWidth = flexCount > 0 ? (maxWidth - totalGaps - fixedTotal) / flexCount : 0;
        int minFlexThreshold = hasFitContent ? 12 : 68;
        boolean shouldStackVertically = !flex.alignFirstLineBaseline() && children.size() > 1 && (
                (minIntrinsicTotal + totalGaps > maxWidth)
                        || (flexCount >= 2 && flexWidth < minFlexThreshold)
                        || (fixedTotal + totalGaps > maxWidth)
        );
        if (shouldStackVertically) {
            int curY = y;
            int stackGap = Math.max(4, flex.gap());
            boolean first = true;
            for (BlockNode.Flex.FlexChild child : children) {
                if (child.node() instanceof BlockNode.Empty) {
                    continue;
                }
                if (!first) {
                    curY += stackGap;
                }
                first = false;
                curY = layoutBlock(child.node(), x, curY, maxWidth, font, theme, ops, hits);
            }
            return curY;
        }

        int[] widths = computeHorizontalWidths(resolvedFixed, flex.gap(), maxWidth, flexWidth, hasFitContent ? 8 : 24);
        if (flex.alignFirstLineBaseline() && children.size() == 2) {
            int rightX = x + widths[0] + flex.gap();
            int rightStartIdx = ops.size();
            int rightEndY = layoutBlock(children.get(1).node(), rightX, y, widths[1], font, theme, ops, hits);
            int targetBaselineY = findFirstTextBaselineY(ops, rightStartIdx, y);
            int leftEndY = layoutBlock(children.get(0).node(), x, targetBaselineY, widths[0], font, theme, ops, hits);
            return Math.max(leftEndY, rightEndY);
        }

        int curX = x;
        int maxEndY = y;
        for (int i = 0; i < children.size(); i++) {
            int endY = layoutBlock(children.get(i).node(), curX, y, widths[i], font, theme, ops, hits);
            maxEndY = Math.max(maxEndY, endY);
            curX += widths[i] + flex.gap();
        }
        return maxEndY;
    }

    private static BlockNode.Flex.Sizing sizing(BlockNode node) {
        // A link or tooltip wraps a Column in an otherwise transparent Box.
        if (node instanceof BlockNode.Box box && box.style().equals(BoxStyle.PLAIN) && box.children().size() == 1) {
            node = box.children().getFirst();
        }
        return node instanceof BlockNode.Flex col ? col.sizing() : null;
    }

    private record Cell(BlockNode node, int min, int max, int grow) {}

    private static int layoutRow(BlockNode.Flex flex, int x, int y, int width, TextRenderBackend font, DocumentTheme theme,
                                 List<RenderTree.DrawOp> ops, List<RenderTree.HitRegion> hits) {
        var options = flex.rowOptions() == null
                ? new BlockNode.Flex.RowOptions(BlockNode.Flex.Align.START, BlockNode.Flex.Justify.START, false)
                : flex.rowOptions();
        List<Cell> line = new ArrayList<>();
        int used = 0;
        for (var child : flex.children()) {
            var size = sizing(child.node());
            int fixed = child.fixedWidth();
            int grow = fixed > 0 ? 0 : size == null ? 1 : size.grow();
            int max = Math.min(width, fixed > 0 ? fixed : size != null && size.maxWidth() > 0 ? size.maxWidth() : width);
            int min = size == null ? 0 : size.minWidth();
            if (min == 0 && grow == 0) min = fixed > 0 ? fixed : measureFitContentWidth(child.node(), font, theme);
            if (min == 0 && options.wrap()) min = 68;
            min = Math.clamp(Math.max(min, estimateMinBlockWidth(child.node())), 1, max);
            if (!line.isEmpty() && used + flex.gap() + min > width) {
                y = layoutLine(line, options, flex.gap(), x, y, width - used, font, theme, ops, hits) + flex.gap();
                line.clear();
                used = 0;
            }
            used += (line.isEmpty() ? 0 : flex.gap()) + min;
            line.add(new Cell(child.node(), min, max, grow));
        }
        return layoutLine(line, options, flex.gap(), x, y, width - used, font, theme, ops, hits);
    }

    private static int layoutLine(List<Cell> cells, BlockNode.Flex.RowOptions options, int gap, int x, int y, int free,
                                  TextRenderBackend font, DocumentTheme theme, List<RenderTree.DrawOp> ops,
                                  List<RenderTree.HitRegion> hits) {
        int count = cells.size();
        int[] widths = cells.stream().mapToInt(Cell::min).toArray();
        // Redistribute space left by capped columns to the remaining grow weights.
        while (free > 0) {
            int weight = 0;
            for (int i = 0; i < count; i++) if (widths[i] < cells.get(i).max()) weight += cells.get(i).grow();
            if (weight == 0) break;
            for (int i = 0; i < count && weight > 0; i++) {
                Cell cell = cells.get(i);
                if (widths[i] >= cell.max() || cell.grow() == 0) continue;
                int extra = Math.min(cell.max() - widths[i], (int) ((long) free * cell.grow() / weight));
                widths[i] += extra;
                weight -= cell.grow();
                free -= extra;
            }
        }
        x += switch (options.justify()) {
            case CENTER -> free / 2;
            case END -> free;
            default -> 0;
        };
        int[] opStart = new int[count + 1], hitStart = new int[count + 1], ends = new int[count];
        int bottom = y;
        for (int i = 0; i < count; i++) {
            opStart[i] = ops.size();
            hitStart[i] = hits.size();
            int offset = options.justify() == BlockNode.Flex.Justify.SPACE_BETWEEN && count > 1 ? free * i / (count - 1) : 0;
            ends[i] = layoutBlock(cells.get(i).node(), x + offset, y, widths[i], font, theme, ops, hits);
            bottom = Math.max(bottom, ends[i]);
            x += widths[i] + gap;
        }
        opStart[count] = ops.size();
        hitStart[count] = hits.size();
        if (options.align() == BlockNode.Flex.Align.START) return bottom;
        for (int i = 0; i < count; i++) {
            int dy = (bottom - ends[i]) / (options.align() == BlockNode.Flex.Align.CENTER ? 2 : 1);
            if (dy == 0) continue;
            for (int j = opStart[i]; j < opStart[i + 1]; j++) ops.set(j, ops.get(j).shiftedDown(dy));
            for (int j = hitStart[i]; j < hitStart[i + 1]; j++) {
                var hit = hits.get(j);
                hits.set(j, new RenderTree.HitRegion(hit.x(), hit.y() + dy, hit.width(), hit.height(), hit.hover(), hit.click()));
            }
        }
        return bottom;
    }

    private static int[] computeHorizontalWidths(int[] resolvedFixed, int gap, int maxWidth, int flexWidth, int minFlexCell) {
        int[] widths = new int[resolvedFixed.length];
        int clampedFlexWidth = Math.max(minFlexCell, flexWidth);
        int consumed = 0;
        for (int i = 0; i < resolvedFixed.length; i++) {
            int remaining = Math.max(minFlexCell, maxWidth - consumed);
            int cellW = resolvedFixed[i] > 0
                    ? Math.min(resolvedFixed[i], remaining)
                    : (i == resolvedFixed.length - 1 ? remaining : Math.min(clampedFlexWidth, remaining));
            widths[i] = cellW;
            consumed += cellW + gap;
        }
        return widths;
    }

    private static int measureFitContentWidth(BlockNode node, TextRenderBackend font, DocumentTheme theme) {
        if (node instanceof BlockNode.Flow flow) {
            return Math.max(1, measureInlineListWidth(flow.children(), font, theme, flow.scale()));
        }
        if (node instanceof BlockNode.External ext && isBareRecipe(ext.providerId(), ext.fallback())) {
            return Math.max(1, measureRecipeWidth(ext.providerId(), ext.targetId(), ext.scale(), 1.0f, font, theme));
        }
        if (node instanceof BlockNode.Flex col && col.axis() == BlockNode.Flex.Axis.VERTICAL) {
            return col.children().stream().mapToInt(c -> measureFitContentWidth(c.node(), font, theme)).max().orElse(1);
        }
        if (node instanceof BlockNode.Box box && box.style().equals(BoxStyle.PLAIN) && box.children().size() == 1) {
            return measureFitContentWidth(box.children().getFirst(), font, theme);
        }
        return Math.max(1, estimateMinBlockWidth(node));
    }

    private static int measureInlineListWidth(List<InlineNode> inlines, TextRenderBackend font, DocumentTheme theme, float scale) {
        int sum = 0;
        for (InlineNode n : inlines) {
            if (n instanceof InlineNode.TextSpan span) {
                sum += font.measureWidth(span.text(), span.style(), theme, scale);
            } else if (n instanceof InlineNode.Group group) {
                sum += measureInlineListWidth(group.children(), font, theme, scale);
            } else if (n instanceof InlineNode.Graphic graphic) {
                sum += graphic.width();
            } else if (n instanceof InlineNode.Item item) {
                int base = item.slotFrame() ? 18 : 16;
                sum += Math.max(1, Math.round(base * item.scale()));
            } else if (n instanceof InlineNode.External ext && isBareRecipe(ext.providerId(), ext.fallback())) {
                sum += measureRecipeWidth(ext.providerId(), ext.targetId(), ext.scale(), scale, font, theme);
            }
        }
        return sum;
    }

    private static int measureRecipeWidth(String providerId, String recipeId, float recipeScale, float textScale,
                                          TextRenderBackend font, DocumentTheme theme) {
        return ExternalContent.prepare(providerId, recipeId, recipeScale, Integer.MAX_VALUE)
                .map(ExternalContent::width)
                .orElseGet(() -> font.measureWidth(unavailableRecipe(recipeId), TextStyle.PLAIN, theme, textScale));
    }

    private static int estimateMinBlockWidth(BlockNode node) {
        if (node == null || node instanceof BlockNode.Empty) {
            return 0;
        }
        if (node instanceof BlockNode.External ext) {
            return ExternalContent.prepare(ext.providerId(), ext.targetId(), ext.scale(), Integer.MAX_VALUE)
                    .map(ExternalContent::width)
                    .orElseGet(() -> ext.fallback().stream().mapToInt(DocumentLayoutEngine::estimateMinBlockWidth).max().orElse(0));
        }
        if (node instanceof BlockNode.Box box) {
            int pad = box.style().padLeft() + box.style().padRight();
            int innerMax = 0;
            for (BlockNode child : box.children()) {
                innerMax = Math.max(innerMax, estimateMinBlockWidth(child));
            }
            return pad + innerMax;
        }
        if (node instanceof BlockNode.Flex flex) {
            if (flex.axis() == BlockNode.Flex.Axis.VERTICAL) {
                int max = 0;
                for (BlockNode.Flex.FlexChild c : flex.children()) {
                    max = Math.max(max, estimateMinBlockWidth(c.node()));
                }
                return max;
            }
            int sum = flex.gap() * Math.max(0, flex.children().size() - 1);
            for (BlockNode.Flex.FlexChild c : flex.children()) {
                sum += Math.max(c.fixedWidth(), estimateMinBlockWidth(c.node()));
            }
            return sum;
        }
        return 0;
    }

    private static int layoutGrid(
            BlockNode.Grid grid,
            int x,
            int y,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        int cols = Math.max(1, grid.cols());
        int gap = grid.gap();
        int cellW = (maxWidth - gap * (cols - 1)) / cols;
        if (cols > 1 && cellW < 24) {
            return layoutBlockList(grid.children(), x, y, maxWidth, font, theme, ops, hits, null);
        }
        cellW = Math.max(1, cellW);
        int tableWidth = Math.min(maxWidth, cellW * cols);

        List<BlockNode> cells = grid.children();
        int totalRows = (cells.size() + cols - 1) / cols;
        int curY = y;

        for (int r = 0; r < totalRows; r++) {
            boolean isHeader = grid.drawTableLines() && r < grid.headerRowCount();
            List<RenderTree.DrawOp> rowOps = new ArrayList<>();
            int rowHeight = grid.drawTableLines() ? 16 : 0;

            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= cells.size()) {
                    break;
                }
                int padding = grid.drawTableLines() ? Math.min(4, (cellW - 1) / 2) : 0;
                int cellX = x + c * (cellW + gap) + padding;
                int innerW = cellW - 2 * padding;
                int cellTop = curY + (grid.drawTableLines() ? 3 : 0);
                int cellEndY = layoutBlock(cells.get(idx), cellX, cellTop, innerW, font, theme, rowOps, hits);
                rowHeight = Math.max(rowHeight, (cellEndY - curY) + (grid.drawTableLines() ? 3 : 0));
            }

            if (grid.drawTableLines()) {
                if (isHeader) {
                    ops.add(new RenderTree.DrawOp.Rect(x, curY, tableWidth, rowHeight, theme.tableHeaderBg()));
                }
                ops.add(new RenderTree.DrawOp.Outline(x, curY, tableWidth, rowHeight, theme.tableBorderColor()));
                for (int c = 1; c < cols; c++) {
                    ops.add(new RenderTree.DrawOp.Rect(x + c * cellW, curY, 1, rowHeight, theme.tableBorderColor()));
                }
                ops.addAll(rowOps);
                curY += rowHeight - 1;
            } else {
                ops.addAll(rowOps);
                curY += rowHeight + (r + 1 < totalRows ? gap : 0);
            }
        }
        return grid.drawTableLines() ? curY + 2 : curY;
    }

    private static int layoutFlowBlock(
            BlockNode.Flow flow,
            int x,
            int y,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        Integer resolvedColor = theme.resolveColorRef(flow.defaultColorRef());
        int color = resolvedColor != null ? resolvedColor : theme.textColor();
        int endY = layoutInlineFlow(flow.children(), x, y, maxWidth, font, theme, color, flow.scale(), ops, hits);
        if (flow.bottomDivider()) {
            endY += 3;
            ops.add(new RenderTree.DrawOp.Rect(x, endY, maxWidth, 1, theme.dividerDark()));
            ops.add(new RenderTree.DrawOp.Rect(x, endY + 1, maxWidth, 1, theme.dividerLight()));
            endY += 3;
        }
        return endY;
    }

    private sealed interface FlowPiece permits
            FlowPiece.TextPiece,
            FlowPiece.ItemPiece,
            FlowPiece.GraphicPiece,
            FlowPiece.ExternalPiece,
            FlowPiece.LineBreakPiece {
        int width();
        int height();

        record TextPiece(String text, int width, int height, TextStyle style, int color, Integer bgColor, float scale, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
        }

        record ItemPiece(String itemId, int count, boolean slotFrame, float scale, String componentsSpec, int width, int height, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
        }

        record GraphicPiece(String sourceSpec, int width, int height, int tintColor, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
        }

        record ExternalPiece(ExternalContent content, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
            @Override public int width() { return content.width(); }
            @Override public int height() { return content.height(); }
        }

        record LineBreakPiece() implements FlowPiece {
            static final LineBreakPiece INSTANCE = new LineBreakPiece();
            @Override public int width() { return 0; }
            @Override public int height() { return 0; }
        }
    }

    private static int layoutInlineFlow(
            List<InlineNode> inlines,
            int startX,
            int startY,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            int defaultColor,
            float textScale,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        List<FlowPiece> pieces = new ArrayList<>();
        flattenInlines(inlines, null, null, maxWidth, font, theme, defaultColor, textScale, pieces);

        List<List<FlowPiece>> lines = new ArrayList<>();
        List<FlowPiece> currentLine = new ArrayList<>();
        int currentWidth = 0;

        for (FlowPiece piece : pieces) {
            if (piece instanceof FlowPiece.LineBreakPiece) {
                lines.add(currentLine);
                currentLine = new ArrayList<>();
                currentWidth = 0;
                continue;
            }
            int leadingGap = currentLine.isEmpty() ? 0 : gapAfter(currentLine.getLast());
            if (currentWidth > 0 && currentWidth + leadingGap + piece.width() > maxWidth) {
                lines.add(currentLine);
                currentLine = new ArrayList<>();
                currentWidth = 0;
                leadingGap = 0;
                if (piece instanceof FlowPiece.TextPiece tp && tp.text().equals(" ") && !tp.style().code()) {
                    continue;
                }
            }
            currentLine.add(piece);
            currentWidth += leadingGap + piece.width();
        }
        if (!currentLine.isEmpty()) {
            lines.add(currentLine);
        }

        int curY = startY;
        int minLineHeight = Math.max(BASE_LINE_HEIGHT, Math.round(BASE_LINE_HEIGHT * textScale));

        for (List<FlowPiece> line : lines) {
            int lineHeight = minLineHeight;
            for (FlowPiece p : line) {
                lineHeight = Math.max(lineHeight, p.height());
            }

            int curX = startX;
            for (FlowPiece p : line) {
                if (p instanceof FlowPiece.TextPiece tp) {
                    int textH = font.lineHeight(theme, tp.scale());
                    int py = curY + Math.max(0, (lineHeight - textH) / 2);
                    if (tp.bgColor() != null) {
                        ops.add(new RenderTree.DrawOp.Rect(curX - 1, py - 1, tp.width() + 2, textH + 2, tp.bgColor()));
                    } else if (tp.style().code() && tp.color() == defaultColor) {
                        ops.add(new RenderTree.DrawOp.Rect(curX - 1, py - 1, tp.width() + 2, textH + 2, theme.codeBg()));
                    }
                    ops.add(new RenderTree.DrawOp.TextRun(curX, py, tp.text(), tp.style(), tp.color(), theme.textDropShadow() && !tp.style().code(), tp.scale()));
                    if (tp.hover() != null || tp.click() != null) {
                        addMergedHit(hits, curX, py - 1, tp.width(), textH + 2, tp.hover(), tp.click());
                    }
                    curX += tp.width();
                } else if (p instanceof FlowPiece.ItemPiece ip) {
                    int py = curY + Math.max(0, (lineHeight - ip.height()) / 2 - 1);
                    ops.add(new RenderTree.DrawOp.ItemDraw(curX, py, ip.itemId(), ip.count(), ip.slotFrame(), ip.scale(), ip.componentsSpec()));
                    if (ip.hover() != null || ip.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py, ip.width(), ip.height(), ip.hover(), ip.click()));
                    }
                    curX += ip.width() + gapAfter(ip);
                } else if (p instanceof FlowPiece.GraphicPiece gp) {
                    int py = curY + Math.max(0, (lineHeight - gp.height()) / 2);
                    if (gp.sourceSpec().startsWith("icon:") || gp.sourceSpec().startsWith("item:")) {
                        ops.add(new RenderTree.DrawOp.IconDraw(curX, py, gp.width(), gp.sourceSpec(), gp.tintColor()));
                    } else {
                        ops.add(new RenderTree.DrawOp.ImageDraw(curX, py, gp.width(), gp.height(), gp.sourceSpec()));
                    }
                    if (gp.hover() != null || gp.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py, gp.width(), gp.height(), gp.hover(), gp.click()));
                    }
                    curX += gp.width() + gapAfter(gp);
                } else if (p instanceof FlowPiece.ExternalPiece ep) {
                    int py = curY + Math.max(0, (lineHeight - ep.height()) / 2);
                    ops.add(new RenderTree.DrawOp.ExternalDraw(curX, py, ep.content()));
                    if (ep.hover() != null || ep.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py, ep.width(), ep.height(), ep.hover(), ep.click()));
                    }
                    curX += ep.width() + gapAfter(ep);
                }
            }
            curY += lineHeight + 1;
        }
        return curY;
    }

    private static int gapAfter(FlowPiece piece) {
        return piece instanceof FlowPiece.TextPiece ? 0 : 2;
    }

    private static void flattenInlines(
            List<InlineNode> nodes,
            HoverAttachment inheritedHover,
            ClickAttachment inheritedClick,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            int defaultColor,
            float textScale,
            List<FlowPiece> out
    ) {
        for (InlineNode node : nodes) {
            if (node instanceof InlineNode.SoftBreak) {
                emitTextTokens(" ", TextStyle.PLAIN, inheritedHover, inheritedClick, maxWidth, font, theme, defaultColor, null, textScale, out);
            } else if (node instanceof InlineNode.HardBreak) {
                out.add(FlowPiece.LineBreakPiece.INSTANCE);
            } else if (node instanceof InlineNode.TextSpan span) {
                HoverAttachment effHover = span.hover() != null ? span.hover() : inheritedHover;
                ClickAttachment effClick = span.click() != null ? span.click() : inheritedClick;
                TextStyle effStyle = span.style();
                int color;
                if (effStyle.colorOverride() != null) {
                    color = effStyle.colorOverride();
                } else if (span.colorRef() != null) {
                    Integer c = theme.resolveColorRef(span.colorRef());
                    color = c != null ? c : defaultColor;
                } else if (effHover != null || effClick != null) {
                    color = theme.linkColor();
                } else {
                    color = defaultColor;
                }
                Integer bgColor = span.bgColorRef() != null ? theme.resolveColorRef(span.bgColorRef()) : null;
                emitTextTokens(span.text(), effStyle, effHover, effClick, maxWidth, font, theme, color, bgColor, textScale, out);
            } else if (node instanceof InlineNode.Item item) {
                HoverAttachment effHover = item.hover() != null ? item.hover() : inheritedHover;
                ClickAttachment effClick = item.click() != null ? item.click() : inheritedClick;
                int base = item.slotFrame() ? (BASE_ITEM_SIZE + 2) : BASE_ITEM_SIZE;
                float scale = Math.min(item.scale(), (float) maxWidth / base);
                int size = Math.max(1, Math.round(base * scale));
                out.add(new FlowPiece.ItemPiece(item.itemId(), item.count(), item.slotFrame(), scale, item.componentsSpec(), size, size, effHover, effClick));
            } else if (node instanceof InlineNode.Graphic graphic) {
                HoverAttachment effHover = graphic.hover() != null ? graphic.hover() : inheritedHover;
                ClickAttachment effClick = graphic.click() != null ? graphic.click() : inheritedClick;
                String spec = graphic.sourceSpec();
                if (spec != null && !spec.isBlank()) {
                    Integer tint = theme.resolveColorRef(graphic.tintColorRef());
                    int w = Math.min(maxWidth, graphic.width());
                    int h;
                    if (graphic.height() <= 0) {
                        h = McmcImageManager.resolveAspectHeight(spec, w);
                    } else {
                        h = graphic.width() > maxWidth
                                ? Math.max(1, Math.round((float) graphic.height() * w / graphic.width()))
                                : graphic.height();
                    }
                    out.add(new FlowPiece.GraphicPiece(spec, w, h, tint != null ? tint : defaultColor, effHover, effClick));
                }
            } else if (node instanceof InlineNode.External ext) {
                HoverAttachment effHover = ext.hover() != null ? ext.hover() : inheritedHover;
                ClickAttachment effClick = ext.click() != null ? ext.click() : inheritedClick;
                var prepared = ExternalContent.prepare(ext.providerId(), ext.targetId(), ext.scale(), maxWidth);
                if (prepared.isPresent()) {
                    out.add(new FlowPiece.ExternalPiece(prepared.get(), effHover, effClick));
                } else {
                    List<InlineNode> fallback = isBareRecipe(ext.providerId(), ext.fallback())
                            ? List.of(new InlineNode.TextSpan(unavailableRecipe(ext.targetId()), TextStyle.PLAIN))
                            : ext.fallback();
                    flattenInlines(fallback, effHover, effClick, maxWidth, font, theme,
                            defaultColor, textScale, out);
                }
            } else if (node instanceof InlineNode.Group group) {
                HoverAttachment effHover = group.hover() != null ? group.hover() : inheritedHover;
                ClickAttachment effClick = group.click() != null ? group.click() : inheritedClick;
                flattenInlines(group.children(), effHover, effClick, maxWidth, font, theme, defaultColor, textScale, out);
            }
        }
    }

    private static void emitTextTokens(
            String text,
            TextStyle style,
            HoverAttachment hover,
            ClickAttachment click,
            int maxWidth,
            TextRenderBackend font,
            DocumentTheme theme,
            int color,
            Integer bgColor,
            float textScale,
            List<FlowPiece> out
    ) {
        if (text == null || text.isEmpty()) {
            return;
        }
        int lineH = Math.max(BASE_LINE_HEIGHT, Math.round(BASE_LINE_HEIGHT * textScale));
        int i = 0;
        while (i < text.length()) {
            int c = text.codePointAt(i);
            if (c == '\n') {
                out.add(FlowPiece.LineBreakPiece.INSTANCE);
                i += Character.charCount(c);
                continue;
            }
            if (Character.isWhitespace(c)) {
                int w = Math.max(2, font.measureWidth(" ", style, theme, textScale));
                out.add(new FlowPiece.TextPiece(" ", w, lineH, style, color, bgColor, textScale, hover, click));
                i += Character.charCount(c);
                continue;
            }
            if (isCjkOrBreakable(c)) {
                String ch = new String(Character.toChars(c));
                int w = Math.max(1, font.measureWidth(ch, style, theme, textScale));
                out.add(new FlowPiece.TextPiece(ch, w, lineH, style, color, bgColor, textScale, hover, click));
                i += Character.charCount(c);
                continue;
            }
            int start = i;
            while (i < text.length()) {
                int codePoint = text.codePointAt(i);
                if (Character.isWhitespace(codePoint) || isCjkOrBreakable(codePoint)) {
                    break;
                }
                i += Character.charCount(codePoint);
            }
            String word = text.substring(start, i);
            int w = font.measureWidth(word, style, theme, textScale);
            if (w <= maxWidth) {
                out.add(new FlowPiece.TextPiece(word, Math.max(1, w), lineH, style, color, bgColor, textScale, hover, click));
            } else {
                var pieces = GRAPHEME.matcher(word);
                while (pieces.find()) {
                    String ch = pieces.group();
                    int cw = Math.max(1, font.measureWidth(ch, style, theme, textScale));
                    out.add(new FlowPiece.TextPiece(ch, cw, lineH, style, color, bgColor, textScale, hover, click));
                }
            }
        }
    }

    private static int findFirstTextBaselineY(List<RenderTree.DrawOp> ops, int startIdx, int fallbackY) {
        for (int i = startIdx; i < ops.size(); i++) {
            if (ops.get(i) instanceof RenderTree.DrawOp.TextRun run) {
                return run.y();
            }
        }
        return fallbackY;
    }

    private static void addMergedHit(
            List<RenderTree.HitRegion> hits,
            int x,
            int y,
            int w,
            int h,
            HoverAttachment hover,
            ClickAttachment click
    ) {
        if (!hits.isEmpty()) {
            RenderTree.HitRegion prev = hits.getLast();
            boolean sameRow = Math.abs(prev.y() - y) <= 2 && Math.abs(prev.height() - h) <= 2;
            boolean adjacent = x <= prev.x() + prev.width() + 2 && x >= prev.x();
            boolean sameTarget = java.util.Objects.equals(prev.hover(), hover)
                    && java.util.Objects.equals(prev.click(), click);
            if (sameRow && adjacent && sameTarget) {
                int newRight = Math.max(prev.x() + prev.width(), x + w);
                int newTop = Math.min(prev.y(), y);
                int newBottom = Math.max(prev.y() + prev.height(), y + h);
                hits.set(hits.size() - 1, new RenderTree.HitRegion(
                        prev.x(), newTop, newRight - prev.x(), newBottom - newTop, hover, click
                ));
                return;
            }
        }
        hits.add(new RenderTree.HitRegion(x, y, w, h, hover, click));
    }

    private static boolean isCjkOrBreakable(int c) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
        return block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                || block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
                || block == Character.UnicodeBlock.HIRAGANA
                || block == Character.UnicodeBlock.KATAKANA;
    }
}
