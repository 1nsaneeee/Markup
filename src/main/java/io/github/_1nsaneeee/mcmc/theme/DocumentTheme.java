package io.github._1nsaneeee.mcmc.theme;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * Visual theme tokens for document content rendering (typography, spacing, semantic token styles, slots, host adaptation).
 */
public record DocumentTheme(
        String id,
        ResourceLocation fontId,
        int panelBg,
        int panelHighlight,
        int panelShadow,
        int panelOuterBorder,
        int textColor,
        int mutedTextColor,
        int headingColor,
        int linkColor,
        boolean textDropShadow,
        int dividerLight,
        int dividerDark,
        int codeBg,
        int codeBorder,
        int codeTextColor,
        int tableHeaderBg,
        int tableBorderColor,
        int slotBg,
        int slotBorderDark,
        int slotBorderLight,
        int paragraphSpacing,
        int sectionSpacing,
        Map<String, Integer> namedColors,
        Map<String, TokenStyle> tokenStyles
) {
    public DocumentTheme {
        namedColors = namedColors == null ? Map.of() : Map.copyOf(namedColors);
        tokenStyles = tokenStyles == null ? Map.of() : Map.copyOf(tokenStyles);
    }

    /**
     * Returns a tighter spacing variant tailored for in-game item tooltips so cards read like
     * compact RPG item panels rather than long-form documents.
     */
    public DocumentTheme compactForTooltip() {
        return new DocumentTheme(
                id, fontId, panelBg, panelHighlight, panelShadow, panelOuterBorder,
                textColor, mutedTextColor, headingColor, linkColor, textDropShadow,
                dividerLight, dividerDark, codeBg, codeBorder, codeTextColor,
                tableHeaderBg, tableBorderColor, slotBg, slotBorderDark, slotBorderLight,
                Math.min(paragraphSpacing, 2),
                Math.min(sectionSpacing, 4),
                namedColors, tokenStyles
        );
    }

    private static final Map<String, Integer> DEFAULT_LIGHT_COLORS = Map.of(
            "energy", 0xFFB06D00,
            "heat", 0xFFB83B24,
            "danger", 0xFFC22B2B,
            "material", 0xFF2B6CB0
    );

    private static final Map<String, TokenStyle> DEFAULT_LIGHT_STYLES = Map.of(
            "energy", new TokenStyle(0xFFB06D00, "icon:energy", true, false),
            "heat", new TokenStyle(0xFFB83B24, "icon:heat", true, false),
            "danger", new TokenStyle(0xFFC22B2B, "icon:danger", true, false),
            "material", new TokenStyle(0xFF2B6CB0, "icon:material", true, false)
    );

    private static final Map<String, Integer> DEFAULT_DARK_COLORS = Map.of(
            "energy", 0xFFE9B65C,
            "heat", 0xFFE87962,
            "danger", 0xFFE16A66,
            "material", 0xFF7AB8FF
    );

    private static final Map<String, TokenStyle> DEFAULT_DARK_STYLES = Map.of(
            "energy", new TokenStyle(0xFFE9B65C, "icon:energy", true, false),
            "heat", new TokenStyle(0xFFE87962, "icon:heat", true, false),
            "danger", new TokenStyle(0xFFE16A66, "icon:danger", true, false),
            "material", new TokenStyle(0xFF7AB8FF, "icon:material", true, false)
    );

    /**
     * Classic Minecraft vanilla GUI light-stone panel theme.
     */
    public static final DocumentTheme VANILLA = new DocumentTheme(
            "mcmc:vanilla",
            null,
            0xFFC6C6C6,
            0xFFFFFFFF,
            0xFF555555,
            0xFF000000,
            0xFF2B2B2B,
            0xFF5A5A5A,
            0xFF1F1F1F,
            0xFF2255AA,
            false,
            0xFFFFFFFF,
            0xFF8B8B8B,
            0xFFD8D8D8,
            0xFF8B8B8B,
            0xFF333333,
            0xFFB4B4B4,
            0xFF7A7A7A,
            0xFF8B8B8B,
            0xFF373737,
            0xFFFFFFFF,
            6,
            10,
            DEFAULT_LIGHT_COLORS,
            DEFAULT_LIGHT_STYLES
    );

    /**
     * Dark-host theme suitable for dark quest/book panels (e.g. FTB Quests dark skin).
     */
    public static final DocumentTheme DARK_HOST = new DocumentTheme(
            "mcmc:dark_host",
            null,
            0xE622242A,
            0xFF3D424D,
            0xFF111216,
            0xFF0A0B0D,
            0xFFE2E6EE,
            0xFFA2ABB8,
            0xFFF2C97D,
            0xFF7AB8FF,
            true,
            0xFF3E4450,
            0xFF15181E,
            0xFF1A1D24,
            0xFF3A404D,
            0xFFD4DEEC,
            0xFF2D313B,
            0xFF444A58,
            0xFF525763,
            0xFF202229,
            0xFF7A808F,
            6,
            10,
            DEFAULT_DARK_COLORS,
            DEFAULT_DARK_STYLES
    );

    public TokenStyle resolveTokenStyle(String styleName) {
        if (styleName == null || styleName.isBlank()) {
            return TokenStyle.DEFAULT;
        }
        return this.tokenStyles.getOrDefault(styleName, TokenStyle.DEFAULT);
    }

    /**
     * Resolves a symbolic color reference (e.g. "text", "heading", "divider.dark", "callout.tip.bg",
     * named theme color, or "#RRGGBB"/"#AARRGGBB") to an ARGB integer.
     */
    public Integer resolveColorRef(String ref) {
        if (ref == null || ref.isBlank()) {
            return null;
        }
        String key = ref.trim();
        if (key.startsWith("#")) {
            return ThemeJsonLoader.parseHexColor(key);
        }
        if (key.startsWith("callout.") && key.endsWith(".bg")) {
            String type = key.substring("callout.".length(), key.length() - ".bg".length());
            return calloutBackground(type);
        }
        if (key.startsWith("callout.") && key.endsWith(".accent")) {
            String type = key.substring("callout.".length(), key.length() - ".accent".length());
            return calloutAccent(type);
        }
        if (key.startsWith("syntax.")) {
            String kindName = key.substring("syntax.".length()).toUpperCase(java.util.Locale.ROOT);
            try {
                var kind = io.github._1nsaneeee.mcmc.document.syntax.CodeSyntaxHighlighter.TokenKind.valueOf(kindName);
                return syntaxColor(kind);
            } catch (IllegalArgumentException ignored) {
                return this.codeTextColor;
            }
        }
        Integer named = this.namedColors.get(key);
        if (named != null) {
            return named;
        }
        return switch (key) {
            case "text" -> this.textColor;
            case "muted" -> this.mutedTextColor;
            case "heading" -> this.headingColor;
            case "link" -> this.linkColor;
            case "surface", "panel.bg" -> this.panelBg;
            case "divider.dark" -> this.dividerDark;
            case "divider.light" -> this.dividerLight;
            case "code.bg" -> this.codeBg;
            case "code.border" -> this.codeBorder;
            case "table.header" -> this.tableHeaderBg;
            case "table.border" -> this.tableBorderColor;
            default -> {
                TokenStyle ts = this.tokenStyles.get(key);
                yield ts != null ? ts.color() : null;
            }
        };
    }

    public int calloutAccent(String type) {
        return switch (type) {
            case "tip" -> 0xFF3A8F4A;
            case "warning" -> 0xFFC47F17;
            case "danger" -> 0xFFC23B3B;
            default -> 0xFF3366B8;
        };
    }

    public int calloutBackground(String type) {
        if (!textDropShadow) {
            return switch (type) {
                case "tip" -> 0xFFBDD4BE;
                case "warning" -> 0xFFD9CCA8;
                case "danger" -> 0xFFD9B8B8;
                default -> 0xFFBAC8DC;
            };
        }
        return switch (type) {
            case "tip" -> 0xCC1E3024;
            case "warning" -> 0xCC332A19;
            case "danger" -> 0xCC361E1E;
            default -> 0xCC1D283A;
        };
    }

    public int syntaxColor(io.github._1nsaneeee.mcmc.document.syntax.CodeSyntaxHighlighter.TokenKind kind) {
        boolean dark = this.textDropShadow;
        return switch (kind) {
            case KEYWORD -> dark ? 0xFFC792EA : 0xFF7B219F;
            case STRING -> dark ? 0xFFA5D687 : 0xFF227A2E;
            case NUMBER -> dark ? 0xFFF7B977 : 0xFFB85B00;
            case COMMENT -> dark ? 0xFF7A8599 : 0xFF6E7781;
            case KEY -> dark ? 0xFF82AAFF : 0xFF1A56B0;
            case BOOLEAN -> dark ? 0xFFFF869A : 0xFFA62639;
            case SELECTOR -> dark ? 0xFF66D9EF : 0xFF0B7285;
            case TAG -> dark ? 0xFFE5C07B : 0xFF8C5311;
            case PUNCTUATION -> dark ? 0xFF9AA5B8 : 0xFF555555;
            case PLAIN -> this.codeTextColor;
        };
    }
}
