package io.github._1nsaneeee.mcmc.document.ir;

/**
 * Immutable visual specification for the atomic Box container primitive.
 * Uses symbolic theme color references (e.g. "callout.tip.bg", "code.bg", "#RRGGBB")
 * so switching Themes never requires reparsing the document.
 */
public record BoxStyle(
        String bgColorRef,
        String borderColorRef,
        String leftAccentColorRef,
        int leftAccentWidth,
        int padTop,
        int padRight,
        int padBottom,
        int padLeft,
        int minHeight,
        int fixedWidth
) {
    public BoxStyle(
            String bgColorRef,
            String borderColorRef,
            String leftAccentColorRef,
            int leftAccentWidth,
            int padTop,
            int padRight,
            int padBottom,
            int padLeft,
            int minHeight
    ) {
        this(bgColorRef, borderColorRef, leftAccentColorRef, leftAccentWidth, padTop, padRight, padBottom, padLeft, minHeight, 0);
    }

    public static final BoxStyle PLAIN = new BoxStyle(null, null, null, 0, 0, 0, 0, 0, 0, 0);

    public static BoxStyle padded(String bgRef, String borderRef, int pad) {
        return new BoxStyle(bgRef, borderRef, null, 0, pad, pad, pad, pad, 0);
    }

    public static BoxStyle callout(String type) {
        return new BoxStyle(
                "callout." + type + ".bg",
                "divider.dark",
                "callout." + type + ".accent",
                3,
                6, 6, 6, 10,
                20
        );
    }

    public static BoxStyle blockQuote() {
        return new BoxStyle(null, null, "divider.dark", 3, 2, 2, 2, 10, 12);
    }

    public static BoxStyle divider() {
        return new BoxStyle("divider.dark", null, null, 0, 0, 0, 0, 0, 1);
    }
}
