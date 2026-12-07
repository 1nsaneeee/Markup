package io.github._1nsaneeee.mcmc.integration.ftbquests;

import io.github._1nsaneeee.mcmc.McmcMod;

import java.util.List;
import java.util.Optional;

/**
 * Pure-Java parser for FTB Quests opt-in "#!markup" description headers.
 * Examples:
 *   #!markup
 *   #!markup resource=markup:demo
 *   #!markup resource=markup:demo theme=markup:industrial
 *   #!markup theme=markup:dark_host namespace=examplepack
 */
public final class FtbQuestsHeaderParser {
    public static final String MARKER = "#!" + McmcMod.MOD_ID;
    private static final String LEGACY_MARKER = "#!mcmc";

    private FtbQuestsHeaderParser() {
    }

    public record ParsedHeader(
            String resourceId,
            String themeId,
            String namespace,
            int preferredWidth,
            String inlineBody
    ) {
        public boolean isExternalResource() {
            return resourceId != null && !resourceId.isBlank();
        }
    }

    public static Optional<ParsedHeader> parse(List<String> rawDescription) {
        if (rawDescription == null || rawDescription.isEmpty()) {
            return Optional.empty();
        }
        String firstLine = rawDescription.getFirst();
        if (firstLine == null) {
            return Optional.empty();
        }
        String trimmed = firstLine.trim();
        String marker = matchesMarker(trimmed, MARKER) ? MARKER : LEGACY_MARKER;
        if (!matchesMarker(trimmed, marker)) {
            return Optional.empty();
        }

        String resourceId = null;
        String themeId = null;
        String namespace = McmcMod.MOD_ID;
        int preferredWidth = 0;

        String rest = trimmed.substring(marker.length()).trim();
        if (!rest.isEmpty()) {
            for (String token : rest.split("\\s+")) {
                int eq = token.indexOf('=');
                if (eq <= 0 || eq >= token.length() - 1) {
                    continue;
                }
                String key = token.substring(0, eq).trim().toLowerCase(java.util.Locale.ROOT);
                String val = stripQuotes(token.substring(eq + 1).trim());
                if (val.isEmpty()) {
                    continue;
                }
                switch (key) {
                    case "resource", "src", "doc" -> resourceId = val;
                    case "theme" -> themeId = val;
                    case "namespace", "ns" -> namespace = val;
                    case "width", "w" -> {
                        try {
                            int parsed = Integer.parseInt(val);
                            if (parsed >= 160) {
                                preferredWidth = Math.min(640, parsed);
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    default -> {
                    }
                }
            }
        }

        String body = rawDescription.size() <= 1
                ? ""
                : String.join("\n", rawDescription.subList(1, rawDescription.size()));
        return Optional.of(new ParsedHeader(resourceId, themeId, namespace, preferredWidth, body));
    }

    private static boolean matchesMarker(String line, String marker) {
        return line.equals(marker) || line.startsWith(marker + " ");
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
