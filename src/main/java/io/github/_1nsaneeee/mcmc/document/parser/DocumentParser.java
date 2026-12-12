package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.api.BlockTagFactory;
import io.github._1nsaneeee.mcmc.api.CompileContext;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.api.InlineTagFactory;
import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.data.TagPresetRegistry;
import io.github._1nsaneeee.mcmc.data.ItemContextData;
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
import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.Strikethrough;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableBody;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.ext.gfm.tables.TablesExtension;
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
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Main document compiler: Markdown (CommonMark + GFM) + controlled PascalCase XML-style tags
 * -> Document IR with Fallback/ignore contract and diagnostics.
 */
public final class DocumentParser {
    private static final int MAX_INPUT_CHARS = 256_000;
    static final int MAX_INCLUDES = 64;
    static final int MAX_INCLUDE_DEPTH = 4;
    private static final Pattern RESOURCE_ID_PATTERN = Pattern.compile("^[a-z0-9_.-]+:[a-z0-9_./-]+$|^[a-z0-9_./-]+$");

    private static final List<Extension> EXTENSIONS = List.of(
            TablesExtension.create(),
            StrikethroughExtension.create()
    );

    private static final Parser MARKDOWN_PARSER = Parser.builder()
            .extensions(EXTENSIONS)
            .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES)
            .customInlineContentParserFactory(new MarkupInlineParser())
            .maxOpenBlockParsers(64)
            .maxInlineNesting(64)
            .build();

    private final ComponentRegistry registry;
    private final Predicate<String> itemValidator;
    private final VariableStore variableStore;
    private final TagPresetRegistry tagPresets;
    private final Function<String, Optional<String>> templates;
    private final Locale locale;
    private final UnaryOperator<String> translator;

    public DocumentParser(ComponentRegistry registry, Predicate<String> itemValidator) {
        this(registry, itemValidator, VariableStore.EMPTY);
    }

    public DocumentParser(
            ComponentRegistry registry,
            Predicate<String> itemValidator,
            VariableStore variableStore
    ) {
        this(registry, itemValidator, variableStore, id -> Optional.empty());
    }

    public DocumentParser(
            ComponentRegistry registry,
            Predicate<String> itemValidator,
            VariableStore variableStore,
            Function<String, Optional<String>> templates
    ) {
        this(registry, itemValidator, variableStore, TagPresetRegistry.EMPTY, templates, Locale.ROOT, UnaryOperator.identity());
    }

    public DocumentParser(
            ComponentRegistry registry, Predicate<String> itemValidator,
            VariableStore variableStore,
            Function<String, Optional<String>> templates, Locale locale, UnaryOperator<String> translator
    ) {
        this(registry, itemValidator, variableStore, TagPresetRegistry.EMPTY, templates, locale, translator);
    }

    public DocumentParser(
            ComponentRegistry registry, Predicate<String> itemValidator,
            VariableStore variableStore, TagPresetRegistry tagPresets,
            Function<String, Optional<String>> templates, Locale locale, UnaryOperator<String> translator
    ) {
        this.registry = registry;
        this.itemValidator = itemValidator == null ? id -> true : itemValidator;
        this.variableStore = variableStore == null ? VariableStore.EMPTY : variableStore;
        this.tagPresets = tagPresets == null ? TagPresetRegistry.EMPTY : tagPresets;
        this.templates = templates;
        this.locale = locale;
        this.translator = translator;
    }

    public Document parse(String source) {
        return parse(source, "markup");
    }

    public Document parse(String source, String documentNamespace) {
        return parse(source, documentNamespace, Map.of());
    }

    public Document parse(String source, String documentNamespace, Map<String, TypedValue> itemVariables) {
        return parse(source, documentNamespace, itemVariables, null);
    }

    public Document parse(String source, String documentNamespace, Map<String, TypedValue> itemVariables,
                          PreviewDiagnostics preview) {
        String normalized = source == null ? "" : source.replace("\r\n", "\n").replace('\r', '\n');
        List<Diagnostic> diagnostics = preview == null ? new ArrayList<>() : new ArrayList<>() {
            @Override public boolean add(Diagnostic diagnostic) {
                preview.report(diagnostic);
                return super.add(diagnostic);
            }
        };

        if (normalized.length() > MAX_INPUT_CHARS) {
            diagnostics.add(Diagnostic.error(
                    "LIMIT_MAX_DOCUMENT_SIZE",
                    "Document length exceeded limit (" + MAX_INPUT_CHARS + " chars); truncated.",
                    SourceSpan.point(1, 1)
            ));
            normalized = normalized.substring(0, MAX_INPUT_CHARS);
        }

        String ns = (documentNamespace == null || documentNamespace.isBlank()) ? "markup" : documentNamespace.trim();
        CompileSession session = new CompileSession(ns, diagnostics, Map.copyOf(itemVariables), preview);
        List<BlockNode> blocks = session.parseBlocks(normalized, 1);
        if (preview != null) preview.finishInspection();
        return new Document(sha256(ns + "\0" + locale.toLanguageTag() + "\0" + new TreeMap<>(itemVariables)
                + "\0" + normalized + session.dependencies), blocks, diagnostics);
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
        private String documentNamespace;
        private final List<Diagnostic> diagnostics;
        private final Map<String, TypedValue> itemVariables;
        private Map<String, TypedValue> parameters = Map.of();
        private final ArrayDeque<String> includeStack = new ArrayDeque<>();
        private final StringBuilder dependencies = new StringBuilder();
        private record Fragment(String body, int line) {}
        private record Slots(Map<String, Fragment> fills, String namespace, Map<String, TypedValue> params,
                             Slots parent, String source, Map<String, TypedValue> locals) {}
        private Slots slots;
        private Map<String, TypedValue> locals = Map.of();
        private int iterations;
        private int includes;
        private int includedChars;
        private int compiledTags;
        private int recursionDepth = 0;

        private final PreviewDiagnostics preview;

        private CompileSession(String documentNamespace, List<Diagnostic> diagnostics, Map<String, TypedValue> itemVariables,
                               PreviewDiagnostics preview) {
            this.preview = preview;
            this.documentNamespace = documentNamespace;
            this.diagnostics = diagnostics;
            this.itemVariables = itemVariables;
        }

        @Override
        public String documentNamespace() {
            return this.documentNamespace;
        }

        @Override
        public void report(Diagnostic diagnostic) {
            if (includeStack.isEmpty()) {
                this.diagnostics.add(diagnostic);
            } else {
                this.diagnostics.add(new Diagnostic(diagnostic.severity(), diagnostic.code(),
                        includeStack.peek() + ": " + diagnostic.message(), diagnostic.span()));
            }
        }

        @Override
        public Optional<TypedValue> resolveTypedAttr(String rawAttr, SourceSpan span) {
            return VariableResolver.resolveSingleExpression(rawAttr, this.documentNamespace, this::lookupVariable, span, this::report);
        }

        @Override
        public String resolveStringAttr(String rawAttr, SourceSpan span) {
            return VariableResolver.interpolateText(rawAttr, this.documentNamespace, this::lookupVariable, span, this::report);
        }

        @Override
        public Optional<TypedValue> lookupVariable(String expression) {
            if (expression == null || expression.isBlank()) {
                return Optional.empty();
            }
            String trimmed = expression.trim();
            if (locals.containsKey(trimmed)) return Optional.of(locals.get(trimmed));
            if (trimmed.startsWith("item.") || trimmed.startsWith("quest.") || trimmed.startsWith("custom.")) {
                return Optional.ofNullable(itemVariables.get(trimmed));
            }
            if (trimmed.startsWith("param.")) {
                return Optional.ofNullable(parameters.get(trimmed));
            }
            TypedValue runtimeGlobal = McmcDocumentApi.runtimeGlobalsFor(documentNamespace).get(trimmed);
            if (runtimeGlobal != null) {
                return Optional.of(runtimeGlobal);
            }
            return variableStore.resolve(documentNamespace, trimmed);
        }

        @Override
        public List<BlockNode> expandTemplate(String templateRef, Map<String, String> rawParams, SourceSpan span) {
            if (templateRef == null || templateRef.isBlank()) {
                return List.of();
            }
            Map<String, String> attrs = new java.util.LinkedHashMap<>();
            attrs.put("src", templateRef);
            if (rawParams != null) {
                rawParams.forEach((k, v) -> {
                    if (k != null && !k.equals("src") && v != null) {
                        attrs.put(k, v);
                    }
                });
            }
            TagNode.Element synthetic = new TagNode.Element("Include", attrs, List.of(), "", true, span);
            return expandTemplate(synthetic, true);
        }

        @Override
        public Locale locale() {
            return locale;
        }

        @Override
        public String translate(String key) {
            return translator.apply(key);
        }

        @Override
        public NodeAttachments resolveProperties(TagNode.Element element) {
            var attachments = registry.resolveProperties(element, this);
            inspectAttachments(attachments.click(), attachments.hover(), element.span());
            return attachments;
        }

        private void inspectAttachments(ClickAttachment click, HoverAttachment hover, SourceSpan span) {
            if (preview == null) return;
            if (click instanceof ClickAttachment.DocumentLink link) preview.reference("LINK", link.target(), span);
            if (hover instanceof HoverAttachment.RecipeTooltip recipe) preview.reference("RECIPE", recipe.recipeId(), span);
            if (hover instanceof HoverAttachment.ItemTooltip item && !InlineNode.Item.SELF.equals(item.itemId())) {
                preview.reference("ITEM", item.itemId(), span);
            }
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
                        ControlledTagParser tagParser = new ControlledTagParser(seg.content(), seg.startLine(), diagnostics).trace(preview);
                        result.addAll(compileTagChildrenAsBlocks(tagParser.parseAll()));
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
                    SourceSpan span = markdownSpan(htmlBlock, baseLine);
                    ControlledTagParser tagParser = new ControlledTagParser(htmlBlock.getLiteral(), span.startLine(), span.startColumn(), diagnostics).trace(preview);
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
            for (int i = 0; i < children.size(); i++) {
                TagNode child = children.get(i);
                if (child instanceof TagNode.Text text) {
                    if (!text.content().isEmpty()) {
                        boolean followedByNode = i + 1 < children.size();
                        appendInlineTextFragment(text.content(), text.span().startLine(), out, followedByNode, baseStyle);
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
            List<InlineNode> pendingInlines = new ArrayList<>();

            for (TagNode child : children) {
                if (child instanceof TagNode.Text text) {
                    if (mdBuf.isEmpty()) {
                        mdStartLine = text.span().startLine();
                    }
                    mdBuf.append(text.content());
                } else if (child instanceof TagNode.Element rawEl) {
                    TagNode.Element el = expandPreset(rawEl);
                    boolean hasBlockFactory = isDirective(el.name()) || registry.getBlockFactory(el.name()).isPresent();
                    if (hasBlockFactory) {
                        flushTextBeforeBlock(mdBuf, mdStartLine, pendingInlines, out);
                        flushPendingInlines(pendingInlines, out);
                        resolveExpandedBlockElement(el, out);
                    } else {
                        flushTextBeforeInline(mdBuf, mdStartLine, pendingInlines, out);
                        resolveExpandedInlineElement(el, TextStyle.PLAIN, pendingInlines);
                    }
                }
            }

            flushTextBeforeBlock(mdBuf, mdStartLine, pendingInlines, out);
            flushPendingInlines(pendingInlines, out);
            return out;
        }

        private void flushPendingInlines(List<InlineNode> pendingInlines, List<BlockNode> out) {
            if (!pendingInlines.isEmpty()) {
                out.add(BlockNode.Flow.paragraph(new ArrayList<>(pendingInlines)));
                pendingInlines.clear();
            }
        }

        private void flushTextBeforeInline(StringBuilder mdBuf, int mdStartLine, List<InlineNode> pendingInlines, List<BlockNode> out) {
            if (mdBuf.isEmpty()) {
                return;
            }
            String raw = mdBuf.toString();
            mdBuf.setLength(0);
            String[] parts = raw.split("\\r?\\n[ \\t]*\\r?\\n", -1);
            if (parts.length == 1) {
                appendInlineTextFragment(parts[0], mdStartLine, pendingInlines, true);
                return;
            }
            if (!pendingInlines.isEmpty()) {
                appendInlineTextFragment(parts[0], mdStartLine, pendingInlines, false);
                flushPendingInlines(pendingInlines, out);
            } else if (!parts[0].isBlank()) {
                out.addAll(parseBlocks(parts[0], mdStartLine));
            }
            for (int i = 1; i < parts.length - 1; i++) {
                if (!parts[i].isBlank()) {
                    out.addAll(parseBlocks(parts[i], mdStartLine));
                }
            }
            appendInlineTextFragment(parts[parts.length - 1], mdStartLine, pendingInlines, true);
        }

        private void flushTextBeforeBlock(StringBuilder mdBuf, int mdStartLine, List<InlineNode> pendingInlines, List<BlockNode> out) {
            if (mdBuf.isEmpty()) {
                return;
            }
            String raw = mdBuf.toString();
            mdBuf.setLength(0);
            if (pendingInlines.isEmpty()) {
                if (!raw.isBlank()) {
                    out.addAll(parseBlocks(raw, mdStartLine));
                }
                return;
            }
            String[] parts = raw.split("\\r?\\n[ \\t]*\\r?\\n", -1);
            appendInlineTextFragment(parts[0], mdStartLine, pendingInlines, false);
            flushPendingInlines(pendingInlines, out);
            for (int i = 1; i < parts.length; i++) {
                if (!parts[i].isBlank()) {
                    out.addAll(parseBlocks(parts[i], mdStartLine));
                }
            }
        }

        private void appendInlineTextFragment(String fragment, int startLine, List<InlineNode> target, boolean followedByInline) {
            appendInlineTextFragment(fragment, startLine, target, followedByInline, TextStyle.PLAIN);
        }

        private void appendInlineTextFragment(String fragment, int startLine, List<InlineNode> target, boolean followedByInline, TextStyle baseStyle) {
            if (fragment == null || fragment.isEmpty()) {
                return;
            }
            if (fragment.isBlank()) {
                if (followedByInline && !target.isEmpty()) {
                    target.add(new InlineNode.TextSpan(" ", baseStyle));
                }
                return;
            }
            boolean leadingSpace = Character.isWhitespace(fragment.charAt(0));
            boolean trailingSpace = Character.isWhitespace(fragment.charAt(fragment.length() - 1));
            if (leadingSpace && !target.isEmpty()) {
                target.add(new InlineNode.TextSpan(" ", baseStyle));
            }
            target.addAll(parseInlines(fragment.trim(), startLine, baseStyle));
            if (trailingSpace && followedByInline) {
                target.add(new InlineNode.TextSpan(" ", baseStyle));
            }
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
                SourceSpan span = markdownSpan(htmlBlock, baseLine);
                ControlledTagParser tagParser = new ControlledTagParser(htmlBlock.getLiteral(), span.startLine(), span.startColumn(), diagnostics).trace(preview);
                out.addAll(compileTagChildrenAsBlocks(tagParser.parseAll()));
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
            walkInlines(container, baseStyle, null, baseLine, out);
        }

        private void walkInlines(Node parent, TextStyle style, ClickAttachment click, int baseLine, List<InlineNode> out) {
            for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
                if (child instanceof Text text) {
                    // Interpolate {{ pack.* }} AFTER Markdown/tag parsing so variable text can never inject new tags.
                    String resolvedText = resolveStringAttr(text.getLiteral(), markdownSpan(text, baseLine));
                    out.add(new InlineNode.TextSpan(resolvedText, style, null, click));
                } else if (child instanceof StrongEmphasis) {
                    walkInlines(child, style.withBold(true), click, baseLine, out);
                } else if (child instanceof Emphasis) {
                    walkInlines(child, style.withItalic(true), click, baseLine, out);
                } else if (child instanceof CustomNode && child instanceof Strikethrough) {
                    walkInlines(child, style.withStrikethrough(true), click, baseLine, out);
                } else if (child instanceof Code code) {
                    out.add(new InlineNode.TextSpan(code.getLiteral(), style.withCode(true), null, click));
                } else if (child instanceof SoftLineBreak) {
                    out.add(InlineNode.SoftBreak.INSTANCE);
                } else if (child instanceof HardLineBreak) {
                    out.add(InlineNode.HardBreak.INSTANCE);
                } else if (child instanceof org.commonmark.node.Image mdImage) {
                    SourceSpan span = markdownSpan(mdImage, baseLine);
                    String src = BuiltinComponents.resolveImageSrc(mdImage.getDestination(), span, this);
                    if (src != null) {
                        String alt = mdImage.getFirstChild() instanceof Text altText ? altText.getLiteral() : mdImage.getTitle();
                        HoverAttachment hover = (alt != null && !alt.isBlank()) ? new HoverAttachment.TextTooltip(alt) : null;
                        out.add(new InlineNode.Graphic(src, 180, 0, null, hover, click));
                    }
                } else if (child instanceof Link link) {
                    String dest = link.getDestination();
                    ClickAttachment linkClick = (dest != null && !dest.isBlank() && !dest.startsWith("http://") && !dest.startsWith("https://"))
                            ? new ClickAttachment.DocumentLink(dest)
                            : click;
                    if (preview != null) inspectAttachments(linkClick, null, markdownSpan(link, baseLine));
                    walkInlines(child, style.withUnderline(true), linkClick, baseLine, out);
                } else if (child instanceof MarkupInlineParser.Markup markup) {
                    SourceSpan span = markdownSpan(markup, baseLine);
                    var parsed = new ControlledTagParser(markup.source(), span.startLine(), span.startColumn(), diagnostics).trace(preview);
                    List<InlineNode> target = click == null ? out : new ArrayList<>();
                    for (TagNode tag : parsed.parseAll()) {
                        if (tag instanceof TagNode.Element element) {
                            resolveInlineElement(element, style, target);
                        }
                    }
                    if (click != null && !target.isEmpty()) {
                        out.add(new InlineNode.Group(target, null, click));
                    }
                } else if (child instanceof HtmlInline htmlInline) {
                    // Fallback safety: ignore disallowed lowercase HTML
                    report(Diagnostic.warn("IGNORED_RAW_HTML", "Raw HTML token ignored: " + htmlInline.getLiteral(), markdownSpan(child, baseLine)));
                } else {
                    walkInlines(child, style, click, baseLine, out);
                }
            }
        }

        private SourceSpan markdownSpan(Node node, int baseLine) {
            var spans = node.getSourceSpans();
            if (spans.isEmpty()) {
                return SourceSpan.point(baseLine, 1);
            }
            var first = spans.getFirst();
            var last = spans.getLast();
            return new SourceSpan(
                    baseLine + first.getLineIndex(), first.getColumnIndex() + 1,
                    baseLine + last.getLineIndex(), last.getColumnIndex() + last.getLength() + 1
            );
        }

        private boolean isDirective(String name) {
            return name.equals("Include") || name.equals("Slot") || name.equals("Fill") || name.equals("ForEach") || name.equals("Else");
        }

        private boolean registered(String name) {
            return isDirective(name) || registry.getBlockFactory(name).isPresent() || registry.getInlineFactory(name).isPresent();
        }

        private TagNode.Element expandPreset(TagNode.Element el) {
            var base = tagPresets.expand(el, documentNamespace, this::registered);
            String classes = base.attr("class");
            if (classes == null || classes.isBlank() || !PreviewDiagnostics.builtin(base.name())) return base;
            var attributes = new LinkedHashMap<>(base.attributes());
            for (String name : classes.trim().split("\\s+")) {
                var preset = tagPresets.get(name, documentNamespace);
                if (preset.isEmpty()) {
                    report(Diagnostic.warn("UNKNOWN_CLASS", "Unknown class '" + name + "'.", el.span()));
                    continue;
                }
                var defaults = preset.get().applyTo(el.withNameAndAttributes(name, Map.of()));
                var style = tagPresets.expand(defaults, documentNamespace, this::registered);
                if (!style.name().equals(base.name())) {
                    report(Diagnostic.warn("CLASS_MISMATCH", "Class '" + name + "' does not target " + base.name() + ".", el.span()));
                    continue;
                }
                attributes.putAll(style.attributes());
            }
            attributes.putAll(el.attributes());
            attributes.remove("class");
            return base.withNameAndAttributes(base.name(), attributes);
        }

        private void resolveBlockElement(TagNode.Element rawEl, List<BlockNode> out) {
            resolveExpandedBlockElement(expandPreset(rawEl), out);
        }

        private void resolveExpandedBlockElement(TagNode.Element el, List<BlockNode> out) {
            if (!countTag(el)) {
                return;
            }
            if (el.name().equals("ForEach")) {
                expandRows(el, out);
                return;
            }
            if (el.name().equals("Else")) {
                report(Diagnostic.warn("MISPLACED_ELSE", "<Else> must be a direct child of <When>.", el.span()));
                return;
            }
            if (el.name().equals("Slot")) {
                expandSlot(el, out);
                return;
            }
            if (el.name().equals("Fill")) {
                report(Diagnostic.warn("MISPLACED_FILL", "<Fill> must be a direct child of <Include>.", el.span()));
                return;
            }
            if (el.name().equals("Include")) {
                int before = preview == null ? 0 : preview.checkpoint();
                List<BlockNode> expanded = expandTemplate(el);
                if (expanded.isEmpty()) {
                    int oldSize = out.size();
                    int afterFailure = preview == null ? 0 : preview.checkpoint();
                    appendBlockFallback(el, out);
                    if (preview != null && out.size() > oldSize && preview.checkpoint() == afterFailure) {
                        preview.recovered(before);
                    }
                } else {
                    out.addAll(expanded);
                }
                return;
            }
            Optional<BlockTagFactory> factoryOpt = registry.getBlockFactory(el.name());
            if (factoryOpt.isPresent()) {
                try {
                    Optional<BlockNode> created = factoryOpt.get().create(el, this);
                    if (created.isPresent()) {
                        BlockNode node = created.get();
                        if (preview != null && node instanceof BlockNode.External ext && ext.providerId().equals("recipe")) {
                            preview.reference("RECIPE", ext.targetId(), el.span());
                        }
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
                    resolveCountedExpandedInlineElement(el, TextStyle.PLAIN, inlines);
                    if (!inlines.isEmpty()) {
                        out.add(BlockNode.Flow.paragraph(inlines));
                    }
                    return;
                }
                report(Diagnostic.warn("UNKNOWN_COMPONENT", "Unregistered component tag <" + el.name() + ">.", el.span()));
            }

            appendBlockFallback(el, out);
        }

        private void appendBlockFallback(TagNode.Element el, List<BlockNode> out) {
            TagNode.Element fallback = el.findDirectChild("Fallback");
            if (fallback != null) {
                if (fallback.rawInnerText() != null && !fallback.rawInnerText().isBlank()) {
                    out.addAll(parseBlocks(fallback.rawInnerText(), fallback.bodyStartLine()));
                } else {
                    out.addAll(compileTagChildrenAsBlocks(fallback.children()));
                }
            }
        }

        private void expandRows(TagNode.Element el, List<BlockNode> out) {
            String source = el.attrOrDefault("source", "").trim();
            String alias = el.attrOrDefault("as", "").trim();
            if (!alias.matches("[a-zA-Z][a-zA-Z0-9_-]*") || List.of("item", "pack", "quest", "custom", "param").contains(alias)
                    || locals.containsKey(alias + ".index") || !(source.startsWith("pack.") || source.equals("item.modifiers"))) {
                report(Diagnostic.warn("INVALID_LOOP", "Expected a collection source and a fresh alias.", el.span()));
                appendBlockFallback(el, out);
                return;
            }
            TypedValue data = lookupVariable(source).orElse(null);
            int count = switch (data) {
                case TypedValue.Rows rows -> rows.entries().size();
                case ItemContextData.ModifierList list -> list.entries().size();
                case null, default -> 0;
            };
            if (count == 0) {
                if (data == null || !(data instanceof TypedValue.Rows || data instanceof ItemContextData.ModifierList)) {
                    report(Diagnostic.warn("MISSING_COLLECTION", "No collection for " + source, el.span()));
                }
                appendBlockFallback(el, out);
                return;
            }
            String body = BuiltinComponents.dedentContainerBody(el.bodyWithoutFallback());
            if (count > 64 || iterations + count > 256 || (long) body.length() * count > MAX_INPUT_CHARS - includedChars) {
                report(Diagnostic.error("LOOP_LIMIT", "ForEach exceeds 64 rows, 256 total iterations or the expansion budget.", el.span()));
                appendBlockFallback(el, out);
                return;
            }
            iterations += count;
            includedChars += count * body.length();
            var outer = locals;
            try {
                for (int i = 0; i < count; i++) {
                    var scope = new LinkedHashMap<>(outer);
                    String prefix = alias + ".";
                    if (data instanceof TypedValue.Rows rows) {
                        rows.entries().get(i).forEach((key, value) -> scope.put(prefix + key, value));
                    } else if (data instanceof ItemContextData.ModifierList list) {
                        var entry = list.entries().get(i);
                        scope.put(prefix + "name", new TypedValue.TextVal(entry.translationKey() ? translate(entry.displayKey()) : entry.displayKey()));
                        scope.put(prefix + "amount", new TypedValue.DecimalVal(entry.amount()));
                        scope.put(prefix + "slot", new TypedValue.TextVal(entry.slotGroup()));
                        scope.put(prefix + "attributeId", new TypedValue.TextVal(entry.attributeId()));
                        scope.put(prefix + "operation", new TypedValue.TextVal(entry.operation().name().toLowerCase(Locale.ROOT)));
                    }
                    scope.put(prefix + "index", new TypedValue.IntVal(i));
                    locals = scope;
                    out.addAll(parseBlocks(body, el.bodyStartLine()));
                }
            } finally {
                locals = outer;
            }
        }

        private Map<String, Fragment> collectFills(TagNode.Element include) {
            Map<String, Fragment> fills = new LinkedHashMap<>();
            String body = include.bodyWithout("Fallback", "Fill");
            if (body != null && !body.isBlank()) fills.put("", new Fragment(body, include.bodyStartLine()));
            for (var child : include.children()) {
                if (!(child instanceof TagNode.Element fill) || !fill.name().equals("Fill")) continue;
                String name = fill.attrOrDefault("name", "").trim();
                if (name.isEmpty() || fills.putIfAbsent(name, new Fragment(fill.rawInnerText(), fill.bodyStartLine())) != null) {
                    report(Diagnostic.warn("INVALID_FILL", "Expected a unique, non-empty Fill name: " + name, fill.span()));
                }
            }
            return fills;
        }

        private void expandSlot(TagNode.Element slot, List<BlockNode> out) {
            if (slots == null) {
                report(Diagnostic.warn("MISPLACED_SLOT", "<Slot> requires a template.", slot.span()));
                return;
            }
            Fragment fill = slots.fills().get(slot.attrOrDefault("name", "").trim());
            if (fill == null) {
                out.addAll(parseBlocks(BuiltinComponents.dedentContainerBody(slot.rawInnerText()), slot.bodyStartLine()));
                return;
            }
            if (fill.body().length() > MAX_INPUT_CHARS - includedChars) {
                report(Diagnostic.error("INCLUDE_LIMIT", "Slot expansion exceeds document size budget.", slot.span()));
                return;
            }
            includedChars += fill.body().length();
            // Slot contents are Markdown from the caller. Never substitute rendered text into source.
            Slots current = slots;
            var savedParameters = parameters;
            var savedLocals = locals;
            locals = current.locals();
            String savedNamespace = documentNamespace;
            String savedSource = preview == null ? null : preview.source();
            slots = current.parent();
            parameters = current.params();
            documentNamespace = current.namespace();
            if (preview != null) preview.restoreSource(current.source());
            try {
                out.addAll(parseBlocks(BuiltinComponents.dedentContainerBody(fill.body()), fill.line()));
            } finally {
                slots = current;
                parameters = savedParameters;
                locals = savedLocals;
                documentNamespace = savedNamespace;
                if (preview != null) preview.restoreSource(savedSource);
            }
        }

        private List<BlockNode> expandTemplate(TagNode.Element include) {
            return expandTemplate(include, false);
        }

        private List<BlockNode> expandTemplate(TagNode.Element include, boolean ignoreUndeclaredParams) {
            String reference = resolveStringAttr(include.attrOrDefault("src", ""), include.span()).trim();
            if (reference.endsWith(".md")) {
                reference = reference.substring(0, reference.length() - 3);
            }
            if (!isValidResourceId(reference)) {
                report(Diagnostic.warn("INVALID_TEMPLATE_ID", "<Include> requires a template resource id.", include.span()));
                return List.of();
            }
            String id = reference.indexOf(':') < 0 ? documentNamespace + ":" + reference : reference;
            if (includeStack.contains(id)) {
                report(Diagnostic.warn("INCLUDE_CYCLE", "Template would include itself: " + id, include.span()));
                return List.of();
            }
            if (includeStack.size() >= MAX_INCLUDE_DEPTH) {
                report(Diagnostic.warn("INCLUDE_LIMIT", "Template '" + id + "' exceeds nesting depth " + MAX_INCLUDE_DEPTH + ".", include.span()));
                return List.of();
            }
            if (++includes > MAX_INCLUDES) {
                report(Diagnostic.warn("INCLUDE_LIMIT", "Document exceeded " + MAX_INCLUDES + " template includes.", include.span()));
                return List.of();
            }
            Optional<String> loaded = templates.apply(id);
            if (loaded.isEmpty()) {
                report(Diagnostic.warn("MISSING_TEMPLATE", "Template '" + id + "' not found.", include.span()));
                return List.of();
            }
            String source = normalizeLineEndings(loaded.get());
            if (source.length() > MAX_INPUT_CHARS - includedChars) {
                report(Diagnostic.warn("INCLUDE_LIMIT", "Expanded templates exceeded the document size budget.", include.span()));
                return List.of();
            }
            includedChars += source.length();
            String caller = preview == null ? null : preview.source();
            Slots parent = slots;
            slots = new Slots(collectFills(include), documentNamespace, parameters, parent, caller, locals);
            if (preview != null) preview.enter(id, include.span());
            try {
                return compileTemplate(include, ignoreUndeclaredParams, id, source);
            } finally {
                slots = parent;
                if (preview != null) preview.leave(caller);
            }
        }

        private List<BlockNode> compileTemplate(TagNode.Element include, boolean ignoreUndeclaredParams,
                                                String id, String source) {
            var templateDiagnostics = new ArrayList<Diagnostic>();
            var roots = new ControlledTagParser(source, 1, templateDiagnostics).trace(preview).parseAll().stream()
                    .filter(node -> !(node instanceof TagNode.Text text) || !text.content().isBlank())
                    .toList();
            if (preview != null) templateDiagnostics.forEach(preview::report);
            if (roots.size() != 1 || !(roots.getFirst() instanceof TagNode.Element template)
                    || !template.name().equals("Template") || !templateDiagnostics.isEmpty()) {
                report(Diagnostic.warn("INVALID_TEMPLATE", "Template '" + id + "' requires a single valid <Template> root.",
                        preview == null ? include.span() : SourceSpan.point(1, 1)));
                return List.of();
            }
            var bound = TemplateParameters.bind(template, include, this, ignoreUndeclaredParams);
            if (bound.isEmpty()) {
                return List.of();
            }
            dependencies.append('\0').append(id).append('\0').append(source);
            String callerNamespace = documentNamespace;
            Map<String, TypedValue> callerParameters = parameters;
            includeStack.push(id);
            documentNamespace = id.substring(0, id.indexOf(':'));
            parameters = bound.get();
            try {
                return parseBlocks(template.rawInnerText(), template.bodyStartLine());
            } finally {
                includeStack.pop();
                documentNamespace = callerNamespace;
                parameters = callerParameters;
            }
        }

        private void resolveInlineElement(TagNode.Element rawEl, TextStyle style, List<InlineNode> out) {
            resolveExpandedInlineElement(expandPreset(rawEl), style, out);
        }

        private void resolveExpandedInlineElement(TagNode.Element el, TextStyle style, List<InlineNode> out) {
            if (countTag(el)) {
                resolveCountedExpandedInlineElement(el, style, out);
            }
        }

        private boolean countTag(TagNode.Element el) {
            if (compiledTags < ControlledTagParser.MAX_NODES) {
                compiledTags++;
                return true;
            }
            if (compiledTags == ControlledTagParser.MAX_NODES) {
                compiledTags++;
                report(Diagnostic.warn("LIMIT_MAX_NODES", "Document tag limit reached.", el.span()));
            }
            return false;
        }

        private void resolveCountedExpandedInlineElement(TagNode.Element el, TextStyle style, List<InlineNode> out) {
            Optional<InlineTagFactory> factoryOpt = registry.getInlineFactory(el.name());
            if (factoryOpt.isPresent()) {
                try {
                    Optional<InlineNode> created = factoryOpt.get().create(el, style, this);
                    if (created.isPresent()) {
                        var node = created.get();
                        if (preview != null && node instanceof InlineNode.External ext && ext.providerId().equals("recipe")) {
                            preview.reference("RECIPE", ext.targetId(), el.span());
                        }
                        if (node instanceof InlineNode.Group group) inspectAttachments(group.click(), group.hover(), el.span());
                        out.add(node);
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

    private static String normalizeLineEndings(String source) {
        return source.replace("\r\n", "\n").replace('\r', '\n');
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
        MarkdownFence fence = null;

        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            String trimmed = line.trim();
            String leading = line.substring(0, line.length() - line.stripLeading().length());
            boolean indentedCode = leading.length() >= 4 || leading.indexOf('\t') >= 0;

            // Track fenced code blocks
            MarkdownFence opening = fence == null ? MarkdownFence.open(line) : null;
            if (opening != null || fence != null) {
                fence = opening != null ? opening : fence.closes(line) ? null : fence;
                if (mdBuf.isEmpty()) {
                    mdStartLine = baseLine + i;
                }
                mdBuf.append(line).append('\n');
                i++;
                continue;
            }

            if (!indentedCode && isStandaloneBlockTagStart(trimmed)) {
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
                        MarkdownFence innerFence = null;
                        while (i < lines.length) {
                            String cur = lines[i];
                            tagBuf.append(cur).append('\n');
                            if (innerFence != null) {
                                if (innerFence.closes(cur)) {
                                    innerFence = null;
                                }
                            } else {
                                innerFence = MarkdownFence.open(cur);
                                if (innerFence == null) {
                                    depth += countTagDepthDelta(cur, tagName);
                                }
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
        String stripped = stripEscapesAndCodeSpans(line);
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

    private static String stripEscapesAndCodeSpans(String line) {
        if (line.indexOf('`') < 0 && line.indexOf('\\') < 0) {
            return line;
        }
        StringBuilder sb = new StringBuilder(line.length());
        int i = 0;
        while (i < line.length()) {
            if (line.charAt(i) == '\\' && i + 1 < line.length() && "<\\`".indexOf(line.charAt(i + 1)) >= 0) {
                sb.append(' ');
                i += 2;
            } else if (line.charAt(i) == '`') {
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
