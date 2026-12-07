package io.github._1nsaneeee.mcmc.document.syntax;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lightweight linear-time syntax highlighter for Minecraft & modpack code blocks:
 * json, snbt/nbt, sfm (Super Factory Manager), js/kubejs, java, mcfunction, xml/markup.
 * Zero external dependencies; guarantees lossless tokenization (concatenation == original line).
 */
public final class CodeSyntaxHighlighter {
    private static final Set<String> SFM_KEYWORDS = Set.of(
            "name", "every", "tick", "ticks", "second", "seconds", "do", "end",
            "input", "output", "from", "to", "forget", "retain", "each", "except",
            "with", "without", "side", "top", "bottom", "north", "south", "east", "west",
            "slots", "slot", "if", "then", "else", "has", "and", "or", "not",
            "round", "robin", "by", "block", "label", "fluid", "fe", "energy", "gas", "item",
            "redstone", "pulse", "true", "false"
    );

    private static final Set<String> JS_KEYWORDS = Set.of(
            "const", "let", "var", "function", "return", "if", "else", "for", "while",
            "of", "in", "new", "true", "false", "null", "undefined", "class", "import",
            "export", "from", "try", "catch", "throw", "switch", "case", "break", "continue"
    );

    private static final Set<String> JAVA_KEYWORDS = Set.of(
            "public", "private", "protected", "static", "final", "class", "interface", "record",
            "enum", "sealed", "permits", "extends", "implements", "void", "int", "long", "float",
            "double", "boolean", "byte", "short", "char", "new", "return", "if", "else", "for",
            "while", "switch", "case", "try", "catch", "throw", "throws", "import", "package",
            "true", "false", "null", "this", "super", "var"
    );

    private static final Set<String> MCFUNCTION_KEYWORDS = Set.of(
            "execute", "as", "at", "positioned", "anchored", "facing", "rotated", "in", "if",
            "unless", "store", "result", "success", "run", "give", "summon", "data", "merge",
            "modify", "get", "remove", "scoreboard", "objectives", "players", "set", "add",
            "setblock", "fill", "clone", "tp", "teleport", "function", "tag", "team", "effect",
            "say", "tellraw", "title", "schedule", "return", "entity", "block", "storage"
    );

    private CodeSyntaxHighlighter() {
    }

    public enum TokenKind {
        PLAIN,
        KEYWORD,
        STRING,
        NUMBER,
        COMMENT,
        KEY,
        BOOLEAN,
        SELECTOR,
        TAG,
        PUNCTUATION
    }

    public record Token(String text, TokenKind kind) {
    }

    public static String normalizeLanguage(String info) {
        if (info == null || info.isBlank()) {
            return "";
        }
        String first = info.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        return switch (first) {
            case "javascript", "kubejs", "ts", "typescript" -> "js";
            case "nbt" -> "snbt";
            case "mcf", "mcfunc" -> "mcfunction";
            case "markup", "html" -> "xml";
            default -> first;
        };
    }

    public static List<Token> tokenizeLine(String language, String line) {
        if (line == null || line.isEmpty()) {
            return List.of();
        }
        String lang = normalizeLanguage(language);
        return switch (lang) {
            case "json" -> tokenizeJsonOrSnbt(line, false);
            case "snbt" -> tokenizeJsonOrSnbt(line, true);
            case "sfm" -> tokenizeSfm(line);
            case "js" -> tokenizeCLike(line, JS_KEYWORDS);
            case "java" -> tokenizeCLike(line, JAVA_KEYWORDS);
            case "mcfunction" -> tokenizeMcFunction(line);
            case "xml" -> tokenizeXml(line);
            default -> List.of(new Token(line, TokenKind.PLAIN));
        };
    }

    private static List<Token> tokenizeJsonOrSnbt(String line, boolean snbt) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = line.length();
        while (i < n) {
            char c = line.charAt(i);
            if (snbt && c == '/' && i + 1 < n && line.charAt(i + 1) == '/') {
                out.add(new Token(line.substring(i), TokenKind.COMMENT));
                break;
            }
            if (c == '"' || (snbt && c == '\'')) {
                int end = scanString(line, i, c);
                // Check if followed by optional whitespace and ':' -> object key
                int look = end;
                while (look < n && Character.isWhitespace(line.charAt(look))) {
                    look++;
                }
                TokenKind kind = (look < n && line.charAt(look) == ':') ? TokenKind.KEY : TokenKind.STRING;
                out.add(new Token(line.substring(i, end), kind));
                i = end;
                continue;
            }
            if (isNumberStart(line, i)) {
                int end = scanNumber(line, i, snbt);
                out.add(new Token(line.substring(i, end), TokenKind.NUMBER));
                i = end;
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < n && (Character.isLetterOrDigit(line.charAt(i)) || line.charAt(i) == '_' || line.charAt(i) == '-')) {
                    i++;
                }
                String word = line.substring(start, i);
                int look = i;
                while (look < n && Character.isWhitespace(line.charAt(look))) {
                    look++;
                }
                TokenKind kind;
                if (snbt && look < n && line.charAt(look) == ':') {
                    kind = TokenKind.KEY;
                } else if (snbt && word.length() == 1 && look < n && line.charAt(look) == ';'
                        && (word.equals("I") || word.equals("B") || word.equals("L"))) {
                    kind = TokenKind.KEYWORD;
                } else if (word.equals("true") || word.equals("false") || word.equals("null")) {
                    kind = TokenKind.BOOLEAN;
                } else {
                    kind = TokenKind.PLAIN;
                }
                out.add(new Token(word, kind));
                continue;
            }
            if ("{}[]:,;".indexOf(c) >= 0) {
                out.add(new Token(String.valueOf(c), TokenKind.PUNCTUATION));
                i++;
                continue;
            }
            int start = i++;
            while (i < n && Character.isWhitespace(line.charAt(i))) {
                i++;
            }
            out.add(new Token(line.substring(start, i), TokenKind.PLAIN));
        }
        return out;
    }

    private static List<Token> tokenizeSfm(String line) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = line.length();
        while (i < n) {
            char c = line.charAt(i);
            if (c == '-' && i + 1 < n && line.charAt(i + 1) == '-') {
                out.add(new Token(line.substring(i), TokenKind.COMMENT));
                break;
            }
            if (c == '"' || c == '\'') {
                int end = scanString(line, i, c);
                out.add(new Token(line.substring(i, end), TokenKind.STRING));
                i = end;
                continue;
            }
            if (isNumberStart(line, i)) {
                int end = scanNumber(line, i, false);
                out.add(new Token(line.substring(i, end), TokenKind.NUMBER));
                i = end;
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < n && (Character.isLetterOrDigit(line.charAt(i)) || line.charAt(i) == '_' || line.charAt(i) == ':' || line.charAt(i) == '*')) {
                    i++;
                }
                String word = line.substring(start, i);
                String lower = word.toLowerCase(Locale.ROOT);
                TokenKind kind;
                if (SFM_KEYWORDS.contains(lower)) {
                    kind = (lower.equals("true") || lower.equals("false")) ? TokenKind.BOOLEAN : TokenKind.KEYWORD;
                } else if (word.contains(":")) {
                    kind = TokenKind.STRING;
                } else {
                    kind = TokenKind.PLAIN;
                }
                out.add(new Token(word, kind));
                continue;
            }
            if ("(),+-*/<>=".indexOf(c) >= 0) {
                out.add(new Token(String.valueOf(c), TokenKind.PUNCTUATION));
                i++;
                continue;
            }
            int start = i++;
            while (i < n && Character.isWhitespace(line.charAt(i))) {
                i++;
            }
            out.add(new Token(line.substring(start, i), TokenKind.PLAIN));
        }
        return out;
    }

    private static List<Token> tokenizeCLike(String line, Set<String> keywords) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = line.length();
        while (i < n) {
            char c = line.charAt(i);
            if (c == '/' && i + 1 < n && line.charAt(i + 1) == '/') {
                out.add(new Token(line.substring(i), TokenKind.COMMENT));
                break;
            }
            if (c == '"' || c == '\'' || c == '`') {
                int end = scanString(line, i, c);
                out.add(new Token(line.substring(i, end), TokenKind.STRING));
                i = end;
                continue;
            }
            if (isNumberStart(line, i)) {
                int end = scanNumber(line, i, true);
                out.add(new Token(line.substring(i, end), TokenKind.NUMBER));
                i = end;
                continue;
            }
            if (Character.isLetter(c) || c == '_' || c == '$' || c == '@') {
                int start = i;
                i++;
                while (i < n && (Character.isLetterOrDigit(line.charAt(i)) || line.charAt(i) == '_' || line.charAt(i) == '$')) {
                    i++;
                }
                String word = line.substring(start, i);
                TokenKind kind;
                if (word.startsWith("@")) {
                    kind = TokenKind.TAG;
                } else if (word.equals("true") || word.equals("false") || word.equals("null")) {
                    kind = TokenKind.BOOLEAN;
                } else if (keywords.contains(word)) {
                    kind = TokenKind.KEYWORD;
                } else {
                    kind = TokenKind.PLAIN;
                }
                out.add(new Token(word, kind));
                continue;
            }
            if ("{}()[];,.=+-*/<>!&|:?".indexOf(c) >= 0) {
                out.add(new Token(String.valueOf(c), TokenKind.PUNCTUATION));
                i++;
                continue;
            }
            int start = i++;
            while (i < n && Character.isWhitespace(line.charAt(i))) {
                i++;
            }
            out.add(new Token(line.substring(start, i), TokenKind.PLAIN));
        }
        return out;
    }

    private static List<Token> tokenizeMcFunction(String line) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = line.length();
        String trimmed = line.stripLeading();
        if (trimmed.startsWith("#")) {
            return List.of(new Token(line, TokenKind.COMMENT));
        }
        while (i < n) {
            char c = line.charAt(i);
            if (c == '@' && i + 1 < n && "apersn".indexOf(line.charAt(i + 1)) >= 0) {
                out.add(new Token(line.substring(i, i + 2), TokenKind.SELECTOR));
                i += 2;
                continue;
            }
            if (c == '"' || c == '\'') {
                int end = scanString(line, i, c);
                out.add(new Token(line.substring(i, end), TokenKind.STRING));
                i = end;
                continue;
            }
            if (c == '~' || c == '^') {
                int start = i++;
                while (i < n && (Character.isDigit(line.charAt(i)) || line.charAt(i) == '.' || line.charAt(i) == '-')) {
                    i++;
                }
                out.add(new Token(line.substring(start, i), TokenKind.NUMBER));
                continue;
            }
            if (isNumberStart(line, i)) {
                int end = scanNumber(line, i, true);
                out.add(new Token(line.substring(i, end), TokenKind.NUMBER));
                i = end;
                continue;
            }
            if (Character.isLetter(c) || c == '_' || c == '/') {
                int start = i;
                while (i < n && (Character.isLetterOrDigit(line.charAt(i)) || "_:/.-".indexOf(line.charAt(i)) >= 0)) {
                    i++;
                }
                String word = line.substring(start, i);
                String bare = word.startsWith("/") ? word.substring(1) : word;
                TokenKind kind;
                if (MCFUNCTION_KEYWORDS.contains(bare)) {
                    kind = TokenKind.KEYWORD;
                } else if (word.contains(":")) {
                    kind = TokenKind.STRING;
                } else {
                    kind = TokenKind.PLAIN;
                }
                out.add(new Token(word, kind));
                continue;
            }
            if ("{}[]=,;".indexOf(c) >= 0) {
                out.add(new Token(String.valueOf(c), TokenKind.PUNCTUATION));
                i++;
                continue;
            }
            int start = i++;
            while (i < n && Character.isWhitespace(line.charAt(i))) {
                i++;
            }
            out.add(new Token(line.substring(start, i), TokenKind.PLAIN));
        }
        return out;
    }

    private static List<Token> tokenizeXml(String line) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = line.length();
        boolean inTag = false;
        while (i < n) {
            char c = line.charAt(i);
            if (c == '<') {
                inTag = true;
                int start = i++;
                if (i < n && line.charAt(i) == '/') {
                    i++;
                }
                out.add(new Token(line.substring(start, i), TokenKind.PUNCTUATION));
                int nameStart = i;
                while (i < n && (Character.isLetterOrDigit(line.charAt(i)) || "_-:".indexOf(line.charAt(i)) >= 0)) {
                    i++;
                }
                if (i > nameStart) {
                    out.add(new Token(line.substring(nameStart, i), TokenKind.TAG));
                }
                continue;
            }
            if (inTag) {
                if (c == '/' && i + 1 < n && line.charAt(i + 1) == '>') {
                    out.add(new Token("/>", TokenKind.PUNCTUATION));
                    i += 2;
                    inTag = false;
                    continue;
                }
                if (c == '>') {
                    out.add(new Token(">", TokenKind.PUNCTUATION));
                    i++;
                    inTag = false;
                    continue;
                }
                if (c == '"' || c == '\'') {
                    int end = scanString(line, i, c);
                    out.add(new Token(line.substring(i, end), TokenKind.STRING));
                    i = end;
                    continue;
                }
                if (Character.isLetter(c) || c == '_') {
                    int start = i;
                    while (i < n && (Character.isLetterOrDigit(line.charAt(i)) || "_-:".indexOf(line.charAt(i)) >= 0)) {
                        i++;
                    }
                    out.add(new Token(line.substring(start, i), TokenKind.KEY));
                    continue;
                }
                if (c == '=') {
                    out.add(new Token("=", TokenKind.PUNCTUATION));
                    i++;
                    continue;
                }
            }
            int start = i++;
            while (i < n && line.charAt(i) != '<' && (!inTag || (!Character.isLetter(line.charAt(i)) && line.charAt(i) != '"' && line.charAt(i) != '\'' && line.charAt(i) != '>' && line.charAt(i) != '/' && line.charAt(i) != '='))) {
                i++;
            }
            out.add(new Token(line.substring(start, i), TokenKind.PLAIN));
        }
        return out;
    }

    private static int scanString(String s, int start, char quote) {
        int i = start + 1;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i++);
            if (c == '\\' && i < n) {
                i++;
                continue;
            }
            if (c == quote) {
                break;
            }
        }
        return i;
    }

    private static boolean isNumberStart(String s, int idx) {
        char c = s.charAt(idx);
        if (Character.isDigit(c)) {
            return true;
        }
        return c == '-' && idx + 1 < s.length() && Character.isDigit(s.charAt(idx + 1));
    }

    private static int scanNumber(String s, int start, boolean allowTypeSuffix) {
        int i = start;
        int n = s.length();
        if (s.charAt(i) == '-') {
            i++;
        }
        while (i < n && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) {
            i++;
        }
        if (allowTypeSuffix && i < n && "bBsSlLfFdD".indexOf(s.charAt(i)) >= 0) {
            i++;
        }
        return i;
    }
}
