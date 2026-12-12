package io.github._1nsaneeee.mcmc.resource;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PreviewSessionTest {
    @TempDir Path root;
    private final List<PreviewSession.Result> events = new ArrayList<>();
    private long now;

    private void save(String file, String text) throws IOException {
        var path = root.resolve(file + ".md");
        Files.createDirectories(path.getParent());
        Files.writeString(path, text);
    }

    private PreviewSession.Result next(PreviewSession session) throws InterruptedException {
        int count = events.size();
        for (int i = 0; i < 500 && events.size() == count; i++) {
            session.tick(now += 100);
            Thread.sleep(3);
        }
        assertEquals(count + 1, events.size());
        return events.getLast();
    }

    private void quiet(PreviewSession session) throws InterruptedException {
        int count = events.size();
        for (int i = 0; i < 20; i++) {
            session.tick(now += 250);
            Thread.sleep(3);
        }
        assertEquals(count, events.size());
    }

    @Test void nestedTemplatesRecoverWithoutTouchingGlobalState() throws Exception {
        save("documents/guide", "<Include src=\"outer\" />");
        save("templates/outer", "<Template>\n<Include src=\"inner\" />\n</Template>");
        var manager = McmcResourceManager.INSTANCE;
        int before = manager.reloadGeneration();
        try (var session = new PreviewSession(root, Map.of(), events::add)) {
            session.request("local:guide", true);
            var missing = next(session);
            assertNull(missing.visible());
            assertTrue(missing.messages().toString().contains("MISSING_TEMPLATE"));
            save("templates/inner", "<Template>one</Template>");
            var valid = next(session);
            assertNotNull(valid.visible(), valid.messages().toString());
            save("templates/unrelated", "unrelated");
            quiet(session);
            save("templates/inner", "<Template>\n<Box>\n</Template>");
            var failed = next(session);
            assertTrue(failed.stale());
            assertSame(valid.visible(), failed.visible());
            assertTrue(failed.messages().toString().contains("templates/inner.md:3:1"), failed.messages().toString());
            assertTrue(failed.messages().toString().contains("documents/guide.md:1:1"));
            save("templates/inner", "<Template>two</Template>");
            var restored = next(session);
            assertFalse(restored.stale());
            assertTrue(restored.messages().isEmpty());
            assertNotEquals(valid.visible().sourceHash(), restored.visible().sourceHash());
            assertEquals(before, manager.reloadGeneration());
            assertTrue(manager.loadDocument("local:guide").isEmpty());
        }
    }

    @Test void switchingAndPausingDiscardLateReadsAndManualRefreshWorks() throws Exception {
        save("documents/a", "first");
        save("documents/b", "durability {{ item.durability }}");
        try (var session = new PreviewSession(root, Map.of("item.durability", new TypedValue.IntVal(41)), events::add)) {
            session.request("local:a", true);
            next(session);
            session.tick(now += 300);
            session.request("local:b", true);
            var b = next(session);
            assertEquals("local:b", b.visible().documentId());
            assertTrue(b.visible().blocks().toString().contains("41"));
            session.pause();
            save("documents/b", "edited");
            quiet(session);
            session.request("local:b", false);
            assertTrue(next(session).visible().blocks().toString().contains("edited"));
            save("documents/b", "second");
            quiet(session);
            session.request("local:b", true);
            next(session);
            save("documents/b", "version1");
            session.tick(now += 300);
            save("documents/b", "version2");
            save("documents/tmp", "version3");
            Files.move(root.resolve("documents/tmp.md"), root.resolve("documents/b.md"), StandardCopyOption.REPLACE_EXISTING);
            assertTrue(next(session).visible().blocks().toString().contains("version3"));
            Files.delete(root.resolve("documents/b.md"));
            assertTrue(next(session).stale());
            session.request("local:missing", true);
            assertNull(next(session).visible());
            session.request("local:b", true);
            var back = next(session);
            assertTrue(back.stale());
            assertTrue(back.visible().blocks().toString().contains("version3"));
        }
    }

    @Test void fallbackAndAttributeWarningsDoNotBlockPreview() throws Exception {
        save("documents/a", "<Include src=\"absent\"><Fallback>Backup</Fallback></Include>");
        try (var session = new PreviewSession(root, Map.of(), events::add)) {
            session.request("local:a", true);
            var fallback = next(session);
            assertNotNull(fallback.visible(), fallback.messages().toString());
            assertTrue(fallback.visible().blocks().toString().contains("Backup"));
            assertFalse(fallback.messages().isEmpty());
            save("documents/a", "<Box pad=\"1\" pad=\"2\" widht=\"4\" link=\"local:b\">OK</Box>");
            var warnings = next(session);
            assertFalse(warnings.stale());
            assertNotNull(warnings.visible());
            assertTrue(warnings.messages().toString().contains("DUPLICATE_ATTRIBUTE"));
            assertTrue(warnings.messages().toString().contains("widht → width"));
            assertFalse(warnings.messages().toString().contains("@link"));
            save("documents/a", "代码 \u0060<Box fake />\u0060\n\n~~~xml\n<Box wrong />\n~~~");
            assertTrue(next(session).messages().isEmpty());
        }
    }

    @Test void runtimeOverridesWinAndBrokenBytesCannotReplaceAGoodPage() throws Exception {
        save("documents/priority", "disk");
        var unregister = McmcDocumentApi.registerDocument("local:priority", "<Include src=\"runtime\" />");
        var unregisterTemplate = McmcDocumentApi.registerTemplate("local:runtime", "<Template>registered</Template>");
        try (var session = new PreviewSession(root, Map.of(), events::add)) {
            session.request("local:priority", true);
            var first = next(session);
            assertTrue(first.visible().blocks().toString().contains("registered"));
            save("documents/priority", "unrelated");
            quiet(session);
        } finally {
            unregisterTemplate.run();
            unregister.run();
        }
        try (var session = new PreviewSession(root, Map.of(), events::add)) {
            session.request("local:priority", true);
            var valid = next(session);
            Files.write(root.resolve("documents/priority.md"), new byte[]{(byte) 0xc3});
            var broken = next(session);
            assertTrue(broken.stale());
            assertSame(valid.visible(), broken.visible());
            assertTrue(broken.messages().toString().contains("Invalid UTF-8"));
            save("documents/priority", "fixed");
            assertTrue(next(session).visible().blocks().toString().contains("fixed"));
        }
    }

    @Test void callersOwnParameterLocationsAndFallbackMustProduceContent() throws Exception {
        save("documents/check", "Introduction\n\n<Include src=\"test\" />");
        save("templates/test", "<Template params=\"amount:int\">{{ param.amount }}</Template>");
        try (var session = new PreviewSession(root, Map.of(), events::add)) {
            session.request("local:check", true);
            var missing = next(session);
            assertNull(missing.visible());
            assertTrue(missing.messages().toString().contains("documents/check.md:3:1  INVALID_TEMPLATE_PARAMETER"));
            save("documents/check", "<Include src=\"missing\"><Fallback></Fallback></Include>");
            assertNull(next(session).visible());
            save("documents/check", "<Include src=\"test\" amount=\"42\" />");
            var result = next(session);
            assertTrue(result.messages().isEmpty(), result.messages().toString());
            assertTrue(result.visible().blocks().toString().contains("42"));
        }
    }

    @Test void rejectsFilesOutsideTheSelectedSourceTree() throws Exception {
        save("templates/secret", "must not load as a document");
        var files = PreviewFiles.read(root, Set.of("documents/../templates/secret.md", "templates/secret.md"));
        assertNotNull(files.get("documents/../templates/secret.md").error());
        assertNull(files.get("documents/../templates/secret.md").text());
        assertNotNull(files.get("templates/secret.md").text());
    }

    @Test void localeOverridesAndDeletionRevealOriginal() throws Exception {
        save("documents/guide", "local");
        save("documents/en_us/guide", "English");
        var names = Set.of("documents/zh_cn/guide.md", "documents/en_us/guide.md", "documents/guide.md");
        var pack = Map.of("local:guide", "pack");
        for (String expected : List.of("English", "local", "pack")) {
            var files = new PreviewFiles(PreviewFiles.read(root, names));
            assertEquals(expected, files.lookup("documents", "local:guide", "zh_cn", pack));
            assertTrue(files.requested().contains("documents/zh_cn/guide.md"));
            if (expected.equals("English")) Files.delete(root.resolve("documents/en_us/guide.md"));
            if (expected.equals("local")) Files.delete(root.resolve("documents/guide.md"));
        }
    }
}
