package io.github._1nsaneeee.mcmc.integration.ftbquests;

import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import static io.github._1nsaneeee.mcmc.integration.ftbquests.FtbQuestsHeaderParser.ParsedHeader;

/** Only the first external header belongs to the picker. Everything below it is opaque. */
public final class QuestDescriptionEdit {
    private final List<String> original;
    private final ParsedHeader header;
    private final boolean mapped;

    public QuestDescriptionEdit(List<String> original, boolean mapped) {
        this.original = List.copyOf(original);
        this.header = FtbQuestsHeaderParser.parse(original).orElse(null);
        this.mapped = mapped;
    }

    public boolean unchanged(List<String> lines, boolean hasMapping) {
        return original.equals(lines) && mapped == hasMapping;
    }

    public String source() {
        if (header == null) return mapped ? "配置映射" : "任务正文";
        return header.isExternalResource() ? "外部文档" : "内联文档";
    }

    public boolean editable() {
        if (header == null) return true;
        // The reader accepts incomplete headers. Never silently rewrite unknown fields.
        var seen = new HashSet<String>();
        String[] words = original.getFirst().trim().split("\\s+");
        for (int i = 1; i < words.length; i++) {
            String[] pair = words[i].split("=", 2);
            if (pair.length != 2) return false;
            String key = switch (pair[0].toLowerCase(java.util.Locale.ROOT)) {
                case "resource", "doc", "src" -> "resource";
                case "namespace", "ns" -> "namespace";
                case "width", "w" -> "width";
                case "theme" -> "theme";
                default -> "";
            };
            String value = FtbQuestsHeaderParser.stripQuotes(pair[1]);
            if (key.isEmpty() || !seen.add(key) || value.isBlank()) return false;
            if (key.equals("width")) {
                if (!validWidth(value)) return false;
            } else if (key.equals("namespace")) {
                if (!value.matches("[a-z0-9_.-]+") || value.contains("..")) return false;
            } else if (!DocumentParser.isValidResourceIdFormat(value)) {
                return false;
            }
        }
        return true;
    }

    public boolean canRemove() {
        return header != null && header.isExternalResource() && editable();
    }

    public List<String> remove() {
        if (!canRemove()) throw new IllegalStateException("No editable external header");
        return original.subList(1, original.size());
    }

    public String removalEffect() {
        if (FtbQuestsHeaderParser.parse(remove()).isPresent()) return "恢复保留的 Markup 文档";
        return mapped ? "恢复配置映射" : "恢复任务正文";
    }

    static boolean validWidth(String value) {
        return value.isEmpty() || (value.matches("[0-9]{3}") && Integer.parseInt(value) >= 160
                && Integer.parseInt(value) <= 640);
    }

    static String qualified(ParsedHeader header) {
        String id = header.resourceId();
        return id.contains(":") ? id : header.namespace() + ":" + id;
    }

    List<String> bind(String id, String theme, String width) {
        if (!editable() || !validWidth(width)) throw new IllegalArgumentException("Invalid binding");
        if (canRemove() && id.equals(qualified(header)) && theme.equals(Objects.toString(header.themeId(), ""))
                && header.preferredWidth() == (width.isEmpty() ? 0 : Integer.parseInt(width))) return original;
        String line = FtbQuestsHeaderParser.MARKER + " resource=" + id;
        if (canRemove() && !header.namespace().equals("markup")) line += " namespace=" + header.namespace();
        if (!theme.isEmpty()) line += " theme=" + theme;
        if (!width.isEmpty()) line += " width=" + width;
        var lines = new ArrayList<>(original);
        if (canRemove()) lines.set(0, line);
        else lines.addFirst(line);
        return List.copyOf(lines);
    }
}
