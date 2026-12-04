package io.github._1nsaneeee.mcmc.integration.ftbquests;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class FtbQuestsHeaderParserTest {
    @Test
    void ignoresVanillaQuestDescriptionsWithoutOptInHeader() {
        assertTrue(FtbQuestsHeaderParser.parse(List.of()).isEmpty());
        assertTrue(FtbQuestsHeaderParser.parse(List.of("普通任务描述", "第二行")).isEmpty());
        assertTrue(FtbQuestsHeaderParser.parse(List.of("#!mcmc_other")).isEmpty());
    }

    @Test
    void parsesInlineOptInDocumentWithBlankLinesPreserved() {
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
        assertEquals("mcmc", h.namespace());
        assertEquals("# 蒸汽时代\n\n制作 <Item id=\"minecraft:furnace\" />", h.inlineBody());
    }

    @Test
    void parsesExternalResourceReferenceWithThemeWidthAndNamespace() {
        Optional<FtbQuestsHeaderParser.ParsedHeader> opt = FtbQuestsHeaderParser.parse(List.of(
                "#!mcmc resource=mcmc:demo theme=\"mcmc:industrial\" width=380 namespace=examplepack"
        ));
        assertTrue(opt.isPresent());
        FtbQuestsHeaderParser.ParsedHeader h = opt.get();
        assertTrue(h.isExternalResource());
        assertEquals("mcmc:demo", h.resourceId());
        assertEquals("mcmc:industrial", h.themeId());
        assertEquals(380, h.preferredWidth());
        assertEquals("examplepack", h.namespace());
    }
}
