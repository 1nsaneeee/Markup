package io.github._1nsaneeee.mcmc.render.tooltip;

import com.mojang.datafixers.util.Either;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.document.parser.BuiltinComponents;
import io.github._1nsaneeee.mcmc.document.parser.DocumentParser;
import io.github._1nsaneeee.mcmc.render.TextRenderBackend;
import io.github._1nsaneeee.mcmc.render.VanillaTextRenderBackend;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.BindingEntry;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.Mode;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static io.github._1nsaneeee.mcmc.render.tooltip.ItemTooltipTakeoverPlanner.Decision.*;
import static io.github._1nsaneeee.mcmc.render.tooltip.ItemTooltipTakeoverPlanner.plan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemTooltipTakeoverPlannerTest {
    private static final List<RenderTree.DrawOp> VISIBLE_OPS = List.of(new RenderTree.DrawOp.Rect(0, 0, 8, 8, -1));
    private static final RenderTree VISIBLE_TREE = new RenderTree(100, 8, VISIBLE_OPS, List.of());

    private static BindingEntry binding(Mode mode, boolean requireShift) {
        return new BindingEntry("tooltip_sword", "markup:vanilla", "local", mode, 180, requireShift, "Expand");
    }

    @Test
    void onlyVisibleTreesWithABindingCanReplaceOrHint() {
        var gated = binding(Mode.REPLACE, true);
        for (boolean shiftDown : List.of(false, true)) {
            assertEquals(PASS_THROUGH, plan(null, VISIBLE_TREE, shiftDown));
            assertEquals(PASS_THROUGH, plan(gated, null, shiftDown));
            assertEquals(PASS_THROUGH, plan(gated, new RenderTree(100, 0, VISIBLE_OPS, List.of()), shiftDown));
            assertEquals(PASS_THROUGH, plan(gated, new RenderTree(100, 8, List.of(), List.of()), shiftDown));
            assertEquals(REPLACE_WITH_CARD, plan(binding(Mode.REPLACE, false), VISIBLE_TREE, shiftDown));
            assertEquals(APPEND_CARD, plan(binding(Mode.APPEND, false), VISIBLE_TREE, shiftDown));
        }
        assertEquals(APPEND_SHIFT_HINT, plan(gated, VISIBLE_TREE, false));
        assertEquals(REPLACE_WITH_CARD, plan(gated, VISIBLE_TREE, true));
        assertEquals(APPEND_SHIFT_HINT, plan(binding(Mode.APPEND, true), VISIBLE_TREE, false));
        assertEquals(APPEND_CARD, plan(binding(Mode.APPEND, true), VISIBLE_TREE, true));
    }

    private static List<Either<FormattedText, TooltipComponent>> originalEntries() {
        return List.of(Either.left(Component.literal("Sword")), Either.left(Component.literal("Enchantment")),
                Either.right(new TooltipComponent() {}));
    }

    @Test
    void preparedCardIsReusedAndOnlyReplaceRemovesForeignComponents() {
        var original = originalEntries();
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        var resolved = new McmcResourceManager.BoundItemTooltip(binding(Mode.APPEND, true),
                parser.parse("<Item id=\"minecraft:stone\" />"), DocumentTheme.VANILLA, 1);
        var backend = VanillaTextRenderBackend.INSTANCE;
        var card = ItemTooltipTakeoverHandler.prepareCard(resolved, backend, 180, 100).orElseThrow();
        assertSame(card, ItemTooltipTakeoverHandler.prepareCard(resolved, backend, 180, 100).orElseThrow());
        var hint = Either.left(Component.literal("Expand").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        for (boolean shiftDown : List.of(false, true)) {
            var entries = new ArrayList<>(original);
            ItemTooltipTakeoverHandler.apply(entries, resolved.binding(), shiftDown, Optional.of(card));
            assertEquals(original.size() + 1, entries.size());
            assertEquals(original, entries.subList(0, original.size()));
            assertEquals(shiftDown ? Either.right(card) : hint, entries.getLast());
        }
        var entries = new ArrayList<>(original);
        ItemTooltipTakeoverHandler.apply(entries, binding(Mode.REPLACE, true), true, Optional.of(card));
        assertEquals(List.of(Either.right(card)), entries);
    }

    @Test
    void blankUnknownAndFailedLayoutsPreserveTheHostWithoutAHint() {
        var parser = new DocumentParser(BuiltinComponents.createDefaultRegistry(), null);
        var gated = binding(Mode.REPLACE, true);
        TextRenderBackend unavailableFont = new TextRenderBackend() {
            public String id() { return "unavailable"; }
            public int measureWidth(String text, TextStyle style, DocumentTheme theme, float scale) {
                throw new IllegalStateException("Font metrics unavailable");
            }
            public int lineHeight(DocumentTheme theme, float scale) { return 9; }
            public void draw(GuiGraphicsExtractor graphics, String text, int x, int y, TextStyle style, DocumentTheme theme,
                             int color, boolean shadow, float scale) { throw new AssertionError("Unexpected draw"); }
        };
        for (String source : List.of(" \n", "<Unknown />\n\n<AlsoUnknown />", "Requires font metrics")) {
            var resolved = new McmcResourceManager.BoundItemTooltip(gated, parser.parse(source), DocumentTheme.VANILLA, 1);
            var card = ItemTooltipTakeoverHandler.prepareCard(resolved, unavailableFont, 180, 100);
            assertTrue(card.isEmpty(), source);
            var original = originalEntries();
            for (boolean shiftDown : List.of(false, true)) {
                var entries = new ArrayList<>(original);
                ItemTooltipTakeoverHandler.apply(entries, gated, shiftDown, card);
                assertEquals(original, entries, source);
            }
        }
    }

    @Test
    void tooltipLoaderResolvesTheBindingNamespaceBeforeLookingUpTheDocument(@TempDir Path root) throws IOException {
        for (String namespace : List.of("local", "custom", "markup")) {
            Path docs = Files.createDirectories(root.resolve("assets/" + namespace + "/markup/documents"));
            Files.writeString(docs.resolve("tooltip_sword.md"), namespace);
        }
        Path bindings = Files.createDirectories(root.resolve("assets/local/markup/bindings"));
        Files.writeString(bindings.resolve("tooltips.json"), """
                {"items":{
                  "test:local":"tooltip_sword",
                  "test:custom":{"resource":"tooltip_sword","namespace":"custom"},
                  "test:explicit":{"resource":"markup:tooltip_sword","namespace":"custom"},
                  "test:default":{"resource":"tooltip_sword","namespace":" "},
                  "test:missing":{"resource":"missing","mode":"replace","requireShift":true}
                }}
                """);
        var info = new PackLocationInfo("test", Component.literal("Test"), PackSource.DEFAULT, Optional.empty());
        var manager = McmcResourceManager.INSTANCE;
        try (var packs = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(new PathPackResources(info, root)))) {
            manager.onResourceManagerReload(packs);
            var expected = Map.of("local", "local", "custom", "custom", "explicit", "markup", "default", "markup");
            expected.forEach((item, ns) -> assertEquals(manager.loadDocument(ns + ":tooltip_sword").orElseThrow(),
                    manager.loadItemTooltip("test:" + item).orElseThrow().document(), item));
            assertEquals(manager.loadDocument("markup:tooltip_sword"), manager.loadDocument("tooltip_sword"));
            assertEquals(manager.loadDocument("local:tooltip_sword"), manager.loadDocument("tooltip_sword.md", "local"));
            assertEquals(manager.loadDocument("custom:tooltip_sword"), manager.loadDocument("custom:tooltip_sword", "local"));
            assertEquals(manager.loadDocument("markup:tooltip_sword"), manager.loadDocument("tooltip_sword", (String) null));
            assertTrue(manager.loadItemTooltip("test:missing").isEmpty());
        } finally {
            manager.onResourceManagerReload(ResourceManager.Empty.INSTANCE);
        }
    }
}
