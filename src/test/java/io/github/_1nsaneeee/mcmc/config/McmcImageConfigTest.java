package io.github._1nsaneeee.mcmc.config;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.data.TagPreset;
import io.github._1nsaneeee.mcmc.data.TagPresetRegistry;
import io.github._1nsaneeee.mcmc.data.VariableStore;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.document.layout.DocumentLayoutEngine;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.render.BuiltinPixelIcons;
import io.github._1nsaneeee.mcmc.render.McmcImageManager;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import io.github._1nsaneeee.mcmc.theme.ThemeJsonLoader;
import net.minecraft.client.gui.GuiGraphics;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class McmcImageConfigTest {
    @Test
    void shipsMarkupIdentityAndResources() throws IOException {
        assertEquals("markup", McmcMod.MOD_ID);
        assertTrue(readClasspath("/META-INF/neoforge.mods.toml").contains("modId=\"markup\""));
        assertFalse(readClasspath("/markup.mixins.json").isBlank());
        assertFalse(readClasspath("/assets/markup/markup/documents/en_us/quickstart.md").isBlank());
        assertFalse(readClasspath("/assets/markup/font/editor.json").isBlank());
    }

    @Test
    void defaultConfigBlocksRemoteUrlsAndAllowsLocalImages() {
        McmcClientConfig.setActive(McmcClientConfig.DEFAULT);
        assertFalse(McmcClientConfig.active().isRemoteImageUrlAllowed("https://raw.githubusercontent.com/a/b.png"));
        assertTrue(McmcImageManager.isLocalImageSpec("local:markup_banner.png"));
        assertTrue(McmcImageManager.isLocalImageSpec("local:boss/phase1.jpg"));
        assertFalse(McmcImageManager.isLocalImageSpec("local:../secret.png"));
        assertFalse(McmcImageManager.isLocalImageSpec("local:/abs/path.png"));
        assertFalse(McmcImageManager.isLocalImageSpec("local:script.txt"));
    }

    @Test
    void optInAllowlistAllowsMatchingHttpsAndBlocksHttpAndPrivateIps() {
        McmcClientConfig cfg = McmcClientConfig.parseJson("""
                {
                  "allowRemoteImages": true,
                  "allowedImageHosts": ["i.imgur.com", "*.githubusercontent.com"],
                  "maxImageBytes": 2097152
                }
                """);
        assertTrue(cfg.isRemoteImageUrlAllowed("https://i.imgur.com/abc.png"));
        assertTrue(cfg.isRemoteImageUrlAllowed("https://raw.githubusercontent.com/user/repo/main/img.jpg"));
        assertFalse(cfg.isRemoteImageUrlAllowed("http://i.imgur.com/abc.png"));
        assertFalse(cfg.isRemoteImageUrlAllowed("https://evil.example/a.png"));
        assertFalse(cfg.isRemoteImageUrlAllowed("https://127.0.0.1/local.png"));
        assertFalse(cfg.isRemoteImageUrlAllowed("https://192.168.1.10/lan.png"));
        assertFalse(cfg.isRemoteImageUrlAllowed("https://10.0.0.5/lan.png"));
        assertFalse(cfg.isRemoteImageUrlAllowed("https://localhost/test.png"));

        McmcClientConfig wildcard = McmcClientConfig.parseJson("""
                { "allowRemoteImages": true, "allowedImageHosts": ["*"] }
                """);
        assertTrue(wildcard.isRemoteImageUrlAllowed("https://cdn.example.org/pic.png"));
        assertFalse(wildcard.isRemoteImageUrlAllowed("https://127.0.0.1/pic.png"));
        assertFalse(wildcard.isRemoteImageUrlAllowed("https://169.254.169.254/latest/meta-data"));
    }

    @Test
    void parserAcceptsLocalAndAllowedRemoteImagesAndMarkdownSyntax() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true);
        try {
            McmcClientConfig.setActive(McmcClientConfig.parseJson("""
                    { "allowRemoteImages": true, "allowedImageHosts": ["cdn.example.org"] }
                    """));
            var doc = parser.parse("""
                    <Image src="local:markup_banner.png" width="200" />

                    ![Remote Banner](https://cdn.example.org/banner.png)

                    <Image src="https://blocked.example/x.png" width="64" />
                    """);
            assertEquals(2, doc.blocks().size(), "Allowed local + Markdown remote image should compile; blocked URL should be dropped");
            var localGraphic = assertInstanceOf(InlineNode.Graphic.class,
                    assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(0)).children().getFirst());
            assertEquals("local:markup_banner.png", localGraphic.sourceSpec());
            assertEquals(200, localGraphic.width());
            assertEquals(0, localGraphic.height(), "Omitted height should remain 0 for automatic aspect ratio");

            var mdGraphic = assertInstanceOf(InlineNode.Graphic.class,
                    assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(1)).children().getFirst());
            assertEquals("https://cdn.example.org/banner.png", mdGraphic.sourceSpec());
            assertNotNull(mdGraphic.hover(), "Markdown alt text should become hover tooltip");

            assertTrue(doc.diagnostics().stream().anyMatch(d -> d.code().equals("SECURITY_DISALLOWED_IMAGE_SRC")));
        } finally {
            McmcClientConfig.setActive(McmcClientConfig.DEFAULT);
        }
    }

    @Test
    void showQuickstartHintDefaultsTrueAndCanBeDisabled() {
        assertTrue(McmcClientConfig.DEFAULT.showQuickstartHint());
        assertTrue(McmcClientConfig.parseJson("{}").showQuickstartHint());
        assertFalse(McmcClientConfig.parseJson("{\"showQuickstartHint\":false}").showQuickstartHint());
        assertTrue(McmcClientConfig.parseJson("{\"showQuickstartHint\":true}").showQuickstartHint());
    }

    @Test
    void bundledAuthorDocsParseWithoutErrorsOrWarnings() throws IOException {
        String iconJson = readClasspath("/assets/markup/markup/icons/example_mana.json");
        var iconEntry = BuiltinPixelIcons.parseIconJson("example_mana", iconJson).orElseThrow();
        String presetJson = readClasspath("/assets/markup/markup/tokens/example_mana.json");
        TagPreset preset = TagPreset.parseJson("example_mana", presetJson);
        String themeJson = readClasspath("/assets/markup/markup/themes/example_amber.json");
        var themes = ThemeJsonLoader.loadAll(Map.of("markup:example_amber", themeJson));
        assertTrue(themes.containsKey("markup:example_amber"));
        String globalsJson = readClasspath("/assets/markup/markup/data/globals.json");
        VariableStore vars = new VariableStore(Map.of("markup", VariableStore.parseGlobalsJson(globalsJson)));
        var templates = Map.of(
                "markup:example_card", readClasspath("/assets/markup/markup/templates/example_card.md"),
                "markup:example_panel", readClasspath("/assets/markup/markup/templates/example_panel.md"));

        try {
            BuiltinPixelIcons.setResourceIcons(Map.of(iconEntry.getKey(), iconEntry.getValue()));
            var parser = new DocumentParser(
                    BuiltinComponents.createDefaultRegistry(),
                    id -> true,
                    vars,
                    new TagPresetRegistry(Map.of("markup:" + preset.tag(), preset)),
                    id -> Optional.ofNullable(templates.get(id)),
                    Locale.ROOT,
                    UnaryOperator.identity()
            );
            List<String> pages = List.of(
                    "quickstart", "hosts",
                    "components", "components/inline", "components/layout", "components/reuse",
                    "kubejs", "kubejs/tooltips", "kubejs/resources", "kubejs/interaction"
            );
            Pattern documentLink = Pattern.compile("\\]\\(markup:([a-z0-9_/-]+)\\)|(?:to|link)=\"markup:([a-z0-9_/-]+)\"");
            for (String locale : List.of("zh_cn", "en_us")) {
                String folder = "/assets/markup/markup/documents/" + locale + "/";
                for (String page : pages) {
                    String path = folder + page + ".md";
                    String md = readClasspath(path);
                    var doc = parser.parse(md, "markup");
                    assertFalse(doc.blocks().isEmpty(), "Bundled document produced no blocks: " + path);
                    assertTrue(doc.diagnostics().isEmpty(),
                            "Bundled document had unexpected diagnostics in " + path + ": " + doc.diagnostics());
                    var links = documentLink.matcher(md);
                    while (links.find()) {
                        String target = links.group(1) != null ? links.group(1) : links.group(2);
                        assertTrue(pages.contains(target), "Unknown bundled document link in " + path + ": " + target);
                    }
                }
            }
        } finally {
            BuiltinPixelIcons.setResourceIcons(Map.of());
        }
    }

    private static String readClasspath(String path) throws IOException {
        try (InputStream in = McmcImageConfigTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "Missing bundled resource: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void nestedIndentedContainerBodyDoesNotBecomeIndentedCodeBlock() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true);
        var doc = parser.parse("""
                <Row gap="8">
                  <Column gap="2" grow="1">
                    # Nested Title
                    Normal body text
                  </Column>
                </Row>
                """);
        var row = assertInstanceOf(BlockNode.Flex.class, doc.blocks().getFirst());
        var col = assertInstanceOf(BlockNode.Flex.class, row.children().getFirst().node());
        assertInstanceOf(BlockNode.Flow.class, col.children().getFirst().node(),
                "4-space indented heading inside nested <Column> must parse as Flow heading, not Box code block");
    }

    @Test
    void labeledSeparatorCentersTextBetweenEqualWidthRules() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), id -> true);
        var doc = parser.parse("<Separator label=\"Test\" />");
        TextRenderBackend mockFont = new TextRenderBackend() {
            @Override
            public String id() {
                return "mock";
            }

            @Override
            public int measureWidth(String text, TextStyle style, DocumentTheme theme, float scale) {
                return Math.round(text.length() * 6 * scale);
            }

            @Override
            public int lineHeight(DocumentTheme theme, float scale) {
                return Math.round(9 * scale);
            }

            @Override
            public void draw(GuiGraphics graphics, String text, int x, int y, TextStyle style, DocumentTheme theme, int color, boolean dropShadow, float scale) {
            }
        };
        RenderTree tree = DocumentLayoutEngine.layout(doc, 200, mockFont, DocumentTheme.VANILLA);
        var rects = tree.ops().stream()
                .filter(op -> op instanceof RenderTree.DrawOp.Rect)
                .map(op -> (RenderTree.DrawOp.Rect) op)
                .toList();
        var texts = tree.ops().stream()
                .filter(op -> op instanceof RenderTree.DrawOp.TextRun)
                .map(op -> (RenderTree.DrawOp.TextRun) op)
                .toList();
        assertEquals(2, rects.size(), "Expected left and right horizontal separator rules");
        assertEquals(1, texts.size(), "Expected centered label text");
        RenderTree.DrawOp.Rect left = rects.get(0);
        RenderTree.DrawOp.Rect right = rects.get(1);
        RenderTree.DrawOp.TextRun label = texts.get(0);
        assertTrue(Math.abs(left.width() - right.width()) <= 1,
                "Left and right separator rules should have equal width: left=" + left.width() + ", right=" + right.width());
        assertEquals(left.x() + left.width() + 6, label.x(), "Label should start 6px after left rule");
        assertEquals(label.x() + 24 + 6, right.x(), "Right rule should start 6px after 24px-wide label");
    }

    @Test
    void customPixelIconsSupportJsonAndRuntimeRegistrationWithIdentitySafeUndo() {
        var parsedArray = BuiltinPixelIcons.parseIconJson("rune", """
                ["..#..", ".###.", "#####", ".###.", "..#.."]
                """);
        assertTrue(parsedArray.isPresent());
        assertEquals("rune", parsedArray.get().getKey());
        assertEquals(5, parsedArray.get().getValue().length);

        var parsedObj = BuiltinPixelIcons.parseIconJson("fallback", """
                {"name": "Mana", "rows": ["..#..", ".#+#.", "..#.."]}
                """);
        assertTrue(parsedObj.isPresent());
        assertEquals("mana", parsedObj.get().getKey());

        try {
            BuiltinPixelIcons.setResourceIcons(java.util.Map.of("rune", parsedArray.get().getValue()));
            assertTrue(BuiltinPixelIcons.hasIcon("rune"));
            assertTrue(BuiltinPixelIcons.listIconNames().contains("rune"));

            Runnable undoFirst = BuiltinPixelIcons.registerRuntimeIcon("mana", List.of("..#..", ".#+#.", "..#.."));
            assertTrue(BuiltinPixelIcons.hasIcon("mana"));
            Runnable undoSecond = BuiltinPixelIcons.registerRuntimeIcon("mana", List.of("###", "#+#", "###"));
            undoFirst.run();
            assertTrue(BuiltinPixelIcons.hasIcon("mana"), "Old undo handle must not delete newer registration");
            undoSecond.run();
            assertFalse(BuiltinPixelIcons.hasIcon("mana"));
        } finally {
            BuiltinPixelIcons.setResourceIcons(java.util.Map.of());
        }
    }
}
