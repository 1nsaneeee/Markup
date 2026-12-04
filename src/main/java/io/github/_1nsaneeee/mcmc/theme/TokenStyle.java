package io.github._1nsaneeee.mcmc.theme;

/**
 * Visual style resolved from a Theme for a semantic token style key.
 */
public record TokenStyle(
        Integer color,
        String iconTexture,
        boolean bold,
        boolean italic
) {
    public static final TokenStyle DEFAULT = new TokenStyle(null, null, false, false);
}
