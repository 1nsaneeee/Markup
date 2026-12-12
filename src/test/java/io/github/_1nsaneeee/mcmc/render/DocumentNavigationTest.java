package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import org.junit.jupiter.api.Test;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DocumentNavigationTest {
    @Test void backRestoresDestinationEvenForInlineAndSameContent() {
        var nav = new DocumentNavigation<Integer>(null);
        nav.open("A", 23);
        nav.open("B", 80);
        nav.open("B", 10);
        assertEquals(80, nav.back());
        assertEquals("A", nav.current());
        assertEquals(23, nav.back());
        assertNull(nav.current());
        assertFalse(nav.canGoBack());
        for (int n = 0; n < 20; n++) nav.open("doc" + n, n);
        for (int n = 19; n >= 4; n--) assertEquals(n, nav.back());
        assertFalse(nav.canGoBack());
    }

    private ReadingPosition.Mark mark(String text, int y) {
        return new ReadingPosition.Mark(BlockNode.Flow.paragraph(
                List.of(new InlineNode.TextSpan(text, TextStyle.PLAIN))), y);
    }

    @Test void anchorSurvivesInsertionsAndDeletes() {
        var anchor = ReadingPosition.at(List.of(mark("A", 0), mark("B", 40), mark("C", 80)), 45);
        assertEquals(65, anchor.restore(List.of(mark("intro", 0), mark("A", 20), mark("B", 60), mark("C", 100))));
        assertEquals(5, anchor.restore(List.of(mark("A", 0), mark("C", 40))));
        assertEquals(45, anchor.restore(List.of()));
    }
}
