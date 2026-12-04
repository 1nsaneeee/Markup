package io.github._1nsaneeee.mcmc.document;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import java.util.List;

class CommonMarkProbeTest {
    @Test
    void parsesHeadingsParagraphsAndGfmTable() {
        String md = """
                # 蒸汽时代

                制作熔炉，开启工业化进程。

                | 能力 | 状态 |
                | --- | --- |
                | 表格 | ~~待定~~ OK |
                """;

        CommonMarkProbe.ParseSummary summary = CommonMarkProbe.parse(md);
        assertIterableEquals(List.of("蒸汽时代"), summary.headings());
        assertEquals(1, summary.paragraphCount());
        assertEquals(1, summary.tableCount());
    }
}
