package io.github._1nsaneeee.mcmc.document.ir;

/**
 * Immutable inline text styling flags.
 */
public record TextStyle(
        boolean bold,
        boolean italic,
        boolean strikethrough,
        boolean underline,
        boolean code,
        Integer colorOverride
) {
    public static final TextStyle PLAIN = new TextStyle(false, false, false, false, false, null);

    public TextStyle withBold(boolean value) {
        return new TextStyle(value, italic, strikethrough, underline, code, colorOverride);
    }

    public TextStyle withItalic(boolean value) {
        return new TextStyle(bold, value, strikethrough, underline, code, colorOverride);
    }

    public TextStyle withStrikethrough(boolean value) {
        return new TextStyle(bold, italic, value, underline, code, colorOverride);
    }

    public TextStyle withUnderline(boolean value) {
        return new TextStyle(bold, italic, strikethrough, value, code, colorOverride);
    }

    public TextStyle withCode(boolean value) {
        return new TextStyle(bold, italic, strikethrough, underline, value, colorOverride);
    }

    public TextStyle withColor(Integer argb) {
        return new TextStyle(bold, italic, strikethrough, underline, code, argb);
    }
}
