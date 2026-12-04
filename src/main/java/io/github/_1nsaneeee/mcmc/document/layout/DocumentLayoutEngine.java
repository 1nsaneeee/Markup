package io.github._1nsaneeee.mcmc.document.layout;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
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
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/**
 * Measure -> Arrange layout engine turning Document IR into an immutable RenderTree.
 * Handles CJK + Latin wrapping, inline Item/Recipe baseline alignment, GFM tables, Callouts, and HitRegions.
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
                y += (block instanceof BlockNode.Heading) ? theme.sectionSpacing() : theme.paragraphSpacing();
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
        if (block instanceof BlockNode.Heading heading) {
            // Keep pixel fonts at crisp 1.0x scale to avoid fractional-scale blur/jaggies; differentiate hierarchy via color, bold & divider.
            int headingColor = heading.level() == 1 ? theme.headingColor() : (heading.level() == 2 ? theme.headingColor() : theme.textColor());
            int endY = layoutInlineFlow(heading.children(), x, y, maxWidth, font, theme, headingColor, 1.0f, ops, hits);
            if (heading.level() == 1) {
                endY += 3;
                ops.add(new RenderTree.DrawOp.Rect(x, endY, maxWidth, 1, theme.dividerDark()));
                ops.add(new RenderTree.DrawOp.Rect(x, endY + 1, maxWidth, 1, theme.dividerLight()));
                endY += 3;
            }
            return endY;
        }

        if (block instanceof BlockNode.Paragraph paragraph) {
            return layoutInlineFlow(paragraph.children(), x, y, maxWidth, font, theme, theme.textColor(), 1.0f, ops, hits);
        }

        if (block instanceof BlockNode.ListBlock listBlock) {
            int curY = y;
            int index = listBlock.startNumber();
            for (List<BlockNode> itemBlocks : listBlock.items()) {
                String marker = listBlock.ordered() ? (index++ + ".") : "\u2022";
                int indent = 14;
                int opStartIdx = ops.size();
                int nextY = layoutBlockList(itemBlocks, x + indent, curY, Math.max(40, maxWidth - indent), font, theme, ops, hits);
                // Align bullet/number vertically with the first rendered text run of the list item
                int markerY = findFirstTextBaselineY(ops, opStartIdx, curY);
                ops.add(opStartIdx, new RenderTree.DrawOp.TextRun(x + 2, markerY, marker, TextStyle.PLAIN, theme.mutedTextColor(), theme.textDropShadow(), 1.0f));
                curY = nextY + 3;
            }
            return curY;
        }

        if (block instanceof BlockNode.BlockQuote quote) {
            int innerX = x + 10;
            int innerW = Math.max(40, maxWidth - 12);
            int endY = layoutBlockList(quote.children(), innerX, y + 2, innerW, font, theme, ops, hits);
            int height = Math.max(12, endY - y + 2);
            ops.add(new RenderTree.DrawOp.Rect(x + 2, y, 3, height, theme.dividerDark()));
            return y + height;
        }

        if (block instanceof BlockNode.CodeBlock codeBlock) {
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
                        // Hard-wrap long token character-by-character while preserving syntax color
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

            // Subtle header divider inside code block
            ops.add(new RenderTree.DrawOp.Rect(x + 1, y + headerOffset + 1, maxWidth - 2, 1, theme.codeBorder()));

            // Language badge on top-left
            if (!lang.isEmpty()) {
                String badge = lang.toUpperCase(java.util.Locale.ROOT);
                ops.add(new RenderTree.DrawOp.TextRun(
                        x + pad,
                        y + 3,
                        badge,
                        TextStyle.PLAIN,
                        theme.mutedTextColor(),
                        false,
                        1.0f
                ));
            }

            // Copy button on top-right
            String copyLabel = "Copy";
            int copyTextW = font.width(copyLabel);
            int copyBtnW = copyTextW + 8;
            int copyBtnH = 11;
            int copyBtnX = x + maxWidth - pad - copyBtnW;
            int copyBtnY = y + 2;
            ops.add(new RenderTree.DrawOp.Rect(copyBtnX, copyBtnY, copyBtnW, copyBtnH, theme.tableHeaderBg()));
            ops.add(new RenderTree.DrawOp.Outline(copyBtnX, copyBtnY, copyBtnW, copyBtnH, theme.codeBorder()));
            ops.add(new RenderTree.DrawOp.TextRun(
                    copyBtnX + 4,
                    copyBtnY + 2,
                    copyLabel,
                    TextStyle.PLAIN,
                    theme.textColor(),
                    false,
                    1.0f
            ));
            hits.add(new RenderTree.HitRegion(
                    copyBtnX,
                    copyBtnY,
                    copyBtnW,
                    copyBtnH,
                    new HoverAttachment.TextTooltip("复制代码"),
                    new ClickAttachment.CopyText(literal)
            ));

            int lineY = y + pad + headerOffset;
            for (List<CodeSyntaxHighlighter.Token> tokenLine : wrappedTokenLines) {
                int drawX = x + pad;
                for (CodeSyntaxHighlighter.Token tok : tokenLine) {
                    ops.add(new RenderTree.DrawOp.TextRun(
                            drawX,
                            lineY,
                            tok.text(),
                            TextStyle.PLAIN.withCode(true),
                            theme.syntaxColor(tok.kind()),
                            false,
                            1.0f
                    ));
                    drawX += font.width(tok.text());
                }
                lineY += 10;
            }
            return y + boxH;
        }

        if (block instanceof BlockNode.ThematicBreak) {
            ops.add(new RenderTree.DrawOp.Rect(x, y + 2, maxWidth, 1, theme.dividerDark()));
            ops.add(new RenderTree.DrawOp.Rect(x, y + 3, maxWidth, 1, theme.dividerLight()));
            return y + 6;
        }

        if (block instanceof BlockNode.Callout callout) {
            int pad = 6;
            int innerX = x + pad + 4;
            int innerW = Math.max(40, maxWidth - pad * 2 - 4);
            List<RenderTree.DrawOp> innerOps = new ArrayList<>();
            int endY = layoutBlockList(callout.children(), innerX, y + pad, innerW, font, theme, innerOps, hits);
            int boxH = Math.max(20, (endY - y) + pad);
            ops.add(new RenderTree.DrawOp.Rect(x, y, maxWidth, boxH, theme.calloutBackground(callout.type())));
            ops.add(new RenderTree.DrawOp.Rect(x, y, 3, boxH, theme.calloutAccent(callout.type())));
            ops.add(new RenderTree.DrawOp.Outline(x, y, maxWidth, boxH, theme.dividerDark()));
            ops.addAll(innerOps);
            return y + boxH;
        }

        if (block instanceof BlockNode.Table table) {
            return layoutTable(table, x, y, maxWidth, font, theme, ops, hits);
        }

        if (block instanceof BlockNode.RecipeBlock recipeBlock) {
            RecipeRenderer.Size size = RecipeRenderer.measure(recipeBlock.recipeId(), recipeBlock.scale());
            ops.add(new RenderTree.DrawOp.RecipeDraw(x, y, recipeBlock.recipeId(), recipeBlock.scale()));
            if (recipeBlock.hover() != null) {
                hits.add(new RenderTree.HitRegion(x, y, size.width(), size.height(), recipeBlock.hover(), null));
            }
            return y + size.height();
        }

        if (block instanceof BlockNode.RowBlock rowBlock) {
            int count = rowBlock.children().size();
            if (count == 0) {
                return y;
            }
            int gap = rowBlock.gap();
            int cellW = Math.max(32, (maxWidth - gap * (count - 1)) / count);
            int maxEndY = y;
            for (int i = 0; i < count; i++) {
                int cx = x + i * (cellW + gap);
                int endY = layoutBlock(rowBlock.children().get(i), cx, y, cellW, font, theme, ops, hits);
                maxEndY = Math.max(maxEndY, endY);
            }
            return maxEndY;
        }

        if (block instanceof BlockNode.ColumnBlock colBlock) {
            int curY = y;
            boolean first = true;
            for (BlockNode child : colBlock.children()) {
                if (child instanceof BlockNode.Empty) {
                    continue;
                }
                if (!first) {
                    curY += colBlock.gap();
                }
                first = false;
                curY = layoutBlock(child, x, curY, maxWidth, font, theme, ops, hits);
            }
            return curY;
        }

        if (block instanceof BlockNode.GridBlock gridBlock) {
            int cols = Math.max(1, gridBlock.cols());
            int gap = gridBlock.gap();
            int cellW = Math.max(32, (maxWidth - gap * (cols - 1)) / cols);
            int curY = y;
            int rowMaxEndY = y;
            int col = 0;
            for (BlockNode child : gridBlock.children()) {
                if (child instanceof BlockNode.Empty) {
                    continue;
                }
                int cx = x + col * (cellW + gap);
                int endY = layoutBlock(child, cx, curY, cellW, font, theme, ops, hits);
                rowMaxEndY = Math.max(rowMaxEndY, endY);
                col++;
                if (col >= cols) {
                    col = 0;
                    curY = rowMaxEndY + gap;
                    rowMaxEndY = curY;
                }
            }
            return col > 0 ? rowMaxEndY : Math.max(y, curY - gap);
        }

        if (block instanceof BlockNode.ImageBlock imageBlock) {
            int w = Math.min(maxWidth, imageBlock.width());
            int h = imageBlock.width() > maxWidth
                    ? Math.max(8, Math.round((float) imageBlock.height() * w / imageBlock.width()))
                    : imageBlock.height();
            ops.add(new RenderTree.DrawOp.ImageDraw(x, y, w, h, imageBlock.textureId()));
            if (imageBlock.hover() != null) {
                hits.add(new RenderTree.HitRegion(x, y, w, h, imageBlock.hover(), null));
            }
            return y + h;
        }

        return y;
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

    private sealed interface FlowPiece permits FlowPiece.TextPiece, FlowPiece.ItemPiece, FlowPiece.RecipePiece, FlowPiece.ImagePiece, FlowPiece.IconPiece, FlowPiece.LineBreakPiece {
        int width();
        int height();

        record TextPiece(
                String text,
                int width,
                int height,
                TextStyle style,
                int color,
                float scale,
                HoverAttachment hover,
                ClickAttachment click
        ) implements FlowPiece {
        }

        record ItemPiece(
                String itemId,
                int count,
                boolean slotFrame,
                float scale,
                int width,
                int height,
                HoverAttachment hover,
                ClickAttachment click
        ) implements FlowPiece {
        }

        record RecipePiece(
                String recipeId,
                float scale,
                int width,
                int height,
                HoverAttachment hover,
                ClickAttachment click
        ) implements FlowPiece {
        }

        record ImagePiece(
                String textureId,
                int width,
                int height,
                HoverAttachment hover,
                ClickAttachment click
        ) implements FlowPiece {
        }

        record IconPiece(
                String iconSpec,
                int size,
                int tintColor,
                HoverAttachment hover,
                ClickAttachment click
        ) implements FlowPiece {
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

            @Override
            public int width() {
                return 0;
            }

            @Override
            public int height() {
                return 0;
            }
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

            if (currentWidth > 0 && currentWidth + piece.width() > maxWidth) {
                lines.add(currentLine);
                currentLine = new ArrayList<>();
                currentWidth = 0;
                // Trim leading single space on wrapped new line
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
                    // Optical vertical alignment: vanilla 16x16 isometric block visuals sit ~1px heavier at bottom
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
                int color = span.style().colorOverride() != null
                        ? span.style().colorOverride()
                        : ((effHover != null || effClick != null) ? theme.linkColor() : defaultColor);
                emitTextTokens(span.text(), span.style(), effHover, effClick, maxWidth, font, theme, color, textScale, out);
            } else if (node instanceof InlineNode.Item item) {
                HoverAttachment effHover = item.hover() != null ? item.hover() : inheritedHover;
                ClickAttachment effClick = item.click() != null ? item.click() : inheritedClick;
                int base = item.slotFrame() ? (BASE_ITEM_SIZE + 2) : BASE_ITEM_SIZE;
                int size = Math.max(8, Math.round(base * item.scale()));
                out.add(new FlowPiece.ItemPiece(item.itemId(), item.count(), item.slotFrame(), item.scale(), size, size, effHover, effClick));
            } else if (node instanceof InlineNode.InlineRecipe recipe) {
                HoverAttachment effHover = recipe.hover() != null ? recipe.hover() : inheritedHover;
                ClickAttachment effClick = recipe.click() != null ? recipe.click() : inheritedClick;
                RecipeRenderer.Size size = RecipeRenderer.measure(recipe.recipeId(), recipe.scale());
                out.add(new FlowPiece.RecipePiece(recipe.recipeId(), recipe.scale(), size.width(), size.height(), effHover, effClick));
            } else if (node instanceof InlineNode.InlineImage img) {
                HoverAttachment effHover = img.hover() != null ? img.hover() : inheritedHover;
                ClickAttachment effClick = img.click() != null ? img.click() : inheritedClick;
                out.add(new FlowPiece.ImagePiece(img.textureId(), img.width(), img.height(), effHover, effClick));
            } else if (node instanceof InlineNode.SemanticSpan sem) {
                HoverAttachment effHover = sem.hover() != null ? sem.hover() : inheritedHover;
                ClickAttachment effClick = sem.click() != null ? sem.click() : inheritedClick;
                TokenStyle ts = theme.resolveTokenStyle(sem.styleName());
                int semColor = ts.color() != null ? ts.color() : defaultColor;
                if (ts.iconTexture() != null && !ts.iconTexture().isBlank()) {
                    out.add(new FlowPiece.IconPiece(ts.iconTexture(), 9, semColor, effHover, effClick));
                }
                List<InlineNode> styledChildren = applyTokenStyle(sem.children(), ts);
                flattenInlines(styledChildren, effHover, effClick, maxWidth, font, theme, semColor, textScale, out);
            } else if (node instanceof InlineNode.StatBadge stat) {
                HoverAttachment effHover = stat.hover() != null ? stat.hover() : inheritedHover;
                ClickAttachment effClick = stat.click() != null ? stat.click() : inheritedClick;
                TokenStyle ts = theme.resolveTokenStyle(stat.styleName());
                int statColor = ts.color() != null ? ts.color() : defaultColor;
                if (ts.iconTexture() != null && !ts.iconTexture().isBlank()) {
                    out.add(new FlowPiece.IconPiece(ts.iconTexture(), 9, statColor, effHover, effClick));
                }
                StringBuilder text = new StringBuilder();
                if (stat.showLabel() && stat.label() != null && !stat.label().isBlank()) {
                    text.append(localizeOrRaw(stat.label())).append(' ');
                }
                text.append(stat.value());
                if (stat.unit() != null && !stat.unit().isBlank()) {
                    text.append(' ').append(stat.unit());
                }
                TextStyle style = TextStyle.PLAIN.withBold(ts.bold()).withItalic(ts.italic());
                emitTextTokens(text.toString(), style, effHover, effClick, maxWidth, font, theme, statColor, textScale, out);
            } else if (node instanceof InlineNode.Group group) {
                HoverAttachment effHover = group.hover() != null ? group.hover() : inheritedHover;
                ClickAttachment effClick = group.click() != null ? group.click() : inheritedClick;
                flattenInlines(group.children(), effHover, effClick, maxWidth, font, theme, defaultColor, textScale, out);
            }
        }
    }

    /**
     * Splits text into CJK-aware wrappable tokens (words for Latin, single characters for CJK, explicit spaces).
     */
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
            // Collect ASCII/Latin word run
            int start = i;
            while (i < text.length() && !Character.isWhitespace(text.charAt(i)) && !isCjkOrBreakable(text.charAt(i))) {
                i++;
            }
            String word = text.substring(start, i);
            int w = measureStyledWidth(font, word, style, theme, textScale);
            if (w <= maxWidth) {
                out.add(new FlowPiece.TextPiece(word, Math.max(1, w), lineH, style, color, textScale, hover, click));
            } else {
                // Hard-break overly long single word (e.g. long resource IDs)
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

    private static List<InlineNode> applyTokenStyle(List<InlineNode> children, TokenStyle ts) {
        if (!ts.bold() && !ts.italic() && ts.color() == null) {
            return children;
        }
        List<InlineNode> styled = new ArrayList<>(children.size());
        for (InlineNode child : children) {
            if (child instanceof InlineNode.TextSpan span) {
                TextStyle next = span.style()
                        .withBold(span.style().bold() || ts.bold())
                        .withItalic(span.style().italic() || ts.italic());
                if (span.style().colorOverride() == null && ts.color() != null) {
                    next = next.withColor(ts.color());
                }
                styled.add(new InlineNode.TextSpan(span.text(), next, span.hover(), span.click()));
            } else {
                styled.add(child);
            }
        }
        return styled;
    }

    private static String localizeOrRaw(String key) {
        try {
            if (I18n.exists(key)) {
                return I18n.get(key);
            }
        } catch (Throwable ignored) {
            // Safe fallback outside client localization environment
        }
        return key;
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

    private static List<String> wrapPlainString(String text, int maxWidth, Font font) {
        if (text.isEmpty()) {
            return List.of("");
        }
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!cur.isEmpty() && font.width(cur.toString() + c) > maxWidth) {
                lines.add(cur.toString());
                cur.setLength(0);
            }
            cur.append(c);
        }
        if (!cur.isEmpty()) {
            lines.add(cur.toString());
        }
        return lines;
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
