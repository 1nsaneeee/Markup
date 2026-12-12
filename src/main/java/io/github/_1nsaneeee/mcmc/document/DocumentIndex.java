package io.github._1nsaneeee.mcmc.document;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Index the same lowered content the player reads, including generated template text. */
public record DocumentIndex(String id, String title, List<Section> sections) {
    public record Section(String heading, String anchor, int block, String text) {
        public boolean matches(String query) {
            return heading.toLowerCase(Locale.ROOT).contains(query) || text.contains(query);
        }
    }

    public record Target(String id, String anchor) {
        public static Target parse(String raw, String current) {
            int hash = raw.indexOf('#');
            String path = (hash < 0 ? raw : raw.substring(0, hash)).trim();
            if (path.isEmpty()) path = current;
            if (path.endsWith(".md")) path = path.substring(0, path.length() - 3);
            if (!path.contains(":")) path = "markup:" + path;
            return new Target(path, hash < 0 ? "" : slug(raw.substring(hash + 1)));
        }
    }

    private static String slug(String title) {
        return title.strip().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}_\\s-]", "")
                .strip().replaceAll("\\s+", "-");
    }

    public static DocumentIndex of(String id, Document document) {
        List<Section> sections = new ArrayList<>();
        Set<String> used = new HashSet<>();
        Map<String, Integer> suffixes = new HashMap<>();
        String heading = "", anchor = "";
        String title = document.blocks().stream().map(DocumentIndex::titleOf)
                .filter(value -> !value.isBlank()).findFirst().orElse(id);
        int start = 0;
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < document.blocks().size(); i++) {
            BlockNode block = document.blocks().get(i);
            if (block instanceof BlockNode.Flow flow && flow.isSectionHeader()) {
                if (!heading.isEmpty() || !body.isEmpty()) sections.add(section(heading, anchor, start, body));
                body.setLength(0);
                appendText(flow, body);
                heading = body.toString().strip();
                String base = slug(heading);
                if (base.isEmpty()) base = "section";
                anchor = base;
                while (!used.add(anchor)) anchor = base + "-" + suffixes.merge(base, 1, Integer::sum);
                start = i;
                body.setLength(0);
            } else {
                appendText(block, body);
                body.append('\n');
            }
        }
        sections.add(section(heading, anchor, start, body));
        return new DocumentIndex(id, title, List.copyOf(sections));
    }

    // Cover pages often put their H1 inside a Row next to a logo. It is still the document title,
    // even though only top-level headings have independent scroll positions.
    private static String titleOf(BlockNode node) {
        return switch (node) {
            case BlockNode.Flow flow when flow.isSectionHeader() -> {
                StringBuilder text = new StringBuilder();
                appendInline(flow.children(), text);
                yield text.toString().strip();
            }
            case BlockNode.Flex flex -> flex.children().stream().map(child -> titleOf(child.node()))
                    .filter(value -> !value.isBlank()).findFirst().orElse("");
            case BlockNode.Box box -> box.children().stream().map(DocumentIndex::titleOf)
                    .filter(value -> !value.isBlank()).findFirst().orElse("");
            case BlockNode.Grid grid -> grid.children().stream().map(DocumentIndex::titleOf)
                    .filter(value -> !value.isBlank()).findFirst().orElse("");
            default -> "";
        };
    }

    private static Section section(String heading, String anchor, int block, StringBuilder text) {
        return new Section(heading, anchor, block, text.toString().toLowerCase(Locale.ROOT));
    }

    public int blockFor(String anchor) {
        return sections.stream().filter(s -> s.anchor().equals(anchor)).mapToInt(Section::block).findFirst().orElse(-1);
    }

    private static void appendText(BlockNode block, StringBuilder out) {
        switch (block) {
            case BlockNode.Box box -> box.children().forEach(c -> appendText(c, out));
            case BlockNode.Flex flex -> flex.children().forEach(c -> appendText(c.node(), out));
            case BlockNode.Grid grid -> grid.children().forEach(c -> appendText(c, out));
            case BlockNode.Flow flow -> appendInline(flow.children(), out);
            case BlockNode.External ext -> out.append(ext.targetId());
            case BlockNode.Empty ignored -> {}
        }
    }

    private static void appendInline(List<InlineNode> nodes, StringBuilder out) {
        for (var node : nodes) {
            switch (node) {
                case InlineNode.TextSpan text -> out.append(text.text());
                case InlineNode.Group group -> appendInline(group.children(), out);
                case InlineNode.Item item -> out.append(item.itemId());
                case InlineNode.External ext -> out.append(ext.targetId());
                default -> out.append(' ');
            }
        }
    }
}
