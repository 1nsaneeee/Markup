package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HostPreviewsTest {
    @TempDir Path root;
    private final HostPreviews hosts = new HostPreviews();
    private long now;

    @AfterEach void close() {
        hosts.clear();
    }

    @Test void previewRequiresAnExplicitBoolean() {
        assertFalse(McmcClientConfig.DEFAULT.livePreview());
        assertFalse(McmcClientConfig.parseJson("{}").livePreview());
        assertFalse(McmcClientConfig.parseJson("{\"livePreview\":\"true\"}").livePreview());
        assertFalse(new McmcClientConfig(false, List.of(), 0, true, null, null).livePreview());
        assertTrue(McmcClientConfig.parseJson("{\"livePreview\":true}").livePreview());
    }

    private Document poll(String id, String inline, int count) {
        return hosts.read(root, id, "local", inline, Map.of("item.count", new TypedValue.IntVal(count)), now += 100);
    }

    private Document await(String id, String inline, int count, String expected) throws InterruptedException {
        for (int i = 0; i < 500; i++) {
            var doc = poll(id, inline, count);
            if (doc != null && doc.blocks().toString().contains(expected)) return doc;
            Thread.sleep(3);
        }
        return fail("No live content for " + expected);
    }

    @Test void sameFileUsesSeparateItemContextsAndExpiresWithoutLeakingTheOverlay() throws Exception {
        var source = Files.createDirectories(root.resolve("documents")).resolve("shared.md");
        Files.writeString(source, "Amount {{ item.count }}");
        var first = await("shared", null, 17, "17");
        var second = await("local:shared", null, 28, "28");
        assertSame(first, poll("local:shared", null, 17));
        assertNotEquals(first.sourceHash(), second.sourceHash());
        Files.writeString(source, "<Box>broken");
        for (int i = 0; i < 20; i++) {
            Thread.sleep(3);
            assertSame(first, poll("shared", null, 17));
            assertSame(second, poll("shared", null, 28));
        }
        Files.writeString(source, "New {{ item.count }}");
        assertTrue(await("shared", null, 17, "New").blocks().toString().contains("17"));
        assertTrue(await("shared", null, 28, "New").blocks().toString().contains("28"));
        assertTrue(McmcResourceManager.INSTANCE.loadDocument("local:shared").isEmpty());
        hosts.expire(now + 2000);
        assertNull(poll("shared", null, 17));
    }

    @Test void inlineHostUsesItsOwnNamespaceAndRespondsToTemplateChanges() throws Exception {
        String inline = "<Include src=\"host_card\" />";
        var file = Files.createDirectories(root.resolve("templates")).resolve("host_card.md");
        Files.writeString(file, "<Template>old card</Template>");
        assertNull(await(null, inline, 1, "old card").documentId());
        Files.writeString(file, "<Template>new card</Template>");
        assertNull(await(null, inline, 1, "new card").documentId());
        assertNull(poll(null, "unrelated", 1));
    }
}
