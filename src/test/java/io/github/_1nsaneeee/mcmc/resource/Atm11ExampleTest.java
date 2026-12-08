package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class Atm11ExampleTest {
    // "First Things First" in the ATM11 0.16.0-beta Applied Energistics 2 chapter.
    private static final String CHARGER_QUEST = "68B0B3DAF1145191";
    private static final Set<String> DEMO_ITEMS = Set.of(
            "ae2:charger", "ae2:certus_quartz_crystal", "ae2:charged_certus_quartz_crystal", "ae2:inscriber");

    @Test
    void chargerQuestBindsToAValidLocalDocumentWithTheMachineRecipe() throws IOException {
        var bindings = new FtbQuestsBindings(
                FtbQuestsBindings.parseJson("local", fixture("bindings/ftbquests.json")));
        var binding = bindings.resolve(CHARGER_QUEST).orElseThrow();
        assertEquals(1, bindings.size(), "The example must not bind unrelated quests");
        assertEquals("local", binding.namespace());
        assertTrue(binding.resourceId().startsWith("local:"));
        var documentName = binding.resourceId().substring("local:".length());
        var document = new DocumentParser(BuiltinComponents.createDefaultRegistry(), DEMO_ITEMS::contains)
                .parse(fixture("documents/" + documentName + ".md"), binding.namespace());
        assertEquals(0, document.diagnostics().size(), () -> document.diagnostics().toString());
        assertTrue(document.blocks().stream().anyMatch(node ->
                node instanceof BlockNode.External external
                        && "recipe".equals(external.providerId())
                        && "ae2:charger/charged_certus_quartz_crystal".equals(external.targetId())));
    }

    private static String fixture(String name) throws IOException {
        try (var stream = Atm11ExampleTest.class.getResourceAsStream("/atm11/" + name)) {
            assertNotNull(stream, () -> "Missing ATM11 example fixture: " + name);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
