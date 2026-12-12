package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic recursive-descent parser for controlled PascalCase XML-style component tags.
 * Never uses regex for nested tags; rejects XML DTD/PI/raw lowercase HTML; enforces depth and node limits.
 */
public final class ControlledTagParser {
    public static final int MAX_DEPTH = 16;
    public static final int MAX_NODES = 2000;

    private final String input;
    private final int baseLine;
    private final List<Diagnostic> diagnostics;
    private int pos = 0;
    private int line;
    private int col = 1;
    private int nodeCount = 0;
    private PreviewDiagnostics preview;

    ControlledTagParser trace(PreviewDiagnostics preview) {
        this.preview = preview;
        return this;
    }

    public ControlledTagParser(String input, int baseLine, List<Diagnostic> diagnostics) {
        this(input, baseLine, 1, diagnostics);
    }

    public ControlledTagParser(String input, int baseLine, int baseColumn, List<Diagnostic> diagnostics) {
        this.input = input == null ? "" : input;
        this.baseLine = Math.max(1, baseLine);
        this.line = this.baseLine;
        this.col = Math.max(1, baseColumn);
        this.diagnostics = diagnostics;
    }

    public List<TagNode> parseAll() {
        return parseChildren(null, 0).nodes();
    }

    public static boolean isControlledTagName(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        char first = name.charAt(0);
        if (first < 'A' || first > 'Z') {
            return false;
        }
        for (int i = 1; i < name.length(); i++) {
            if (!isNameCharacter(name.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    static boolean isNameCharacter(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == ':';
    }

    /**
     * Parses a single standalone opening/self-closing/closing tag token (used for CommonMark HtmlInline tokens).
     */
    public static ParsedTagToken parseSingleToken(String rawToken, int line, List<Diagnostic> diagnostics) {
        if (rawToken == null || rawToken.length() < 3 || rawToken.charAt(0) != '<' || !rawToken.endsWith(">")) {
            return null;
        }
        String inner = rawToken.substring(1, rawToken.length() - 1).trim();
        if (inner.isEmpty()) {
            return null;
        }
        if (inner.startsWith("!") || inner.startsWith("?")) {
            diagnostics.add(Diagnostic.warn("SECURITY_DISALLOWED_SYNTAX", "Disallowed XML/HTML directive ignored: " + rawToken, SourceSpan.point(line, 1)));
            return null;
        }
        if (inner.startsWith("/")) {
            String closeName = inner.substring(1).trim();
            if (!isControlledTagName(closeName)) {
                return null;
            }
            return new ParsedTagToken(ParsedTagToken.Kind.CLOSE, closeName, Map.of());
        }
        boolean selfClosing = inner.endsWith("/");
        if (selfClosing) {
            inner = inner.substring(0, inner.length() - 1).trim();
        }
        ControlledTagParser sub = new ControlledTagParser("<" + inner + (selfClosing ? "/>" : ">"), line, diagnostics);
        sub.advance(); // '<'
        String name = sub.readName();
        if (!isControlledTagName(name)) {
            return null;
        }
        Map<String, String> attrs = sub.readAttributes(name);
        return new ParsedTagToken(
                selfClosing ? ParsedTagToken.Kind.SELF_CLOSING : ParsedTagToken.Kind.OPEN,
                name,
                attrs
        );
    }

    public record ParsedTagToken(Kind kind, String name, Map<String, String> attributes) {
        public enum Kind {
            OPEN,
            CLOSE,
            SELF_CLOSING
        }
    }

    private record Children(List<TagNode> nodes, int endOffset) {
    }

    private Children parseChildren(String closingTagName, int depth) {
        List<TagNode> nodes = new ArrayList<>();
        StringBuilder textBuf = new StringBuilder();
        int textStartLine = this.line;
        int textStartCol = this.col;

        while (!eof()) {
            if (this.nodeCount >= MAX_NODES) {
                diagnostics.add(Diagnostic.error("LIMIT_MAX_NODES", "Document exceeded maximum tag node count (" + MAX_NODES + ")", SourceSpan.point(line, col)));
                break;
            }

            if ((peek() == '`' || peek() == '~') && col <= 4) {
                int lineStart = input.lastIndexOf('\n', pos - 1) + 1;
                int lineEnd = lineEnd(pos);
                MarkdownFence fence = MarkdownFence.open(input.substring(lineStart, lineEnd));
                if (fence != null && input.substring(lineStart, pos).isBlank()) {
                    if (textBuf.isEmpty()) {
                        textStartLine = this.line;
                        textStartCol = this.col;
                    }
                    consumeFence(textBuf, fence, lineEnd);
                    continue;
                }
            }

            // Preserve inline code spans verbatim.
            if (peek() == '`') {
                if (textBuf.isEmpty()) {
                    textStartLine = this.line;
                    textStartCol = this.col;
                }
                consumeBacktickSpan(textBuf);
                continue;
            }

            if (peek() == '\\' && pos + 1 < input.length()
                    && (input.charAt(pos + 1) == '<' || input.charAt(pos + 1) == '\\' || input.charAt(pos + 1) == '`')) {
                if (textBuf.isEmpty()) {
                    textStartLine = this.line;
                    textStartCol = this.col;
                }
                textBuf.append(advance()).append(advance());
                continue;
            }

            if (peek() == '<') {
                // Disallow DTD / processing instructions
                if (startsWith("<!") || startsWith("<?")) {
                    flushText(nodes, textBuf, textStartLine, textStartCol);
                    SourceSpan span = SourceSpan.point(line, col);
                    skipUntil('>');
                    diagnostics.add(Diagnostic.warn("SECURITY_DISALLOWED_SYNTAX", "Disallowed XML/HTML declaration ignored.", span));
                    textStartLine = this.line;
                    textStartCol = this.col;
                    continue;
                }

                // Closing tag check
                if (startsWith("</")) {
                    int savedPos = pos;
                    int savedLine = line;
                    int savedCol = col;
                    advance(); // '<'
                    advance(); // '/'
                    skipWhitespace();
                    String closeName = readName();
                    skipWhitespace();
                    if (!eof() && peek() == '>' && isControlledTagName(closeName)) {
                        advance(); // '>'
                        flushText(nodes, textBuf, textStartLine, textStartCol);
                        if (closingTagName != null && closingTagName.equals(closeName)) {
                            return new Children(nodes, savedPos);
                        }
                        diagnostics.add(Diagnostic.warn(
                                "UNEXPECTED_CLOSING_TAG",
                                "Unexpected closing tag </" + closeName + ">" + (closingTagName != null ? " (expected </" + closingTagName + ">)" : ""),
                                SourceSpan.point(savedLine, savedCol)
                        ));
                        textStartLine = this.line;
                        textStartCol = this.col;
                        continue;
                    }
                    // Not a valid controlled closing tag; restore and treat '<' as literal text
                    pos = savedPos;
                    line = savedLine;
                    col = savedCol;
                }

                // Opening / self-closing controlled tag check
                int savedPos = pos;
                int savedLine = line;
                int savedCol = col;
                advance(); // '<'
                String tagName = readName();
                if (isControlledTagName(tagName) && (eof() || Character.isWhitespace(peek()) || peek() == '/' || peek() == '>')) {
                    flushText(nodes, textBuf, textStartLine, textStartCol);
                    Map<String, String> attrs = readAttributes(tagName);
                    skipWhitespace();
                    boolean selfClosing = false;
                    if (!eof() && peek() == '/') {
                        selfClosing = true;
                        advance();
                    }
                    if (!eof() && peek() == '>') {
                        advance();
                        this.nodeCount++;
                        if (selfClosing) {
                            nodes.add(new TagNode.Element(
                                    tagName,
                                    attrs,
                                    List.of(),
                                    "",
                                    true,
                                    new SourceSpan(savedLine, savedCol, line, col), line, savedPos, pos, pos
                            ));
                        } else if (depth + 1 > MAX_DEPTH) {
                            diagnostics.add(Diagnostic.error(
                                    "LIMIT_MAX_DEPTH",
                                    "Tag <" + tagName + "> exceeded maximum nesting depth (" + MAX_DEPTH + ")",
                                    SourceSpan.point(savedLine, savedCol)
                            ));
                        } else {
                            int innerStart = this.pos;
                            int innerStartLine = this.line;
                            Children children = parseChildren(tagName, depth + 1);
                            String rawInner = input.substring(innerStart, children.endOffset());
                            nodes.add(new TagNode.Element(
                                    tagName,
                                    attrs,
                                    children.nodes(),
                                    rawInner,
                                    false,
                                    new SourceSpan(savedLine, savedCol, line, col),
                                    innerStartLine, savedPos, innerStart, pos
                            ));
                        }
                        textStartLine = this.line;
                        textStartCol = this.col;
                        continue;
                    } else {
                        diagnostics.add(Diagnostic.warn(
                                "MALFORMED_TAG",
                                "Malformed tag <" + tagName + "> missing closing '>'",
                                SourceSpan.point(savedLine, savedCol)
                        ));
                        textStartLine = this.line;
                        textStartCol = this.col;
                        continue;
                    }
                }

                // Not a controlled tag -> restore and consume '<' as text
                pos = savedPos;
                line = savedLine;
                col = savedCol;
            }

            if (textBuf.isEmpty()) {
                textStartLine = this.line;
                textStartCol = this.col;
            }
            textBuf.append(advance());
        }

        flushText(nodes, textBuf, textStartLine, textStartCol);
        if (closingTagName != null) {
            diagnostics.add(Diagnostic.warn(
                    "UNCLOSED_TAG",
                    "Unclosed tag <" + closingTagName + ">; recovered at end of block.",
                    SourceSpan.point(line, col)
            ));
        }
        return new Children(nodes, pos);
    }

    private void consumeBacktickSpan(StringBuilder textBuf) {
        int tickCount = 0;
        while (!eof() && peek() == '`') {
            textBuf.append(advance());
            tickCount++;
        }
        // Fenced code block (3+ backticks) consumes until matching closing fence; inline span consumes until matching tickCount
        while (!eof()) {
            char c = peek();
            if (c == '`') {
                int run = 0;
                while (!eof() && peek() == '`') {
                    textBuf.append(advance());
                    run++;
                }
                if (run == tickCount) {
                    return;
                }
                continue;
            }
            // Inline code spans do not cross blank lines
            if (tickCount < 3 && c == '\n' && pos + 1 < input.length() && input.charAt(pos + 1) == '\n') {
                return;
            }
            textBuf.append(advance());
        }
    }

    private int lineEnd(int start) {
        int end = input.indexOf('\n', start);
        return end < 0 ? input.length() : end;
    }

    private void consumeFence(StringBuilder text, MarkdownFence fence, int openingEnd) {
        int end = openingEnd;
        while (end < input.length()) {
            int start = end + 1;
            end = lineEnd(start);
            if (fence.closes(input.substring(start, end))) {
                break;
            }
        }
        while (pos < end) {
            text.append(advance());
        }
    }

    private Map<String, String> readAttributes(String tag) {
        Map<String, String> attrs = new LinkedHashMap<>();
        while (!eof()) {
            skipWhitespace();
            if (eof() || peek() == '>' || peek() == '/') {
                break;
            }
            int attrLine = line;
            int attrCol = col;
            String key = readName();
            if (key.isEmpty()) {
                // Skip invalid character to prevent infinite loop
                diagnostics.add(Diagnostic.warn("INVALID_ATTRIBUTE", "Unexpected character '" + peek() + "' inside tag attributes.", SourceSpan.point(attrLine, attrCol)));
                advance();
                continue;
            }
            if (preview != null) preview.attribute(tag, key, SourceSpan.point(attrLine, attrCol), attrs.containsKey(key));
            skipWhitespace();
            if (!eof() && peek() == '=') {
                advance();
                skipWhitespace();
                String val = readAttributeValue(attrLine, attrCol);
                attrs.put(key, val);
            } else {
                // Boolean shorthand attribute
                attrs.put(key, "true");
            }
        }
        return attrs;
    }

    private String readAttributeValue(int attrLine, int attrCol) {
        if (eof()) {
            return "";
        }
        char quote = peek();
        if (quote == '"' || quote == '\'') {
            advance();
            StringBuilder sb = new StringBuilder();
            while (!eof() && peek() != quote) {
                sb.append(advance());
            }
            if (!eof() && peek() == quote) {
                advance();
            } else {
                diagnostics.add(Diagnostic.warn("UNCLOSED_ATTRIBUTE_QUOTE", "Unclosed attribute quote.", SourceSpan.point(attrLine, attrCol)));
            }
            return unescapeEntities(sb.toString());
        }
        StringBuilder sb = new StringBuilder();
        while (!eof() && !Character.isWhitespace(peek()) && peek() != '>' && peek() != '/') {
            sb.append(advance());
        }
        return unescapeEntities(sb.toString());
    }

    private static String unescapeEntities(String raw) {
        return raw.replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&");
    }

    private String readName() {
        StringBuilder sb = new StringBuilder();
        while (!eof()) {
            char c = peek();
            boolean valid = (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || c == '_' || c == '-' || c == ':';
            if (!valid) {
                break;
            }
            sb.append(advance());
        }
        return sb.toString();
    }

    private void skipWhitespace() {
        while (!eof() && Character.isWhitespace(peek())) {
            advance();
        }
    }

    private void skipUntil(char target) {
        while (!eof()) {
            if (advance() == target) {
                return;
            }
        }
    }

    private void flushText(List<TagNode> nodes, StringBuilder textBuf, int startLine, int startCol) {
        if (!textBuf.isEmpty()) {
            this.nodeCount++;
            nodes.add(new TagNode.Text(textBuf.toString(), new SourceSpan(startLine, startCol, line, col)));
            textBuf.setLength(0);
        }
    }

    private boolean startsWith(String prefix) {
        return input.startsWith(prefix, pos);
    }

    private boolean eof() {
        return pos >= input.length();
    }

    private char peek() {
        return input.charAt(pos);
    }

    private char advance() {
        char c = input.charAt(pos++);
        if (c == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return c;
    }
}
