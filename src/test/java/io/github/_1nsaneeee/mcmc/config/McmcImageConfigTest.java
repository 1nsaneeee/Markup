package io.github._1nsaneeee.mcmc.config;

import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.render.McmcImageManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class McmcImageConfigTest {
    @Test
    void defaultConfigBlocksRemoteUrlsAndAllowsLocalImages() {
        McmcClientConfig.setActive(McmcClientConfig.DEFAULT);
        assertFalse(McmcClientConfig.active().isRemoteImageUrlAllowed("https://raw.githubusercontent.com/a/b.png"));
        assertTrue(McmcImageManager.isLocalImageSpec("local:mcmc_banner.png"));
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
                    <Image src="local:mcmc_banner.png" width="200" />

                    ![Remote Banner](https://cdn.example.org/banner.png)

                    <Image src="https://blocked.example/x.png" width="64" />
                    """);
            assertEquals(2, doc.blocks().size(), "Allowed local + Markdown remote image should compile; blocked URL should be dropped");
            var localGraphic = assertInstanceOf(InlineNode.Graphic.class,
                    assertInstanceOf(BlockNode.Flow.class, doc.blocks().get(0)).children().getFirst());
            assertEquals("local:mcmc_banner.png", localGraphic.sourceSpec());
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
}
