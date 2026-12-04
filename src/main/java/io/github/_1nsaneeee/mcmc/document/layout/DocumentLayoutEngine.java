package io.github._1nsaneeee.mcmc.document.layout;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.BoxStyle;
import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.document.syntax.CodeSyntaxHighlighter;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import io.github._1nsaneeee.mcmc.theme.TokenStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure atomic-primitive layout engine (Measure -> Arrange).
 * Operates exclusively on indivisible primitives (Box, Flow, Row, Column, Grid, ListStack, Table,
 * CodeBlock, ImageBlock, ExternalBlock, TextSpan, Item, Icon, InlineImage, ExternalInline, Group)
 * with zero knowledge of higher-level business components like Callout, Stat, or Token.
 */
public final class DocumentLayoutEngine {
    private static final int BASE_LINE_HEIGHT = 11;
    private static final int BASE_ITEM_SIZE = 16;

    private DocumentLayoutEngine() {
    }

    public static RenderTree layout(Document document, int maxWidth, Font font, DocumentTheme theme) {
        return layoutBlocks(document.blocks(), maxWidth, font, theme);
    }

    public static RenderTree layoutBlocks(List<BlockNode> blocks, int maxWidth, Font font, DocumentTheme theme) {
        int safeWidth = Math.max(60, maxWidth);
        List<RenderTree.DrawOp> ops = new ArrayList<>();
        List<RenderTree.HitRegion> hits = new ArrayList<>();
        int cursorY = layoutBlockList(blocks, 0, 0, safeWidth, font, theme, ops, hits);
        return new RenderTree(safeWidth, Math.max(0, cursorY), ops, hits);
    }

    private static int layoutBlockList(
            List<BlockNode> blocks,
            int originX,
            int startY,
            int maxWidth,
            Font font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        int y = startY;
        boolean first = true;
        for (BlockNode block : blocks) {
            if (block instanceof BlockNode.Empty) {
                continue;
            }
            if (!first) {
                boolean section = block instanceof BlockNode.Flow f && f.isSectionHeader();
                y += section ? theme.sectionSpacing() : theme.paragraphSpacing();
            }
            first = false;
            y = layoutBlock(block, originX, y, maxWidth, font, theme, ops, hits);
        }
        return y;
    }

    private static int layoutBlock(
            BlockNode block,
            int x,
            int y,
            int maxWidth,
            Font font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        if (block instanceof BlockNode.Box box) {
            BoxStyle s = box.style();
            int innerX = x + s.padLeft();
            int innerY = y + s.padTop();
            int innerW = Math.max(24, maxWidth - s.padLeft() - s.padRight());
            List<RenderTree.DrawOp> innerOps = new ArrayList<>();
            int endY = box.children().isEmpty()
                    ? innerY
                    : layoutBlockList(box.children(), innerX, innerY, innerW, font, theme, innerOps, hits);
            int boxH = Math.max(s.minHeight(), (endY - y) + s.padBottom());

            Integer bg = theme.resolveColorRef(s.bgColorRef());
            if (bg != null) {
                ops.add(new RenderTree.DrawOp.Rect(x, y, maxWidth, boxH, bg));
            }
            if (s.leftAccentWidth() > 0) {
                Integer accent = theme.resolveColorRef(s.leftAccentColorRef());
                if (accent != null) {
                    ops.add(new RenderTree.DrawOp.Rect(x, y, s.leftAccentWidth(), boxH, accent));
                }
            }
            Integer border = theme.resolveColorRef(s.borderColorRef());
            if (border != null) {
                ops.add(new RenderTree.DrawOp.Outline(x, y, maxWidth, boxH, border));
            }
            ops.addAll(innerOps);
            if (box.hover() != null || box.click() != null) {
                hits.add(new RenderTree.HitRegion(x, y, maxWidth, boxH, box.hover(), box.click()));
            }
            return y + boxH;
        }

        if (block instanceof BlockNode.Flow flow) {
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

        if (block instanceof BlockNode.ListStack listBlock) {
            int curY = y;
            int index = listBlock.startNumber();
            for (List<BlockNode> itemBlocks : listBlock.items()) {
                String marker = listBlock.ordered() ? (index++ + ".") : "\u2022";
                int indent = 14;
                int opStartIdx = ops.size();
                int nextY = layoutBlockList(itemBlocks, x + indent, curY, Math.max(40, maxWidth - indent), font, theme, ops, hits);
                int markerY = findFirstTextBaselineY(ops, opStartIdx, curY);
                ops.add(opStartIdx, new RenderTree.DrawOp.TextRun(x + 2, markerY, marker, TextStyle.PLAIN, theme.mutedTextColor(), theme.textDropShadow(), 1.0f));
                curY = nextY + 3;
            }
            return curY;
        }

        if (block instanceof BlockNode.CodeBlock codeBlock) {
            return layoutCodeBlock(codeBlock, x, y, maxWidth, font, theme, ops, hits);
        }

        if (block instanceof BlockNode.Table table) {
            return layoutTable(table, x, y, maxWidth, font, theme, ops, hits);
        }

        if (block instanceof BlockNode.Row row) {
            int count = row.children().size();
            if (count == 0) {
                return y;
            }
            int gap = row.gap();
            int cellW = Math.max(32, (maxWidth - gap * (count - 1)) / count);
            int maxEndY = y;
            for (int i = 0; i < count; i++) {
                int cx = x + i * (cellW + gap);
                int endY = layoutBlock(row.children().get(i), cx, y, cellW, font, theme, ops, hits);
                maxEndY = Math.max(maxEndY, endY);
            }
            return maxEndY;
        }

        if (block instanceof BlockNode.Column col) {
            int curY = y;
            boolean first = true;
            for (BlockNode child : col.children()) {
                if (child instanceof BlockNode.Empty) {
                    continue;
                }
                if (!first) {
                    curY += col.gap();
                }
                first = false;
                curY = layoutBlock(child, x, curY, maxWidth, font, theme, ops, hits);
            }
            return curY;
        }

        if (block instanceof BlockNode.Grid grid) {
            int cols = Math.max(1, grid.cols());
            int gap = grid.gap();
            int cellW = Math.max(32, (maxWidth - gap * (cols - 1)) / cols);
            int curY = y;
            int rowMaxEndY = y;
            int colIdx = 0;
            for (BlockNode child : grid.children()) {
                if (child instanceof BlockNode.Empty) {
                    continue;
                }
                int cx = x + colIdx * (cellW + gap);
                int endY = layoutBlock(child, cx, curY, cellW, font, theme, ops, hits);
                rowMaxEndY = Math.max(rowMaxEndY, endY);
                colIdx++;
                if (colIdx >= cols) {
                    colIdx = 0;
                    curY = rowMaxEndY + gap;
                    rowMaxEndY = curY;
                }
            }
            return colIdx > 0 ? rowMaxEndY : Math.max(y, curY - gap);
        }

        if (block instanceof BlockNode.ImageBlock img) {
            int w = Math.min(maxWidth, img.width());
            int h = img.width() > maxWidth
                    ? Math.max(8, Math.round((float) img.height() * w / img.width()))
                    : img.height();
            ops.add(new RenderTree.DrawOp.ImageDraw(x, y, w, h, img.textureId()));
            if (img.hover() != null || img.click() != null) {
                hits.add(new RenderTree.HitRegion(x, y, w, h, img.hover(), img.click()));
            }
            return y + h;
        }

        if (block instanceof BlockNode.ExternalBlock ext) {
            if ("recipe".equals(ext.providerId())) {
                RecipeRenderer.Size size = RecipeRenderer.measure(ext.targetId(), ext.scale());
                ops.add(new RenderTree.DrawOp.RecipeDraw(x, y, ext.targetId(), ext.scale()));
                if (ext.hover() != null || ext.click() != null) {
                    hits.add(new RenderTree.HitRegion(x, y, size.width(), size.height(), ext.hover(), ext.click()));
                }
                return y + size.height();
            }
        }

        return y;
    }

    private static int layoutCodeBlock(
            BlockNode.CodeBlock codeBlock,
            int x,
            int y,
            int maxWidth,
            Font font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        int pad = 5;
        int innerW = Math.max(40, maxWidth - pad * 2);
        String lang = CodeSyntaxHighlighter.normalizeLanguage(codeBlock.info());
        String literal = codeBlock.literal() == null ? "" : codeBlock.literal().stripTrailing();
        String[] rawLines = literal.isEmpty() ? new String[]{""} : literal.split("\n", -1);

        List<List<CodeSyntaxHighlighter.Token>> wrappedTokenLines = new ArrayList<>();
        for (String rawLine : rawLines) {
            List<CodeSyntaxHighlighter.Token> tokens = CodeSyntaxHighlighter.tokenizeLine(lang, rawLine);
            if (tokens.isEmpty()) {
                wrappedTokenLines.add(List.of());
                continue;
            }
            List<CodeSyntaxHighlighter.Token> curLine = new ArrayList<>();
            int curW = 0;
            for (CodeSyntaxHighlighter.Token tok : tokens) {
                int tw = font.width(tok.text());
                if (curW > 0 && curW + tw > innerW) {
                    wrappedTokenLines.add(curLine);
                    curLine = new ArrayList<>();
                    curW = 0;
                }
                if (tw <= innerW) {
                    curLine.add(tok);
                    curW += tw;
                } else {
                    StringBuilder part = new StringBuilder();
                    for (int k = 0; k < tok.text().length(); k++) {
                        char c = tok.text().charAt(k);
                        if (!part.isEmpty() && curW + font.width(part.toString() + c) > innerW) {
                            curLine.add(new CodeSyntaxHighlighter.Token(part.toString(), tok.kind()));
                            wrappedTokenLines.add(curLine);
                            curLine = new ArrayList<>();
                            curW = 0;
                            part.setLength(0);
                        }
                        part.append(c);
                    }
                    if (!part.isEmpty()) {
                        String rem = part.toString();
                        curLine.add(new CodeSyntaxHighlighter.Token(rem, tok.kind()));
                        curW += font.width(rem);
                    }
                }
            }
            if (!curLine.isEmpty()) {
                wrappedTokenLines.add(curLine);
            }
        }
        if (wrappedTokenLines.isEmpty()) {
            wrappedTokenLines.add(List.of());
        }

        int headerOffset = 14;
        int boxH = pad * 2 + headerOffset + wrappedTokenLines.size() * 10;
        ops.add(new RenderTree.DrawOp.Rect(x, y, maxWidth, boxH, theme.codeBg()));
        ops.add(new RenderTree.DrawOp.Outline(x, y, maxWidth, boxH, theme.codeBorder()));
        ops.add(new RenderTree.DrawOp.Rect(x + 1, y + headerOffset + 1, maxWidth - 2, 1, theme.codeBorder()));

        if (!lang.isEmpty()) {
            String badge = lang.toUpperCase(java.util.Locale.ROOT);
            ops.add(new RenderTree.DrawOp.TextRun(x + pad, y + 3, badge, TextStyle.PLAIN, theme.mutedTextColor(), false, 1.0f));
        }

        String copyLabel = "Copy";
        int copyBtnW = font.width(copyLabel) + 8;
        int copyBtnH = 11;
        int copyBtnX = x + maxWidth - pad - copyBtnW;
        int copyBtnY = y + 2;
        ops.add(new RenderTree.DrawOp.Rect(copyBtnX, copyBtnY, copyBtnW, copyBtnH, theme.tableHeaderBg()));
        ops.add(new RenderTree.DrawOp.Outline(copyBtnX, copyBtnY, copyBtnW, copyBtnH, theme.codeBorder()));
        ops.add(new RenderTree.DrawOp.TextRun(copyBtnX + 4, copyBtnY + 2, copyLabel, TextStyle.PLAIN, theme.textColor(), false, 1.0f));
        hits.add(new RenderTree.HitRegion(
                copyBtnX, copyBtnY, copyBtnW, copyBtnH,
                new HoverAttachment.TextTooltip("复制代码"),
                new ClickAttachment.CopyText(literal)
        ));

        int lineY = y + pad + headerOffset;
        for (List<CodeSyntaxHighlighter.Token> tokenLine : wrappedTokenLines) {
            int drawX = x + pad;
            for (CodeSyntaxHighlighter.Token tok : tokenLine) {
                ops.add(new RenderTree.DrawOp.TextRun(drawX, lineY, tok.text(), TextStyle.PLAIN.withCode(true), theme.syntaxColor(tok.kind()), false, 1.0f));
                drawX += font.width(tok.text());
            }
            lineY += 10;
        }
        return y + boxH;
    }

    private static int layoutTable(
            BlockNode.Table table,
            int x,
            int y,
            int maxWidth,
            Font font,
            DocumentTheme theme,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        int colCount = 0;
        for (var row : table.headerRows()) {
            colCount = Math.max(colCount, row.size());
        }
        for (var row : table.bodyRows()) {
            colCount = Math.max(colCount, row.size());
        }
        if (colCount <= 0) {
            return y;
        }

        int colWidth = Math.max(36, maxWidth / colCount);
        int tableWidth = Math.min(maxWidth, colWidth * colCount);
        int curY = y;

        List<List<List<InlineNode>>> allRows = new ArrayList<>();
        allRows.addAll(table.headerRows());
        int headerCount = table.headerRows().size();
        allRows.addAll(table.bodyRows());

        for (int r = 0; r < allRows.size(); r++) {
            boolean isHeader = r < headerCount;
            List<List<InlineNode>> row = allRows.get(r);
            List<RenderTree.DrawOp> rowOps = new ArrayList<>();
            int rowHeight = 16;

            for (int c = 0; c < colCount; c++) {
                List<InlineNode> cellInlines = c < row.size() ? row.get(c) : List.of();
                int cellX = x + c * colWidth + 4;
                int cellW = Math.max(24, colWidth - 8);
                int cellEndY = layoutInlineFlow(cellInlines, cellX, curY + 3, cellW, font, theme, theme.textColor(), 1.0f, rowOps, hits);
                rowHeight = Math.max(rowHeight, (cellEndY - curY) + 3);
            }

            if (isHeader) {
                ops.add(new RenderTree.DrawOp.Rect(x, curY, tableWidth, rowHeight, theme.tableHeaderBg()));
            }
            ops.add(new RenderTree.DrawOp.Outline(x, curY, tableWidth, rowHeight, theme.tableBorderColor()));
            for (int c = 1; c < colCount; c++) {
                ops.add(new RenderTree.DrawOp.Rect(x + c * colWidth, curY, 1, rowHeight, theme.tableBorderColor()));
            }
            ops.addAll(rowOps);
            curY += rowHeight - 1;
        }
        return curY + 2;
    }

    private sealed interface FlowPiece permits
            FlowPiece.TextPiece,
            FlowPiece.ItemPiece,
            FlowPiece.RecipePiece,
            FlowPiece.ImagePiece,
            FlowPiece.IconPiece,
            FlowPiece.LineBreakPiece {
        int width();
        int height();

        record TextPiece(String text, int width, int height, TextStyle style, int color, float scale, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
        }

        record ItemPiece(String itemId, int count, boolean slotFrame, float scale, int width, int height, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
        }

        record RecipePiece(String recipeId, float scale, int width, int height, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
        }

        record ImagePiece(String textureId, int width, int height, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
        }

        record IconPiece(String iconSpec, int size, int tintColor, HoverAttachment hover, ClickAttachment click) implements FlowPiece {
            @Override
            public int width() {
                return size;
            }

            @Override
            public int height() {
                return size;
            }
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
            Font font,
            DocumentTheme theme,
            int defaultColor,
            float textScale,
            List<RenderTree.DrawOp> ops,
            List<RenderTree.HitRegion> hits
    ) {
        List<FlowPiece> pieces = new ArrayList<>();
        flattenInlines(inlines, null, null, null, maxWidth, font, theme, defaultColor, textScale, pieces);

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
            if (currentWidth > 0 && currentWidth + piece.width() > maxWidth) {
                lines.add(currentLine);
                currentLine = new ArrayList<>();
                currentWidth = 0;
                if (piece instanceof FlowPiece.TextPiece tp && tp.text().equals(" ")) {
                    continue;
                }
            }
            currentLine.add(piece);
            currentWidth += piece.width();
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
                    int textH = Math.round(9 * tp.scale());
                    int py = curY + Math.max(0, (lineHeight - textH) / 2);
                    if (tp.style().code()) {
                        ops.add(new RenderTree.DrawOp.Rect(curX - 1, py - 1, tp.width() + 2, textH + 2, theme.codeBg()));
                    }
                    ops.add(new RenderTree.DrawOp.TextRun(curX, py, tp.text(), tp.style(), tp.color(), theme.textDropShadow(), tp.scale()));
                    if (tp.hover() != null || tp.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py - 1, tp.width(), textH + 2, tp.hover(), tp.click()));
                    }
                    curX += tp.width();
                } else if (p instanceof FlowPiece.ItemPiece ip) {
                    int py = curY + Math.max(0, (lineHeight - ip.height()) / 2) - 1;
                    ops.add(new RenderTree.DrawOp.ItemDraw(curX, py, ip.itemId(), ip.count(), ip.slotFrame(), ip.scale()));
                    if (ip.hover() != null || ip.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py, ip.width(), ip.height(), ip.hover(), ip.click()));
                    }
                    curX += ip.width() + 2;
                } else if (p instanceof FlowPiece.RecipePiece rp) {
                    int py = curY + Math.max(0, (lineHeight - rp.height()) / 2);
                    ops.add(new RenderTree.DrawOp.RecipeDraw(curX, py, rp.recipeId(), rp.scale()));
                    if (rp.hover() != null || rp.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py, rp.width(), rp.height(), rp.hover(), rp.click()));
                    }
                    curX += rp.width() + 2;
                } else if (p instanceof FlowPiece.ImagePiece img) {
                    int py = curY + Math.max(0, (lineHeight - img.height()) / 2);
                    ops.add(new RenderTree.DrawOp.ImageDraw(curX, py, img.width(), img.height(), img.textureId()));
                    if (img.hover() != null || img.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py, img.width(), img.height(), img.hover(), img.click()));
                    }
                    curX += img.width() + 2;
                } else if (p instanceof FlowPiece.IconPiece icon) {
                    int py = curY + Math.max(0, (lineHeight - icon.size()) / 2);
                    ops.add(new RenderTree.DrawOp.IconDraw(curX, py, icon.size(), icon.iconSpec(), icon.tintColor()));
                    if (icon.hover() != null || icon.click() != null) {
                        hits.add(new RenderTree.HitRegion(curX, py, icon.size(), icon.size(), icon.hover(), icon.click()));
                    }
                    curX += icon.size() + 2;
                }
            }
            curY += lineHeight + 1;
        }
        return curY;
    }

    private static void flattenInlines(
            List<InlineNode> nodes,
            TokenStyle inheritedTokenStyle,
            HoverAttachment inheritedHover,
            ClickAttachment inheritedClick,
            int maxWidth,
            Font font,
            DocumentTheme theme,
            int defaultColor,
            float textScale,
            List<FlowPiece> out
    ) {
        for (InlineNode node : nodes) {
            if (node instanceof InlineNode.SoftBreak) {
                emitTextTokens(" ", TextStyle.PLAIN, inheritedHover, inheritedClick, maxWidth, font, theme, defaultColor, textScale, out);
            } else if (node instanceof InlineNode.HardBreak) {
                out.add(FlowPiece.LineBreakPiece.INSTANCE);
            } else if (node instanceof InlineNode.TextSpan span) {
                HoverAttachment effHover = span.hover() != null ? span.hover() : inheritedHover;
                ClickAttachment effClick = span.click() != null ? span.click() : inheritedClick;
                TextStyle effStyle = span.style();
                if (inheritedTokenStyle != null) {
                    effStyle = effStyle
                            .withBold(effStyle.bold() || inheritedTokenStyle.bold())
                            .withItalic(effStyle.italic() || inheritedTokenStyle.italic());
                }
                int color;
                if (effStyle.colorOverride() != null) {
                    color = effStyle.colorOverride();
                } else if (inheritedTokenStyle != null && inheritedTokenStyle.color() != null) {
                    color = inheritedTokenStyle.color();
                } else if (effHover != null || effClick != null) {
                    color = theme.linkColor();
                } else {
                    color = defaultColor;
                }
                emitTextTokens(span.text(), effStyle, effHover, effClick, maxWidth, font, theme, color, textScale, out);
            } else if (node instanceof InlineNode.Item item) {
                HoverAttachment effHover = item.hover() != null ? item.hover() : inheritedHover;
                ClickAttachment effClick = item.click() != null ? item.click() : inheritedClick;
                int base = item.slotFrame() ? (BASE_ITEM_SIZE + 2) : BASE_ITEM_SIZE;
                int size = Math.max(8, Math.round(base * item.scale()));
                out.add(new FlowPiece.ItemPiece(item.itemId(), item.count(), item.slotFrame(), item.scale(), size, size, effHover, effClick));
            } else if (node instanceof InlineNode.Icon icon) {
                HoverAttachment effHover = icon.hover() != null ? icon.hover() : inheritedHover;
                ClickAttachment effClick = icon.click() != null ? icon.click() : inheritedClick;
                String spec = icon.iconSpec();
                if (spec != null && spec.startsWith("theme:")) {
                    TokenStyle ts = theme.resolveTokenStyle(spec.substring("theme:".length()));
                    spec = ts.iconTexture();
                }
                if (spec != null && !spec.isBlank()) {
                    Integer tint = theme.resolveColorRef(icon.colorRef());
                    if (tint == null && inheritedTokenStyle != null) {
                        tint = inheritedTokenStyle.color();
                    }
                    out.add(new FlowPiece.IconPiece(spec, icon.size(), tint != null ? tint : defaultColor, effHover, effClick));
                }
            } else if (node instanceof InlineNode.InlineImage img) {
                HoverAttachment effHover = img.hover() != null ? img.hover() : inheritedHover;
                ClickAttachment effClick = img.click() != null ? img.click() : inheritedClick;
                out.add(new FlowPiece.ImagePiece(img.textureId(), img.width(), img.height(), effHover, effClick));
            } else if (node instanceof InlineNode.ExternalInline ext) {
                if ("recipe".equals(ext.providerId())) {
                    HoverAttachment effHover = ext.hover() != null ? ext.hover() : inheritedHover;
                    ClickAttachment effClick = ext.click() != null ? ext.click() : inheritedClick;
                    RecipeRenderer.Size size = RecipeRenderer.measure(ext.targetId(), ext.scale());
                    out.add(new FlowPiece.RecipePiece(ext.targetId(), ext.scale(), size.width(), size.height(), effHover, effClick));
                }
            } else if (node instanceof InlineNode.Group group) {
                HoverAttachment effHover = group.hover() != null ? group.hover() : inheritedHover;
                ClickAttachment effClick = group.click() != null ? group.click() : inheritedClick;
                TokenStyle nextTs = group.tokenStyleKey() != null
                        ? theme.resolveTokenStyle(group.tokenStyleKey())
                        : inheritedTokenStyle;
                int nextColor = (nextTs != null && nextTs.color() != null) ? nextTs.color() : defaultColor;
                flattenInlines(group.children(), nextTs, effHover, effClick, maxWidth, font, theme, nextColor, textScale, out);
            }
        }
    }

    private static void emitTextTokens(
            String text,
            TextStyle style,
            HoverAttachment hover,
            ClickAttachment click,
            int maxWidth,
            Font font,
            DocumentTheme theme,
            int color,
            float textScale,
            List<FlowPiece> out
    ) {
        if (text == null || text.isEmpty()) {
            return;
        }
        int lineH = Math.max(BASE_LINE_HEIGHT, Math.round(BASE_LINE_HEIGHT * textScale));
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\n') {
                out.add(FlowPiece.LineBreakPiece.INSTANCE);
                i++;
                continue;
            }
            if (Character.isWhitespace(c)) {
                int w = Math.max(2, measureStyledWidth(font, " ", style, theme, textScale));
                out.add(new FlowPiece.TextPiece(" ", w, lineH, style, color, textScale, hover, click));
                i++;
                continue;
            }
            if (isCjkOrBreakable(c)) {
                String ch = String.valueOf(c);
                int w = Math.max(1, measureStyledWidth(font, ch, style, theme, textScale));
                out.add(new FlowPiece.TextPiece(ch, w, lineH, style, color, textScale, hover, click));
                i++;
                continue;
            }
            int start = i;
            while (i < text.length() && !Character.isWhitespace(text.charAt(i)) && !isCjkOrBreakable(text.charAt(i))) {
                i++;
            }
            String word = text.substring(start, i);
            int w = measureStyledWidth(font, word, style, theme, textScale);
            if (w <= maxWidth) {
                out.add(new FlowPiece.TextPiece(word, Math.max(1, w), lineH, style, color, textScale, hover, click));
            } else {
                for (int k = 0; k < word.length(); k++) {
                    String ch = String.valueOf(word.charAt(k));
                    int cw = Math.max(1, measureStyledWidth(font, ch, style, theme, textScale));
                    out.add(new FlowPiece.TextPiece(ch, cw, lineH, style, color, textScale, hover, click));
                }
            }
        }
    }

    public static Style buildMcStyle(TextStyle style, DocumentTheme theme) {
        Style mcStyle = Style.EMPTY
                .withBold(style.bold())
                .withItalic(style.italic())
                .withStrikethrough(style.strikethrough())
                .withUnderlined(style.underline());
        if (theme != null && theme.fontId() != null) {
            mcStyle = mcStyle.withFont(theme.fontId());
        }
        return mcStyle;
    }

    private static int findFirstTextBaselineY(List<RenderTree.DrawOp> ops, int startIdx, int fallbackY) {
        for (int i = startIdx; i < ops.size(); i++) {
            if (ops.get(i) instanceof RenderTree.DrawOp.TextRun run) {
                return run.y();
            }
        }
        return fallbackY;
    }

    private static int measureStyledWidth(Font font, String text, TextStyle style, DocumentTheme theme, float textScale) {
        int rawWidth = font.width(Component.literal(text).withStyle(buildMcStyle(style, theme)));
        return Math.round(rawWidth * textScale);
    }

    private static boolean isCjkOrBreakable(char c) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
        return block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                || block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
                || block == Character.UnicodeBlock.HIRAGANA
                || block == Character.UnicodeBlock.KATAKANA;
    }
}
