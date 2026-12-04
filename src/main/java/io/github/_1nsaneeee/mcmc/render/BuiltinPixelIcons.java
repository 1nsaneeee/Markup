package io.github._1nsaneeee.mcmc.render;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Map;

/**
 * Built-in crisp 9x9 tintable pixel-art icon sprites for semantic tokens and stats.
 * Icons automatically adopt the active Theme's semantic color (no duplicate light/dark PNGs needed).
 * Legend: '.' = transparent, '#' = primary tint color, '+' = brighter highlight tint.
 */
public final class BuiltinPixelIcons {
    private static final Map<String, String[]> GLYPHS = Map.ofEntries(
            Map.entry("energy", new String[]{
                    "....##...",
                    "...##....",
                    "..##+....",
                    ".######..",
                    "....##...",
                    "...+#....",
                    "..##.....",
                    ".##......",
                    "........."
            }),
            Map.entry("heat", new String[]{
                    "....#....",
                    "...##....",
                    "..##+#...",
                    ".##++##..",
                    ".##++##..",
                    ".###+##..",
                    "..#####..",
                    "...###...",
                    "........."
            }),
            Map.entry("danger", new String[]{
                    "....#....",
                    "...###...",
                    "...#+#...",
                    "..##+##..",
                    "..##+##..",
                    ".###+###.",
                    ".#######.",
                    "###+#+###",
                    "#########"
            }),
            Map.entry("material", new String[]{
                    "...###...",
                    ".##+++##.",
                    "###+++###",
                    "####+####",
                    "####.####",
                    "####.####",
                    ".###.###.",
                    "...###...",
                    "........."
            }),
            Map.entry("fluid", new String[]{
                    "....#....",
                    "...###...",
                    "..##+##..",
                    ".##++###.",
                    ".##+####.",
                    ".#######.",
                    "..#####..",
                    "...###...",
                    "........."
            }),
            Map.entry("stress", new String[]{
                    "...#.#...",
                    ".#.###.#.",
                    "..#####..",
                    "###...###",
                    "..#...#..",
                    "###...###",
                    "..#####..",
                    ".#.###.#.",
                    "...#.#..."
            }),
            Map.entry("time", new String[]{
                    "..#####..",
                    ".##...##.",
                    "##..+..##",
                    "##..+..##",
                    "##..+++##",
                    "##.....##",
                    ".##...##.",
                    "..#####..",
                    "........."
            }),
            Map.entry("tip", new String[]{
                    "..#####..",
                    ".##+++##.",
                    ".##+++##.",
                    "..#####..",
                    "...###...",
                    "...###...",
                    "....#....",
                    "...###...",
                    "........."
            }),
            Map.entry("info", new String[]{
                    "..#####..",
                    ".###+###.",
                    "####+####",
                    "#########",
                    "####+####",
                    "####+####",
                    ".###+###.",
                    "..#####..",
                    "........."
            }),
            Map.entry("heart", new String[]{
                    ".........",
                    ".##...##.",
                    "#+##.###.",
                    "#++#####.",
                    ".#######.",
                    "..#####..",
                    "...###...",
                    "....#....",
                    "........."
            }),
            Map.entry("check", new String[]{
                    ".........",
                    ".......##",
                    "......##.",
                    ".....##..",
                    "#...##...",
                    "##.##....",
                    ".###.....",
                    "..#......",
                    "........."
            }),
            Map.entry("star", new String[]{
                    "....#....",
                    "....#....",
                    "..#####..",
                    "###+++###",
                    "..#####..",
                    "..##.##..",
                    ".##...##.",
                    ".........",
                    "........."
            })
    );

    private BuiltinPixelIcons() {
    }

    public static boolean hasIcon(String name) {
        return name != null && GLYPHS.containsKey(name.toLowerCase(java.util.Locale.ROOT));
    }

    public static boolean render(GuiGraphics graphics, String name, int x, int y, int tintArgb) {
        if (name == null) {
            return false;
        }
        String[] rows = GLYPHS.get(name.toLowerCase(java.util.Locale.ROOT));
        if (rows == null) {
            return false;
        }
        int highlight = brighten(tintArgb);
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            for (int c = 0; c < row.length(); c++) {
                char ch = row.charAt(c);
                if (ch == '#') {
                    graphics.fill(x + c, y + r, x + c + 1, y + r + 1, tintArgb);
                } else if (ch == '+') {
                    graphics.fill(x + c, y + r, x + c + 1, y + r + 1, highlight);
                }
            }
        }
        return true;
    }

    private static int brighten(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 55);
        int g = Math.min(255, ((argb >>> 8) & 0xFF) + 55);
        int b = Math.min(255, (argb & 0xFF) + 55);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
