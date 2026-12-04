package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.api.BlockTagFactory;
import io.github._1nsaneeee.mcmc.api.CompileContext;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.api.InlineTagFactory;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.data.VariableResolver;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.BoxStyle;
import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.NodeAttachments;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.document.syntax.CodeSyntaxHighlighter;
import io.github._1nsaneeee.mcmc.semantic.SemanticToken;
import io.github._1nsaneeee.mcmc.semantic.SemanticTokenRegistry;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.Strikethrough;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableBody;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.CustomBlock;
import org.commonmark.node.CustomNode;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Main document compiler: Markdown (CommonMark + GFM) + controlled PascalCase XML-style tags
 * -> Document IR with Fallback/ignore contract and diagnostics.
 */
public final class DocumentParser {
    private static final int MAX_INPUT_CHARS = 256_000;
    private static final Pattern RESOURCE_ID_PATTERN = Pattern.compile("^[a-z0-9_.-]+:[a-z0-9_./-]+$|^[a-z0-9_./-]+$");

    private static final List<Extension> EXTENSIONS = List.of(
            TablesExtension.create(),
            StrikethroughExtension.create()
    );

    private static final Parser MARKDOWN_PARSER = Parser.builder()
            .extensions(EXTENSIONS)
            .build();

    private final ComponentRegistry registry;
    private final Predicate<String> itemValidator;
    private final VariableStore variableStore;
    private final SemanticTokenRegistry tokenRegistry;

    public DocumentParser(ComponentRegistry registry, Predicate<String> itemValidator) {
        this(registry, itemValidator, VariableStore.EMPTY, SemanticTokenRegistry.EMPTY);
    }

    public DocumentParser(
            ComponentRegistry registry,
            Predicate<String> itemValidator,
            VariableStore variableStore,
            SemanticTokenRegistry tokenRegistry
    ) {
        this.registry = registry;
        this.itemValidator = itemValidator == null ? id -> true : itemValidator;
        this.variableStore = variableStore == null ? VariableStore.EMPTY : variableStore;
        this.tokenRegistry = tokenRegistry == null ? SemanticTokenRegistry.EMPTY : tokenRegistry;
    }

    public Document parse(String source) {
        return parse(source, "mcmc");
    }

    public Document parse(String source, String documentNamespace) {
        String normalized = source == null ? "" : source.replace("\r\n", "\n").replace('\r', '\n');
        List<Diagnostic> diagnostics = new ArrayList<>();

        if (normalized.length() > MAX_INPUT_CHARS) {
            diagnostics.add(Diagnostic.error(
                    "LIMIT_MAX_DOCUMENT_SIZE",
                    "Document length exceeded limit (" + MAX_INPUT_CHARS + " chars); truncated.",
                    SourceSpan.point(1, 1)
            ));
            normalized = normalized.substring(0, MAX_INPUT_CHARS);
        }

        String ns = (documentNamespace == null || documentNamespace.isBlank()) ? "mcmc" : documentNamespace.trim();
        CompileSession session = new CompileSession(ns, diagnostics);
        List<BlockNode> blocks = session.parseBlocks(normalized, 1);
        return new Document(sha256(ns + "\0" + normalized), blocks, diagnostics);
    }

    public static boolean isValidResourceIdFormat(String id) {
        if (id == null || id.isBlank() || id.contains("..")) {
            return false;
        }
        return RESOURCE_ID_PATTERN.matcher(id).matches();
    }

    private static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(text.hashCode());
        }
    }

    private final class CompileSession implements CompileContext {
        private final String documentNamespace;
        private final List<Diagnostic> diagnostics;
        private int recursionDepth = 0;

        private CompileSession(String documentNamespace, List<Diagnostic> diagnostics) {
            this.documentNamespace = documentNamespace;
            this.diagnostics = diagnostics;
        }

        @Override
        public String documentNamespace() {
            return this.documentNamespace;
        }

        @Override
        public void report(Diagnostic diagnostic) {
            this.diagnostics.add(diagnostic);
        }

        @Override
        public Optional<TypedValue> resolveTypedAttr(String rawAttr, SourceSpan span) {
            return VariableResolver.resolveSingleExpression(rawAttr, this.documentNamespace, variableStore, span, this::report);
        }

        @Override
        public String resolveStringAttr(String rawAttr, SourceSpan span) {
            return VariableResolver.interpolateText(rawAttr, this.documentNamespace, variableStore, span, this::report);
        }

        @Override
        public Optional<SemanticToken> resolveSemanticToken(String tokenId) {
            return tokenRegistry.get(tokenId, this.documentNamespace);
        }

        @Override
        public NodeAttachments resolveProperties(TagNode.Element element) {
            return registry.resolveProperties(element, this);
        }

        @Override
        public boolean isKnownItemId(String itemId) {
            return itemValidator.test(itemId);
        }

        @Override
        public boolean isValidResourceId(String resourceId) {
            return isValidResourceIdFormat(resourceId);
        }

        @Override
        public List<BlockNode> parseBlocks(String markdownFragment, int baseLine) {
            if (markdownFragment == null || markdownFragment.isBlank()) {
                return List.of();
            }
            if (++recursionDepth > ControlledTagParser.MAX_DEPTH) {
                report(Diagnostic.error("LIMIT_MAX_DEPTH", "Exceeded maximum document compilation nesting depth.", SourceSpan.point(baseLine, 1)));
                recursionDepth--;
                return List.of();
            }
            try {
                List<BlockNode> result = new ArrayList<>();
                List<TopLevelSegment> segments = splitTopLevelSegments(markdownFragment, baseLine);
                for (TopLevelSegment seg : segments) {
                    if (seg.isBlockTag()) {
                        ControlledTagParser tagParser = new ControlledTagParser(seg.content(), seg.startLine(), diagnostics);
                        for (TagNode node : tagParser.parseAll()) {
                            if (node instanceof TagNode.Element el) {
                                resolveBlockElement(el, result);
                            } else if (node instanceof TagNode.Text text && !text.content().isBlank()) {
                                result.addAll(parsePureMarkdown(text.content(), text.span().startLine()));
                            }
                        }
                    } else {
                        result.addAll(parsePureMarkdown(seg.content(), seg.startLine()));
                    }
                }
                return result;
            } finally {
                recursionDepth--;
            }
        }

        @Override
        public List<InlineNode> parseInlines(String markdownFragment, int baseLine, TextStyle baseStyle) {
            if (markdownFragment == null || markdownFragment.isEmpty()) {
                return List.of();
            }
            Node mdRoot = MARKDOWN_PARSER.parse(markdownFragment);
            List<InlineNode> out = new ArrayList<>();
            for (Node child = mdRoot.getFirstChild(); child != null; child = child.getNext()) {
                if (child instanceof Paragraph p) {
                    collectInlines(p, baseStyle, baseLine, out);
                } else if (child instanceof HtmlBlock htmlBlock) {
                    ControlledTagParser tagParser = new ControlledTagParser(htmlBlock.getLiteral(), baseLine, diagnostics);
                    out.addAll(compileTagChildrenAsInlines(tagParser.parseAll(), baseStyle));
                } else {
                    collectInlines(child, baseStyle, baseLine, out);
                }
            }
            return out;
        }

        @Override
        public List<InlineNode> compileTagChildrenAsInlines(List<TagNode> children, TextStyle baseStyle) {
            List<InlineNode> out = new ArrayList<>();
            for (TagNode child : children) {
                if (child instanceof TagNode.Text text) {
                    if (!text.content().isEmpty()) {
                        out.addAll(parseInlines(text.content(), text.span().startLine(), baseStyle));
                    }
                } else if (child instanceof TagNode.Element el) {
                    resolveInlineElement(el, baseStyle, out);
                }
            }
            return out;
        }

        @Override
        public List<BlockNode> compileTagChildrenAsBlocks(List<TagNode> children) {
            StringBuilder mdBuf = new StringBuilder();
            int mdStartLine = 1;
            List<BlockNode> out = new ArrayList<>();

            for (TagNode child : children) {
                if (child instanceof TagNode.Text text) {
                    if (mdBuf.isEmpty()) {
                        mdStartLine = text.span().startLine();
                    }
                    mdBuf.append(text.content());
                } else if (child instanceof TagNode.Element el) {
                    boolean hasBlockFactory = registry.getBlockFactory(el.name()).isPresent();
                    if (hasBlockFactory && mdBuf.toString().isBlank()) {
                        mdBuf.setLength(0);
                        resolveBlockElement(el, out);
                    } else if (hasBlockFactory) {
                        out.addAll(parseBlocks(mdBuf.toString(), mdStartLine));
                        mdBuf.setLength(0);
                        resolveBlockElement(el, out);
                    } else {
                        // Inline tag inside a block container -> preserve inline inside flow
                        if (!mdBuf.toString().isBlank()) {
                            List<InlineNode> inlines = new ArrayList<>(parseInlines(mdBuf.toString(), mdStartLine, TextStyle.PLAIN));
                            mdBuf.setLength(0);
                            resolveInlineElement(el, TextStyle.PLAIN, inlines);
                            if (!inlines.isEmpty()) {
                                out.add(BlockNode.Flow.paragraph(inlines));
                            }
                        } else {
                            mdBuf.setLength(0);
                            List<InlineNode> inlines = new ArrayList<>();
                            resolveInlineElement(el, TextStyle.PLAIN, inlines);
                            if (!inlines.isEmpty()) {
                                out.add(BlockNode.Flow.paragraph(inlines));
                            }
                        }
                    }
                }
            }

            if (!mdBuf.toString().isBlank()) {
                out.addAll(parseBlocks(mdBuf.toString(), mdStartLine));
            }
            return out;
        }

        private List<BlockNode> parsePureMarkdown(String md, int baseLine) {
            if (md.isBlank()) {
                return List.of();
            }
            Node root = MARKDOWN_PARSER.parse(md);
            List<BlockNode> out = new ArrayList<>();
            for (Node child = root.getFirstChild(); child != null; child = child.getNext()) {
                convertBlockNode(child, baseLine, out);
            }
            return out;
        }

        private void convertBlockNode(Node node, int baseLine, List<BlockNode> out) {
            if (node instanceof Heading heading) {
                List<InlineNode> inlines = new ArrayList<>();
                collectInlines(heading, TextStyle.PLAIN.withBold(true), baseLine, inlines);
                out.add(BlockNode.Flow.heading(heading.getLevel(), inlines));
            } else if (node instanceof Paragraph paragraph) {
                List<InlineNode> inlines = new ArrayList<>();
                collectInlines(paragraph, TextStyle.PLAIN, baseLine, inlines);
                if (!inlines.isEmpty()) {
                    out.add(BlockNode.Flow.paragraph(inlines));
                }
            } else if (node instanceof BulletList bulletList) {
                out.add(lowerListBlock(bulletList, false, 1, baseLine));
            } else if (node instanceof OrderedList orderedList) {
                int start = orderedList.getMarkerStartNumber() != null ? orderedList.getMarkerStartNumber() : 1;
                out.add(lowerListBlock(orderedList, true, start, baseLine));
            } else if (node instanceof BlockQuote quote) {
                List<BlockNode> children = new ArrayList<>();
                for (Node c = quote.getFirstChild(); c != null; c = c.getNext()) {
                    convertBlockNode(c, baseLine, children);
                }
                out.add(new BlockNode.Box(BoxStyle.blockQuote(), children));
            } else if (node instanceof FencedCodeBlock fenced) {
                out.add(lowerCodeBlock(fenced.getInfo() == null ? "" : fenced.getInfo(), fenced.getLiteral()));
            } else if (node instanceof IndentedCodeBlock indented) {
                out.add(lowerCodeBlock("", indented.getLiteral()));
            } else if (node instanceof ThematicBreak) {
                out.add(new BlockNode.Box(BoxStyle.divider(), List.of()));
            } else if (node instanceof CustomBlock custom && custom instanceof TableBlock tableBlock) {
                out.add(lowerTable(tableBlock, baseLine));
            } else if (node instanceof HtmlBlock htmlBlock) {
                ControlledTagParser tagParser = new ControlledTagParser(htmlBlock.getLiteral(), baseLine, diagnostics);
                for (TagNode tn : tagParser.parseAll()) {
                    if (tn instanceof TagNode.Element el) {
                        resolveBlockElement(el, out);
                    }
                }
            }
        }

        /**
         * Lowers BulletList / OrderedList purely into Flex(VERTICAL) of Flex(HORIZONTAL, alignFirstLineBaseline=true).
         */
        private BlockNode.Flex lowerListBlock(Node listNode, boolean ordered, int startNumber, int baseLine) {
            List<BlockNode.Flex.FlexChild> rows = new ArrayList<>();
            int idx = startNumber;
            for (Node item = listNode.getFirstChild(); item != null; item = item.getNext()) {
                if (item instanceof ListItem li) {
                    List<BlockNode> itemBlocks = new ArrayList<>();
                    for (Node c = li.getFirstChild(); c != null; c = c.getNext()) {
                        convertBlockNode(c, baseLine, itemBlocks);
                    }
                    String marker = ordered ? (idx++ + ".") : "\u2022";
                    BlockNode markerFlow = new BlockNode.Flow(
                            List.of(new InlineNode.TextSpan(marker, TextStyle.PLAIN, "muted", null, null)),
                            "muted", 1.0f, false, false
                    );
                    BlockNode body = itemBlocks.size() == 1 ? itemBlocks.getFirst() : BlockNode.Flex.column(4, itemBlocks);
                    BlockNode.Flex row = new BlockNode.Flex(
                            BlockNode.Flex.Axis.HORIZONTAL,
                            0,
                            List.of(
                                    new BlockNode.Flex.FlexChild(markerFlow, 14),
                                    new BlockNode.Flex.FlexChild(body, 0)
                            ),
                            true
                    );
                    rows.add(new BlockNode.Flex.FlexChild(row));
                }
            }
            return new BlockNode.Flex(BlockNode.Flex.Axis.VERTICAL, 3, rows, false);
        }

        /**
         * Lowers a fenced/indented code block purely into Box + Flex(header with Copy Box) + divider Box + highlighted Flow.
         */
        private BlockNode.Box lowerCodeBlock(String info, String rawLiteral) {
            String lang = CodeSyntaxHighlighter.normalizeLanguage(info);
            String literal = rawLiteral == null ? "" : rawLiteral.stripTrailing();

            // Header bar: left language label + right Copy button Box
            BlockNode langNode = new BlockNode.Flow(
                    lang.isEmpty()
                            ? List.of()
                            : List.of(new InlineNode.TextSpan(lang.toUpperCase(java.util.Locale.ROOT), TextStyle.PLAIN, "muted", null, null)),
                    "muted", 1.0f, false, false
            );
            BlockNode copyBtn = new BlockNode.Box(
                    new BoxStyle("table.header", "code.border", null, 0, 1, 4, 1, 4, 11),
                    List.of(BlockNode.Flow.paragraph(List.of(new InlineNode.TextSpan("Copy", TextStyle.PLAIN)))),
                    new HoverAttachment.TextTooltip("复制代码"),
                    new ClickAttachment.CopyText(literal)
            );
            BlockNode header = new BlockNode.Flex(
                    BlockNode.Flex.Axis.HORIZONTAL,
                    4,
                    List.of(
                            new BlockNode.Flex.FlexChild(langNode, 0),
                            new BlockNode.Flex.FlexChild(copyBtn, 32)
                    ),
                    false
            );
            BlockNode divider = new BlockNode.Box(new BoxStyle("code.border", null, null, 0, 0, 0, 0, 0, 1), List.of());

            // Highlighted code lines lowered into atomic TextSpan + HardBreak Flow
            List<InlineNode> codeInlines = new ArrayList<>();
            String[] lines = literal.isEmpty() ? new String[]{""} : literal.split("\n", -1);
            TextStyle codeStyle = TextStyle.PLAIN.withCode(true);
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) {
                    codeInlines.add(InlineNode.HardBreak.INSTANCE);
                }
                for (CodeSyntaxHighlighter.Token tok : CodeSyntaxHighlighter.tokenizeLine(lang, lines[i])) {
                    String colorRef = "syntax." + tok.kind().name().toLowerCase(java.util.Locale.ROOT);
                    codeInlines.add(new InlineNode.TextSpan(tok.text(), codeStyle, colorRef, null, null));
                }
            }
            BlockNode codeFlow = new BlockNode.Flow(codeInlines, "syntax.plain", 1.0f, false, false);

            return new BlockNode.Box(
                    new BoxStyle("code.bg", "code.border", null, 0, 4, 5, 5, 5, 0),
                    List.of(header, divider, codeFlow)
            );
        }

        /**
         * Lowers GFM TableBlock into unified Grid(cols, gap=0, drawTableLines=true, headerRowCount, cellFlows).
         */
        private BlockNode.Grid lowerTable(TableBlock tableBlock, int baseLine) {
            List<List<BlockNode>> headerRows = new ArrayList<>();
            List<List<BlockNode>> bodyRows = new ArrayList<>();
            int cols = 0;
            for (Node section = tableBlock.getFirstChild(); section != null; section = section.getNext()) {
                boolean isHeader = section instanceof TableHead;
                if (isHeader || section instanceof TableBody) {
                    for (Node rowNode = section.getFirstChild(); rowNode != null; rowNode = rowNode.getNext()) {
                        if (rowNode instanceof TableRow row) {
                            List<BlockNode> cells = new ArrayList<>();
                            for (Node cellNode = row.getFirstChild(); cellNode != null; cellNode = cellNode.getNext()) {
                                if (cellNode instanceof TableCell cell) {
                                    List<InlineNode> cellInlines = new ArrayList<>();
                                    collectInlines(cell, isHeader ? TextStyle.PLAIN.withBold(true) : TextStyle.PLAIN, baseLine, cellInlines);
                                    cells.add(BlockNode.Flow.paragraph(cellInlines));
                                }
                            }
                            cols = Math.max(cols, cells.size());
                            if (isHeader) {
                                headerRows.add(cells);
                            } else {
                                bodyRows.add(cells);
                            }
                        }
                    }
                }
            }
            int safeCols = Math.max(1, cols);
            List<BlockNode> flatCells = new ArrayList<>();
            for (List<BlockNode> row : headerRows) {
                appendPaddedRow(row, safeCols, flatCells);
            }
            for (List<BlockNode> row : bodyRows) {
                appendPaddedRow(row, safeCols, flatCells);
            }
            return new BlockNode.Grid(safeCols, 0, true, headerRows.size(), flatCells);
        }

        private static void appendPaddedRow(List<BlockNode> row, int cols, List<BlockNode> out) {
            for (int c = 0; c < cols; c++) {
                out.add(c < row.size() ? row.get(c) : BlockNode.Flow.paragraph(List.of()));
            }
        }

        private void collectInlines(Node container, TextStyle baseStyle, int baseLine, List<InlineNode> out) {
            // Reconstruct raw inline stream when HtmlInline tokens exist so controlled XML tags (including nested ones
            // like <Tooltip><Trigger>...</Trigger><Content>...</Content></Tooltip>) are parsed structurally.
            if (containsHtmlInline(container)) {
                String raw = serializeInlineContainer(container);
                ControlledTagParser tagParser = new ControlledTagParser(raw, baseLine, diagnostics);
                for (TagNode tn : tagParser.parseAll()) {
                    if (tn instanceof TagNode.Text text) {
                        if (!text.content().isEmpty()) {
                            collectMarkdownOnlyInlines(text.content(), baseStyle, baseLine, out);
                        }
                    } else if (tn instanceof TagNode.Element el) {
                        resolveInlineElement(el, baseStyle, out);
                    }
                }
                return;
            }
            walkPureMarkdownInlines(container, baseStyle, null, out);
        }

        private void collectMarkdownOnlyInlines(String fragment, TextStyle baseStyle, int baseLine, List<InlineNode> out) {
            Node root = MARKDOWN_PARSER.parse(fragment);
            for (Node child = root.getFirstChild(); child != null; child = child.getNext()) {
                walkPureMarkdownInlines(child, baseStyle, null, out);
            }
        }

        private void walkPureMarkdownInlines(Node parent, TextStyle style, ClickAttachment click, List<InlineNode> out) {
            for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
                if (child instanceof Text text) {
                    // Interpolate {{ pack.* }} AFTER Markdown/tag parsing so variable text can never inject new tags.
                    String resolvedText = VariableResolver.interpolateText(
                            text.getLiteral(),
                            this.documentNamespace,
                            variableStore,
                            SourceSpan.UNKNOWN,
                            this::report
                    );
                    out.add(new InlineNode.TextSpan(resolvedText, style, null, click));
                } else if (child instanceof StrongEmphasis) {
                    walkPureMarkdownInlines(child, style.withBold(true), click, out);
                } else if (child instanceof Emphasis) {
                    walkPureMarkdownInlines(child, style.withItalic(true), click, out);
                } else if (child instanceof CustomNode && child instanceof Strikethrough) {
                    walkPureMarkdownInlines(child, style.withStrikethrough(true), click, out);
                } else if (child instanceof Code code) {
                    out.add(new InlineNode.TextSpan(code.getLiteral(), style.withCode(true), null, click));
                } else if (child instanceof SoftLineBreak) {
                    out.add(InlineNode.SoftBreak.INSTANCE);
                } else if (child instanceof HardLineBreak) {
                    out.add(InlineNode.HardBreak.INSTANCE);
                } else if (child instanceof Link link) {
                    String dest = link.getDestination();
                    ClickAttachment linkClick = (dest != null && !dest.isBlank() && !dest.startsWith("http://") && !dest.startsWith("https://"))
                            ? new ClickAttachment.DocumentLink(dest)
                            : click;
                    walkPureMarkdownInlines(child, style.withUnderline(true), linkClick, out);
                } else if (child instanceof HtmlInline htmlInline) {
                    // Fallback safety: ignore disallowed lowercase HTML
                    report(Diagnostic.warn("IGNORED_RAW_HTML", "Raw HTML token ignored: " + htmlInline.getLiteral(), SourceSpan.UNKNOWN));
                } else {
                    walkPureMarkdownInlines(child, style, click, out);
                }
            }
        }

        private boolean containsHtmlInline(Node container) {
            boolean[] found = {false};
            container.accept(new AbstractVisitor() {
                @Override
                public void visit(HtmlInline htmlInline) {
                    found[0] = true;
                }
            });
            return found[0];
        }

        private String serializeInlineContainer(Node container) {
            StringBuilder sb = new StringBuilder();
            appendSerializedInlines(container, sb);
            return sb.toString();
        }

        private void appendSerializedInlines(Node parent, StringBuilder sb) {
            for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
                if (child instanceof Text text) {
                    sb.append(text.getLiteral());
                } else if (child instanceof HtmlInline htmlInline) {
                    sb.append(htmlInline.getLiteral());
                } else if (child instanceof StrongEmphasis) {
                    sb.append("**");
                    appendSerializedInlines(child, sb);
                    sb.append("**");
                } else if (child instanceof Emphasis) {
                    sb.append("*");
                    appendSerializedInlines(child, sb);
                    sb.append("*");
                } else if (child instanceof CustomNode && child instanceof Strikethrough) {
                    sb.append("~~");
                    appendSerializedInlines(child, sb);
                    sb.append("~~");
                } else if (child instanceof Code code) {
                    sb.append('`').append(code.getLiteral()).append('`');
                } else if (child instanceof SoftLineBreak) {
                    sb.append('\n');
                } else if (child instanceof HardLineBreak) {
                    sb.append("  \n");
                } else if (child instanceof Link link) {
                    sb.append('[');
                    appendSerializedInlines(child, sb);
                    sb.append("](").append(link.getDestination() == null ? "" : link.getDestination()).append(')');
                } else {
                    appendSerializedInlines(child, sb);
                }
            }
        }

        private void resolveBlockElement(TagNode.Element el, List<BlockNode> out) {
            Optional<BlockTagFactory> factoryOpt = registry.getBlockFactory(el.name());
            if (factoryOpt.isPresent()) {
                try {
                    Optional<BlockNode> created = factoryOpt.get().create(el, this);
                    if (created.isPresent()) {
                        BlockNode node = created.get();
                        if (!(node instanceof BlockNode.Empty)) {
                            out.add(node);
                        }
                        return;
                    }
                } catch (RuntimeException ex) {
                    report(Diagnostic.error("COMPONENT_RUNTIME_ERROR", "Component <" + el.name() + "> failed: " + ex.getMessage(), el.span()));
                }
            } else {
                // If an inline-only tag appears standalone on a line (e.g. <Item ... />), try inline resolution
                Optional<InlineTagFactory> inlineFactoryOpt = registry.getInlineFactory(el.name());
                if (inlineFactoryOpt.isPresent()) {
                    List<InlineNode> inlines = new ArrayList<>();
                    resolveInlineElement(el, TextStyle.PLAIN, inlines);
                    if (!inlines.isEmpty()) {
                        out.add(BlockNode.Flow.paragraph(inlines));
                    }
                    return;
                }
                report(Diagnostic.warn("UNKNOWN_COMPONENT", "Unregistered component tag <" + el.name() + ">.", el.span()));
            }

            // Fallback / Ignore contract: render <Fallback> child if present; otherwise ignore completely (0 space).
            TagNode.Element fallback = el.findDirectChild("Fallback");
            if (fallback != null) {
                if (fallback.rawInnerText() != null && !fallback.rawInnerText().isBlank()) {
                    out.addAll(parseBlocks(fallback.rawInnerText(), fallback.span().startLine()));
                } else {
                    out.addAll(compileTagChildrenAsBlocks(fallback.children()));
                }
            }
        }

        private void resolveInlineElement(TagNode.Element el, TextStyle style, List<InlineNode> out) {
            Optional<InlineTagFactory> factoryOpt = registry.getInlineFactory(el.name());
            if (factoryOpt.isPresent()) {
                try {
                    Optional<InlineNode> created = factoryOpt.get().create(el, style, this);
                    if (created.isPresent()) {
                        out.add(created.get());
                        return;
                    }
                } catch (RuntimeException ex) {
                    report(Diagnostic.error("COMPONENT_RUNTIME_ERROR", "Inline component <" + el.name() + "> failed: " + ex.getMessage(), el.span()));
                }
            } else {
                report(Diagnostic.warn("UNKNOWN_COMPONENT", "Unregistered inline component tag <" + el.name() + ">.", el.span()));
            }

            // Fallback / Ignore contract
            TagNode.Element fallback = el.findDirectChild("Fallback");
            if (fallback != null) {
                out.addAll(compileTagChildrenAsInlines(fallback.children(), style));
            }
        }
    }

    private record TopLevelSegment(boolean isBlockTag, int startLine, String content) {
    }

    /**
     * Splits top-level document into pure Markdown chunks and standalone block-level controlled tags
     * (respecting fenced code blocks so tags inside ```...``` stay literal code).
     */
    private List<TopLevelSegment> splitTopLevelSegments(String text, int baseLine) {
        String[] lines = text.split("\n", -1);
        List<TopLevelSegment> segments = new ArrayList<>();
        StringBuilder mdBuf = new StringBuilder();
        int mdStartLine = baseLine;
        boolean inFence = false;
        String fenceMarker = null;

        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            String trimmed = line.trim();

            // Track fenced code blocks
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                String marker = trimmed.substring(0, 3);
                if (!inFence) {
                    inFence = true;
                    fenceMarker = marker;
                } else if (marker.equals(fenceMarker)) {
                    inFence = false;
                    fenceMarker = null;
                }
                if (mdBuf.isEmpty()) {
                    mdStartLine = baseLine + i;
                }
                mdBuf.append(line).append('\n');
                i++;
                continue;
            }

            if (!inFence && isStandaloneBlockTagStart(trimmed)) {
                String tagName = extractOpeningTagName(trimmed);
                if (tagName != null) {
                    boolean singleLineSelfClosing = trimmed.endsWith("/>") && countTagDepthDelta(trimmed, tagName) == 0;
                    boolean singleLineComplete = !singleLineSelfClosing && trimmed.contains("</" + tagName + ">") && countTagDepthDelta(trimmed, tagName) == 0;
                    boolean isBlockCandidate = singleLineSelfClosing || singleLineComplete || isMultiLineOpening(trimmed);

                    // Only split out as a block segment when the entire line is a block tag (no trailing prose)
                    if (isBlockCandidate && isPureTagLine(trimmed, tagName, singleLineSelfClosing, singleLineComplete)) {
                        if (!mdBuf.isEmpty()) {
                            segments.add(new TopLevelSegment(false, mdStartLine, mdBuf.toString()));
                            mdBuf.setLength(0);
                        }
                        int tagStartLine = baseLine + i;
                        if (singleLineSelfClosing || singleLineComplete) {
                            segments.add(new TopLevelSegment(true, tagStartLine, line));
                            i++;
                            continue;
                        }
                        StringBuilder tagBuf = new StringBuilder();
                        int depth = 0;
                        boolean innerFence = false;
                        while (i < lines.length) {
                            String cur = lines[i];
                            String curTrim = cur.trim();
                            tagBuf.append(cur).append('\n');
                            if (curTrim.startsWith("```") || curTrim.startsWith("~~~")) {
                                innerFence = !innerFence;
                            } else if (!innerFence) {
                                depth += countTagDepthDelta(cur, tagName);
                            }
                            i++;
                            if (depth <= 0) {
                                break;
                            }
                        }
                        segments.add(new TopLevelSegment(true, tagStartLine, tagBuf.toString()));
                        continue;
                    }
                }
            }

            if (mdBuf.isEmpty()) {
                mdStartLine = baseLine + i;
            }
            mdBuf.append(line).append('\n');
            i++;
        }

        if (!mdBuf.isEmpty()) {
            segments.add(new TopLevelSegment(false, mdStartLine, mdBuf.toString()));
        }
        return segments;
    }

    private static boolean isStandaloneBlockTagStart(String trimmed) {
        return trimmed.length() >= 3 && trimmed.charAt(0) == '<' && Character.isUpperCase(trimmed.charAt(1));
    }

    private static String extractOpeningTagName(String trimmed) {
        int j = 1;
        while (j < trimmed.length()) {
            char c = trimmed.charAt(j);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == ':') {
                j++;
            } else {
                break;
            }
        }
        String name = trimmed.substring(1, j);
        return ControlledTagParser.isControlledTagName(name) ? name : null;
    }

    private static boolean isMultiLineOpening(String trimmed) {
        return trimmed.endsWith(">") && !trimmed.endsWith("/>");
    }

    private static boolean isPureTagLine(String trimmed, String tagName, boolean selfClosing, boolean singleLineComplete) {
        if (selfClosing) {
            return trimmed.indexOf('>') == trimmed.length() - 1;
        }
        if (singleLineComplete) {
            return trimmed.endsWith("</" + tagName + ">");
        }
        return trimmed.indexOf('>') == trimmed.length() - 1;
    }

    private static int countTagDepthDelta(String line, String tagName) {
        String stripped = stripInlineCodeSpans(line);
        int delta = 0;
        String openPrefix = "<" + tagName;
        String closeToken = "</" + tagName + ">";
        int idx = 0;
        while ((idx = stripped.indexOf(openPrefix, idx)) >= 0) {
            int after = idx + openPrefix.length();
            if (after < stripped.length()) {
                char next = stripped.charAt(after);
                if (Character.isWhitespace(next) || next == '>' || next == '/') {
                    int gt = stripped.indexOf('>', after);
                    if (gt > 0 && stripped.charAt(gt - 1) != '/') {
                        delta++;
                    }
                }
            }
            idx = after;
        }
        idx = 0;
        while ((idx = stripped.indexOf(closeToken, idx)) >= 0) {
            delta--;
            idx += closeToken.length();
        }
        return delta;
    }

    private static String stripInlineCodeSpans(String line) {
        if (line.indexOf('`') < 0) {
            return line;
        }
        StringBuilder sb = new StringBuilder(line.length());
        int i = 0;
        while (i < line.length()) {
            if (line.charAt(i) == '`') {
                int ticks = 0;
                while (i < line.length() && line.charAt(i) == '`') {
                    ticks++;
                    i++;
                }
                while (i < line.length()) {
                    if (line.charAt(i) == '`') {
                        int closeTicks = 0;
                        while (i < line.length() && line.charAt(i) == '`') {
                            closeTicks++;
                            i++;
                        }
                        if (closeTicks == ticks) {
                            break;
                        }
                    } else {
                        i++;
                    }
                }
            } else {
                sb.append(line.charAt(i++));
            }
        }
        return sb.toString();
    }
}
