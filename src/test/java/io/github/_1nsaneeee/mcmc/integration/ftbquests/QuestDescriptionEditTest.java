package io.github._1nsaneeee.mcmc.integration.ftbquests;

import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuestDescriptionEditTest {
    @Test void bindingRoundTripsAllLinesAndInlineHeader() {
        for (List<String> lines : List.of(List.<String>of(), List.of("a", "", "§a富文本", "  "),
                List.of("#!mcmc ns=pack", "## A", "", "B"))) {
            var edit = new QuestDescriptionEdit(lines, false);
            assertFalse(edit.canRemove());
            var bound = edit.bind("local:a", "", "340");
            assertEquals("#!markup resource=local:a width=340", bound.getFirst());
            var changed = new QuestDescriptionEdit(bound, false).bind("local:b", "markup:vanilla", "");
            assertEquals(lines, new QuestDescriptionEdit(changed, false).remove());
        }
    }

    @Test void mappingIsReadOnlyAndWidthIsValidated() {
        var edit = new QuestDescriptionEdit(List.of("Text"), true);
        assertFalse(edit.canRemove());
        assertThrows(IllegalStateException.class, edit::remove);
        assertFalse(QuestDescriptionEdit.validWidth("0"));
        assertFalse(QuestDescriptionEdit.validWidth("641"));
        assertFalse(QuestDescriptionEdit.validWidth("abcd"));
        assertTrue(QuestDescriptionEdit.validWidth(""));
        assertTrue(QuestDescriptionEdit.validWidth("160"));
        assertTrue(QuestDescriptionEdit.validWidth("640"));
        assertFalse(new QuestDescriptionEdit(List.of("#!markup resource=x width=bad"), false).editable());
        assertFalse(new QuestDescriptionEdit(List.of("#!markup src=x resource=y"), false).editable());
        assertFalse(new QuestDescriptionEdit(List.of("#!markup src=bad::id"), false).editable());
        assertFalse(new QuestDescriptionEdit(List.of("#!markup ns=../x"), false).editable());
    }

    @Test void preservesNamespaceAndExplicitWidth() {
        var original = List.of("#!mcmc doc=abc ns=pack w=340 theme=pack:t", "fallback");
        var edit = new QuestDescriptionEdit(original, true);
        assertEquals(original, edit.bind("pack:abc", "pack:t", "340"));
        assertEquals(List.of("#!markup resource=local:new namespace=pack width=380", "fallback"),
                edit.bind("local:new", "", "380"));
        assertTrue(edit.unchanged(original, true));
        assertFalse(edit.unchanged(List.of(), true));
        assertFalse(edit.unchanged(original, false));
    }
}
