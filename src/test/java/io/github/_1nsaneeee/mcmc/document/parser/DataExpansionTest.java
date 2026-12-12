package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.data.ItemContextData;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DataExpansionTest {
    private final DocumentParser parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null,
            new VariableStore(Map.of("local", VariableStore.parseGlobalsJson("""
                    {"rows":[{"name":"a","ok":true},{"name":"b","ok":false}],"ids":[4,7],"empty":[]}
                    """))));

    @Test
    void selectsOneBranchAndRestoresNestedScopes() {
        var doc = parser.parse("""
                <ForEach source="pack.rows" as="row">
                  <When has="row.ok">
                    <ForEach source="pack.ids" as="id">{{ row.name }}-{{ id.value }}</ForEach>
                    <Else>skip-{{ row.name }}</Else>
                  </When>
                </ForEach>
                <ForEach source="pack.empty" as="row"><Fallback>empty</Fallback></ForEach>
                {{ row.name }}
                """, "local");
        assertEquals(4, doc.blocks().size());
        assertEquals(2, assertInstanceOf(BlockNode.Flex.class, doc.blocks().getFirst()).children().size());
        String text = doc.blocks().toString();
        assertTrue(text.contains("a-4") && text.contains("a-7") && text.contains("skip-b") && text.contains("empty"));
        assertEquals(1, doc.diagnostics().size());
        assertEquals("UNDEFINED_VARIABLE", doc.diagnostics().getFirst().code());
    }

    @Test
    void treatsEmptyCollectionsAsFalseAndSkipsUnselectedIncludes() {
        var doc = parser.parse("""
                <When has="pack.empty">
                  <Include src="unreachable" />
                  <Else>nothing here</Else>
                </When>
                """, "local");
        assertTrue(doc.blocks().toString().contains("nothing here"));
        assertTrue(doc.diagnostics().isEmpty());
    }

    @Test
    void rendersItemModifiersAsDataAndNeverAsMarkup() {
        var item = new ItemContextData("tool", "Tool", 1, 0, 1, List.of(new ItemContextData.ModifierEntry(
                "power", "<Box />", false, "any", 3, ItemContextData.Operation.ADD_VALUE)));
        var doc = parser.parse("<ForEach source=\"item.modifiers\" as=\"m\">{{ m.name }} {{ m.amount }}</ForEach>",
                "local", item.variables());
        assertTrue(doc.blocks().toString().contains("<Box /> 3"));
        assertTrue(doc.diagnostics().isEmpty());
    }

    @Test
    void rejectsOversizedListsAndReservedNames() {
        var data = VariableStore.parseGlobalsJson("{\"ids\":[" + "0,".repeat(64) + "1]}");
        var limited = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null, new VariableStore(Map.of("local", data)));
        var doc = limited.parse("""
                <ForEach source="pack.ids" as="id">too many</ForEach>
                <ForEach source="pack.ids" as="item">reserved</ForEach>
                """, "local");
        assertTrue(doc.blocks().isEmpty());
        assertEquals(List.of("LOOP_LIMIT", "INVALID_LOOP"), doc.diagnostics().stream().map(d -> d.code()).toList());
    }
}
