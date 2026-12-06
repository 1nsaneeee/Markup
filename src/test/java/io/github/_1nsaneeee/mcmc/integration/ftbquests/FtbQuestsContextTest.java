package io.github._1nsaneeee.mcmc.integration.ftbquests;

import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import org.junit.jupiter.api.Test;

import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FtbQuestsContextTest {

    @Test
    void parsesQuestLinkTargetsSafely() {
        assertEquals(OptionalLong.of(0x7A1B2C3D4E5F6789L), FtbQuestsContext.parseQuestLinkTarget("quest:7A1B2C3D4E5F6789"));
        assertEquals(OptionalLong.of(0x1AL), FtbQuestsContext.parseQuestLinkTarget("QUEST: #1a "));
        assertTrue(FtbQuestsContext.parseQuestLinkTarget("local:demo").isEmpty());
        assertTrue(FtbQuestsContext.parseQuestLinkTarget("quest:not_hex").isEmpty());
        assertTrue(FtbQuestsContext.parseQuestLinkTarget("").isEmpty());
    }

    @Test
    void questVariablesDriveWhenConditionalBlocks() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        String source = """
                # {{ quest.title }} ({{ quest.id }})

                <When var="quest.completed" eq="false">
                Progress: {{ quest.progress }}%
                </When>

                <When var="quest.completed" eq="true">
                Quest Done!
                </When>
                """;

        var inProgress = parser.parse(source, "local", FtbQuestsContext.buildVariables("000000000000001A", "Steam Age", false, 45));
        String pDump = inProgress.blocks().toString();
        assertTrue(pDump.contains("Steam Age"));
        assertTrue(pDump.contains("45%"));
        assertFalse(pDump.contains("Quest Done!"));

        var completed = parser.parse(source, "local", FtbQuestsContext.buildVariables("000000000000001A", "Steam Age", true, 100));
        String cDump = completed.blocks().toString();
        assertTrue(cDump.contains("Quest Done!"));
        assertFalse(cDump.contains("Progress:"));
    }
}
