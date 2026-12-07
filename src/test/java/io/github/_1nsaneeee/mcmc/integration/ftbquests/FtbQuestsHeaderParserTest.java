package io.github._1nsaneeee.mcmc.integration.ftbquests;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class FtbQuestsHeaderParserTest {
    @Test
    void recognisesMarkupHeaderAndDefaultsToTheMarkupNamespace() {
        var header = FtbQuestsHeaderParser.parse(List.of("#!markup resource=local:hello")).orElseThrow();
        assertEquals("local:hello", header.resourceId());
        assertEquals("markup", header.namespace());
        assertTrue(FtbQuestsHeaderParser.parse(List.of("#!markup_other")).isEmpty());
    }

    @Test
    void ignoresVanillaQuestDescriptionsWithoutOptInHeader() {
        assertTrue(FtbQuestsHeaderParser.parse(List.of()).isEmpty());
        assertTrue(FtbQuestsHeaderParser.parse(List.of("普通任务描述", "第二行")).isEmpty());
        assertTrue(FtbQuestsHeaderParser.parse(List.of("#!mcmc_other")).isEmpty());
    }

    @Test
    void parsesLegacyInlineOptInDocumentWithBlankLinesPreserved() {
        Optional<FtbQuestsHeaderParser.ParsedHeader> opt = FtbQuestsHeaderParser.parse(List.of(
                "#!mcmc",
                "# 蒸汽时代",
                "",
                "制作 <Item id=\"minecraft:furnace\" />"
        ));
        assertTrue(opt.isPresent());
        FtbQuestsHeaderParser.ParsedHeader h = opt.get();
        assertFalse(h.isExternalResource());
        assertNull(h.themeId());
        assertEquals("markup", h.namespace());
        assertEquals("# 蒸汽时代\n\n制作 <Item id=\"minecraft:furnace\" />", h.inlineBody());
    }

    @Test
    void parsesExternalResourceReferenceWithThemeWidthAndNamespace() {
        Optional<FtbQuestsHeaderParser.ParsedHeader> opt = FtbQuestsHeaderParser.parse(List.of(
                "#!markup resource=markup:demo theme=\"markup:industrial\" width=380 namespace=examplepack"
        ));
        assertTrue(opt.isPresent());
        FtbQuestsHeaderParser.ParsedHeader h = opt.get();
        assertTrue(h.isExternalResource());
        assertEquals("markup:demo", h.resourceId());
        assertEquals("markup:industrial", h.themeId());
        assertEquals(380, h.preferredWidth());
        assertEquals("examplepack", h.namespace());
    }
}
