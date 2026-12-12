package io.github._1nsaneeee.mcmc.document;

import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.render.DocumentNavigation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DocumentIndexTest {
    @Test
    void indexesVisibleSectionsWithStableUnicodeAnchors() {
        var doc = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null).parse("""
                # First **Page**
                ## 熔炉
                <Box>Iron **Ingot**</Box>
                ## 熔炉
                [top](#first-page)
                """);
        var index = DocumentIndex.of("local:a", doc);
        assertEquals("First Page", index.title());
        assertEquals(0, index.blockFor("first-page"));
        assertEquals(3, index.blockFor("熔炉-1"));
        assertTrue(index.sections().get(1).matches("iron ingot"));
        assertEquals(new DocumentIndex.Target("local:a", "熔炉"), DocumentIndex.Target.parse("#熔炉", "local:a"));
        assertEquals(new DocumentIndex.Target("local:b", "first-page"), DocumentIndex.Target.parse("local:b.md#First Page", "local:a"));
    }

    @Test
    void usesTheCoverTitleWithoutHidingTheFirstTopLevelSection() {
        var doc = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null).parse("""
                <Row>
                <Column>
                # Markup QuickStart
                </Column>
                </Row>
                ## First steps
                """);
        var index = DocumentIndex.of("markup:quickstart", doc);
        assertEquals("Markup QuickStart", index.title());
        assertEquals(1, index.blockFor("first-steps"));
    }

    @Test
    void returnsThroughLocalAndCrossDocumentJumpsInOrder() {
        var history = new DocumentNavigation<Integer>("local:a");
        history.remember(30);
        history.open("local:b", 120);
        assertEquals(120, history.back());
        assertEquals("local:a", history.current());
        assertEquals(30, history.back());
        assertFalse(history.canGoBack());
    }
}
