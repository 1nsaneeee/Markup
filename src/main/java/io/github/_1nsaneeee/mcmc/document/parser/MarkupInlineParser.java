package io.github._1nsaneeee.mcmc.document.parser;

import org.commonmark.node.CustomNode;
import org.commonmark.parser.beta.InlineContentParser;
import org.commonmark.parser.beta.InlineContentParserFactory;
import org.commonmark.parser.beta.ParsedInline;
import org.commonmark.parser.beta.Position;
import org.commonmark.parser.beta.Scanner;

import java.util.ArrayDeque;
import java.util.Set;

/** Lets Markdown see a complete Markup inline element as a single node. */
final class MarkupInlineParser implements InlineContentParserFactory {
    @Override
    public Set<Character> getTriggerCharacters() {
        return Set.of('<');
    }

    @Override
    public InlineContentParser create() {
        return state -> parse(state.scanner());
    }

    private static ParsedInline parse(Scanner scanner) {
        Position start = scanner.position();
        Token first = readToken(scanner);
        if (first == null || first.closing()) {
            scanner.setPosition(start);
            return ParsedInline.none();
        }
        if (!first.selfClosing()) {
            Position afterOpening = scanner.position();
            if (!scanBody(scanner, first.name())) {
                // Leave unclosed namespaced spellings available to Markdown autolinks.
                if (first.name().indexOf(':') >= 0) {
                    scanner.setPosition(start);
                    return ParsedInline.none();
                }
                scanner.setPosition(afterOpening);
            }
        }
        Position end = scanner.position();
        return ParsedInline.of(new Markup(scanner.getSource(start, end).getContent()), end);
    }

    private static boolean scanBody(Scanner scanner, String name) {
        var stack = new ArrayDeque<String>();
        stack.push(name);
        int tokens = 1;
        while (scanner.hasNext()) {
            switch (scanner.peek()) {
                case '\\' -> {
                    scanner.next();
                    if (scanner.peek() == '<' || scanner.peek() == '\\' || scanner.peek() == '`') {
                        scanner.next();
                    }
                }
                case '`' -> skipCodeSpan(scanner);
                case '<' -> {
                    Token token = readToken(scanner);
                    if (token == null) {
                        // readToken always consumes at least '<'.
                        continue;
                    }
                    if (++tokens > ControlledTagParser.MAX_NODES) {
                        return false;
                    }
                    if (token.closing()) {
                        if (!token.name().equals(stack.peek())) {
                            return false;
                        }
                        stack.pop();
                        if (stack.isEmpty()) {
                            return true;
                        }
                    } else if (!token.selfClosing()) {
                        if (stack.size() >= ControlledTagParser.MAX_DEPTH) {
                            return false;
                        }
                        stack.push(token.name());
                    }
                }
                default -> scanner.next();
            }
        }
        return false;
    }

    private static void skipCodeSpan(Scanner scanner) {
        int opening = scanner.matchMultiple('`');
        Position afterOpening = scanner.position();
        while (scanner.hasNext()) {
            if (scanner.peek() != '`') {
                scanner.next();
            } else if (scanner.matchMultiple('`') == opening) {
                return;
            }
        }
        scanner.setPosition(afterOpening);
    }

    private static Token readToken(Scanner scanner) {
        scanner.next(); // '<'
        Position afterLessThan = scanner.position();
        boolean closing = scanner.next('/');
        if (scanner.peek() < 'A' || scanner.peek() > 'Z') {
            scanner.setPosition(afterLessThan);
            return null;
        }
        Position nameStart = scanner.position();
        scanner.match(ControlledTagParser::isNameCharacter);
        String name = scanner.getSource(nameStart, scanner.position()).getContent();
        if (!Character.isWhitespace(scanner.peek()) && scanner.peek() != '/' && scanner.peek() != '>') {
            scanner.setPosition(afterLessThan);
            return null;
        }
        if (closing) {
            scanner.whitespace();
            if (scanner.next('>')) {
                return new Token(name, true, false);
            }
        } else {
            char quote = 0;
            char last = 0;
            while (scanner.hasNext()) {
                char next = scanner.peek();
                scanner.next();
                if (quote != 0) {
                    if (next == quote) {
                        quote = 0;
                    }
                } else if (next == '"' || next == '\'') {
                    quote = next;
                } else if (next == '>') {
                    return new Token(name, false, last == '/');
                } else if (next == '<') {
                    break;
                }
                last = next;
            }
        }
        scanner.setPosition(afterLessThan);
        return null;
    }

    private record Token(String name, boolean closing, boolean selfClosing) {
    }

    static final class Markup extends CustomNode {
        private final String source;

        private Markup(String source) {
            this.source = source;
        }

        String source() {
            return source;
        }
    }
}
