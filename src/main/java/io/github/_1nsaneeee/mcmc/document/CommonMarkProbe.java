package io.github._1nsaneeee.mcmc.document;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Heading;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;

import java.util.ArrayList;
import java.util.List;

/**
 * P0 verification probe for bundled commonmark-java + GFM extensions.
 */
public final class CommonMarkProbe {
    private static final List<Extension> EXTENSIONS = List.of(
            TablesExtension.create(),
            StrikethroughExtension.create()
    );

    private static final Parser PARSER = Parser.builder()
            .extensions(EXTENSIONS)
            .build();

    private CommonMarkProbe() {
    }

    public static ParseSummary parse(String markdown) {
        Node document = PARSER.parse(markdown == null ? "" : markdown);
        List<String> headings = new ArrayList<>();
        int[] paragraphCount = {0};
        int[] tableCount = {0};

        document.accept(new AbstractVisitor() {
            @Override
            public void visit(Heading heading) {
                StringBuilder sb = new StringBuilder();
                heading.accept(new AbstractVisitor() {
                    @Override
                    public void visit(Text text) {
                        sb.append(text.getLiteral());
                    }
                });
                headings.add(sb.toString());
                visitChildren(heading);
            }

            @Override
            public void visit(Paragraph paragraph) {
                paragraphCount[0]++;
                visitChildren(paragraph);
            }

            @Override
            public void visit(org.commonmark.node.CustomBlock customBlock) {
                if (customBlock instanceof TableBlock) {
                    tableCount[0]++;
                }
                visitChildren(customBlock);
            }
        });

        return new ParseSummary(headings, paragraphCount[0], tableCount[0]);
    }

    public record ParseSummary(List<String> headings, int paragraphCount, int tableCount) {
    }
}
