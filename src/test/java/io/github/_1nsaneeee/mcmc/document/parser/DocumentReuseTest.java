package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.ThemeJsonLoader;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DocumentReuseTest {
    @Test
    void guideAndBoundItemTooltipLoadTheSameParameterizedFragment(@TempDir Path root) throws IOException {
        Path pack = root.resolve("assets/local/markup");
        Path partials = Files.createDirectories(pack.resolve("templates/partials"));
        Files.writeString(partials.resolve("stat_row.md"), """
                <Template params="label:text, value:int">
                <Stat label="{{ param.label }}" value="{{ param.value }}" showLabel="true" />
                </Template>
                """);
        Path docs = Files.createDirectories(pack.resolve("documents"));
        Files.writeString(docs.resolve("guide.md"), "<Include src=\"partials/stat_row\" label=\"攻击力\" value=\"7\" />");
        Files.writeString(docs.resolve("card.md"), "<Include src=\"local:partials/stat_row\" label=\"耐久\" value=\"{{ item.durability }}\" />");
        Files.writeString(Files.createDirectories(pack.resolve("bindings")).resolve("tooltips.json"),
                "{\"items\":{\"test:sword\":\"card\"}}");
        var info = new PackLocationInfo("test", Component.literal("test"), PackSource.DEFAULT, Optional.empty());
        var manager = McmcResourceManager.INSTANCE;
        try (var resources = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(new PathPackResources(info, root)))) {
            manager.onResourceManagerReload(resources);
            assertEquals("攻击力 7", rowText(manager.loadDocument("local:guide").orElseThrow()));
            var card = manager.loadItemTooltip("test:sword", Map.of("item.durability", new TypedValue.IntVal(41))).orElseThrow();
            assertEquals("耐久 41", rowText(card.document()));
        } finally {
            manager.onResourceManagerReload(ResourceManager.Empty.INSTANCE);
        }
    }

    private static String rowText(Document document) {
        assertTrue(document.diagnostics().isEmpty(), document.diagnostics().toString());
        var flow = assertInstanceOf(BlockNode.Flow.class, document.blocks().getFirst());
        var stat = assertInstanceOf(InlineNode.Group.class, flow.children().getFirst());
        return assertInstanceOf(InlineNode.TextSpan.class, stat.children().getFirst()).text();
    }

    @Test
    void changingSpacingUnderTheSameThemeIdInvalidatesTheMeasuredLayout() {
        if (LoadingModList.get() == null) {
            LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        }
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var view = new DocumentView();
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        view.setDocument(parser.parse("<Box minHeight=\"10\" pad=\"0\" />\n\n<Box minHeight=\"10\" pad=\"0\" />"));
        for (int spacing : List.of(3, 11)) {
            var theme = ThemeJsonLoader.loadAll(Map.of("local:theme", "{\"spacing\":{\"paragraph\":" + spacing + "}}"));
            view.setTheme(theme.get("local:theme"));
            assertEquals(20 + spacing, view.measureHeight(160));
        }
    }
}
