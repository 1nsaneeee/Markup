package io.github._1nsaneeee.mcmc.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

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

    private static final Map<String, String[]> RUNTIME_GLYPHS = new ConcurrentHashMap<>();
    private static volatile Map<String, String[]> resourceGlyphs = Map.of();

    private BuiltinPixelIcons() {
    }

    public static String normalizeName(String name) {
        if (name == null) {
            return null;
        }
        String norm = name.trim().toLowerCase(Locale.ROOT);
        if (norm.startsWith("icon:")) {
            norm = norm.substring(5).trim();
        }
        if (norm.isEmpty() || !norm.matches("[a-z0-9_.-]+")) {
            return null;
        }
        return norm;
    }

    public static String[] normalizeRows(List<String> rows) {
        if (rows == null || rows.isEmpty() || rows.size() > 16) {
            return null;
        }
        String[] out = new String[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            String row = rows.get(i);
            if (row == null || row.length() > 16) {
                return null;
            }
            out[i] = row;
        }
        return out;
    }

    public static Runnable registerRuntimeIcon(String name, List<String> rows) {
        String key = normalizeName(name);
        String[] normalized = normalizeRows(rows);
        if (key == null || normalized == null) {
            return () -> {};
        }
        RUNTIME_GLYPHS.put(key, normalized);
        return () -> RUNTIME_GLYPHS.remove(key, normalized);
    }

    public static void setResourceIcons(Map<String, String[]> icons) {
        if (icons == null || icons.isEmpty()) {
            resourceGlyphs = Map.of();
            return;
        }
        Map<String, String[]> copy = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> entry : icons.entrySet()) {
            String key = normalizeName(entry.getKey());
            if (key != null && entry.getValue() != null && entry.getValue().length > 0 && entry.getValue().length <= 16) {
                copy.put(key, entry.getValue().clone());
            }
        }
        resourceGlyphs = Map.copyOf(copy);
    }

    /**
     * Parses a custom icon JSON file:
     * either a string array {@code ["..#..", ...]} or an object {@code {"name":"mana","rows":["..#..", ...]}}.
     */
    public static Optional<Map.Entry<String, String[]>> parseIconJson(String fallbackName, String json) {
        if (json == null || json.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonElement root = JsonParser.parseString(json);
            String name = fallbackName;
            JsonArray arr = null;
            if (root.isJsonArray()) {
                arr = root.getAsJsonArray();
            } else if (root.isJsonObject()) {
                JsonObject obj = root.getAsJsonObject();
                if (obj.has("name") && obj.get("name").isJsonPrimitive()) {
                    name = obj.get("name").getAsString();
                }
                if (obj.has("rows") && obj.get("rows").isJsonArray()) {
                    arr = obj.getAsJsonArray("rows");
                } else if (obj.has("glyph") && obj.get("glyph").isJsonArray()) {
                    arr = obj.getAsJsonArray("glyph");
                }
            }
            String key = normalizeName(name);
            if (key == null || arr == null) {
                return Optional.empty();
            }
            List<String> rows = new ArrayList<>(arr.size());
            for (JsonElement el : arr) {
                if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
                    return Optional.empty();
                }
                rows.add(el.getAsString());
            }
            String[] normalized = normalizeRows(rows);
            return normalized == null ? Optional.empty() : Optional.of(Map.entry(key, normalized));
        } catch (JsonSyntaxException ex) {
            return Optional.empty();
        }
    }

    public static List<String> listIconNames() {
        Set<String> names = new TreeSet<>(GLYPHS.keySet());
        names.addAll(resourceGlyphs.keySet());
        names.addAll(RUNTIME_GLYPHS.keySet());
        return List.copyOf(names);
    }

    private static String[] resolveRows(String name) {
        String key = normalizeName(name);
        if (key == null) {
            return null;
        }
        String[] runtime = RUNTIME_GLYPHS.get(key);
        if (runtime != null) {
            return runtime;
        }
        String[] res = resourceGlyphs.get(key);
        if (res != null) {
            return res;
        }
        return GLYPHS.get(key);
    }

    public static boolean hasIcon(String name) {
        return resolveRows(name) != null;
    }

    public static boolean render(GuiGraphicsExtractor graphics, String name, int x, int y, int tintArgb) {
        String[] rows = resolveRows(name);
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
