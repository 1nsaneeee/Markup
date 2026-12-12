package io.github._1nsaneeee.mcmc.integration.guideme;

import guideme.PageAnchor;
import guideme.document.LytRect;
import guideme.document.block.LytBlock;
import guideme.document.block.LytDocument;
import guideme.document.block.LytNode;
import guideme.internal.screen.DocumentScreen;
import guideme.internal.screen.GuideScreen;
import guideme.render.RenderContext;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.resource.GuideMeBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Host controller for GuideME intrusive page takeover and embedded <McmcDoc> overlay/key dispatch.
 *
 * Supports two opt-in modes:
 *   1. Whole-page takeover via config/markup/bindings/guideme.json (or resource pack bindings)
 *   2. Component-level embedding via <McmcDoc src="..." /> (LytMcmcDocument) inside any GuideME page
 */
public final class GuideMePageTakeover {
    private static final Map<DocumentScreen, ScreenHostState> HOST_STATES = new WeakHashMap<>();

    private GuideMePageTakeover() {
    }

    private static final class ScreenHostState {
        private final DocumentView view = new DocumentView();
        private String boundPageId;
        private GuideMeBindings.BindingEntry boundEntry;
        private String activeDocOverride;
        private int lastReloadGen = -1;
        private int lastMouseX = -10000;
        private int lastMouseY = -10000;
        private boolean takeoverActiveThisFrame;
        private LytRect lastRect = LytRect.empty();
        private LytDocument lastDocument;
    }

    public static void onScaledRenderStart(DocumentScreen screen, int mouseX, int mouseY) {
        ScreenHostState state = HOST_STATES.computeIfAbsent(screen, k -> new ScreenHostState());
        state.lastMouseX = mouseX;
        state.lastMouseY = mouseY;
        state.takeoverActiveThisFrame = false;
    }

    /**
     * Intercepts DocumentScreen.renderDocument(RenderContext).
     * Returns true if Markup took over the entire page viewport and native GuideME rendering should be cancelled.
     */
    public static boolean onRenderDocument(DocumentScreen screen, RenderContext context) {
        if (!(screen instanceof GuideScreen guideScreen)) {
            return false;
        }
        Identifier pageId = guideScreen.getCurrentPageId();
        if (pageId == null) {
            return false;
        }
        Optional<GuideMeBindings.BindingEntry> bindingOpt = McmcResourceManager.INSTANCE
                .guideMeBindings()
                .resolve(pageId.toString());
        if (bindingOpt.isEmpty()) {
            return false;
        }

        LytRect rect = screen.getDocumentRect();
        if (rect == null || rect.isEmpty()) {
            return false;
        }

        ScreenHostState state = HOST_STATES.computeIfAbsent(screen, k -> new ScreenHostState());
        context.pushScissor(rect);
        try {
            var binding = bindingOpt.get();
            syncWholePage(guideScreen, state, pageId.toString(), binding);
            state.view.refreshPreview(binding.resourceId(), binding.namespace(), null);
            if (!state.view.hasVisibleContent(rect.width() - 8)) {
                return false;
            }
            state.lastRect = rect;
            state.takeoverActiveThisFrame = true;
            state.view.render(
                    context.guiGraphics(),
                    rect.x(),
                    rect.y(),
                    rect.width(),
                    rect.height(),
                    state.lastMouseX,
                    state.lastMouseY,
                    false
            );
        } catch (Throwable ex) {
            McmcMod.LOGGER.error("Markup failed to render GuideME page {}: {}", pageId, ex.getMessage(), ex);
            state.takeoverActiveThisFrame = false;
            return false;
        } finally {
            context.popScissor();
        }
        return true;
    }

    /**
     * Renders foreground hover overlays (item tooltips, recipe popups) for both whole-page takeover
     * and embedded <McmcDoc> blocks inside normal GuideME pages.
     */
    public static void onRenderDocumentTooltip(
            DocumentScreen screen,
            LytDocument document,
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {
        ScreenHostState state = HOST_STATES.computeIfAbsent(screen, k -> new ScreenHostState());
        state.lastDocument = document;
        if (state.takeoverActiveThisFrame) {
            state.view.renderHoveredOverlay(graphics, screen.width, screen.height, mouseX, mouseY);
            return;
        }
        if (document != null) {
            renderEmbeddedOverlays(document, graphics, screen.width, screen.height, mouseX, mouseY);
        }
    }

    public static boolean onScaledMouseClicked(DocumentScreen screen, double mouseX, double mouseY, int button) {
        ScreenHostState state = HOST_STATES.get(screen);
        if (state != null && state.takeoverActiveThisFrame && isInside(state.lastRect, mouseX, mouseY)) {
            return state.view.mouseClicked(mouseX, mouseY, button);
        }
        return false;
    }

    public static boolean onScaledMouseScrolled(DocumentScreen screen, double mouseX, double mouseY, double scrollY) {
        ScreenHostState state = HOST_STATES.get(screen);
        if (state != null && state.takeoverActiveThisFrame && isInside(state.lastRect, mouseX, mouseY)) {
            return state.view.mouseScrolled(scrollY);
        }
        return false;
    }

    /**
     * Dispatches keyboard shortcuts (e.g. JEI R/U/A) when a GuideScreen is open.
     * Called from NeoForge's ScreenEvent.KeyPressed.Pre to avoid overriding un-overridden Screen.keyPressed via Mixin.
     */
    public static boolean onScreenKeyPressed(Screen screen, int keyCode, int scanCode, int modifiers) {
        if (!(screen instanceof DocumentScreen docScreen)) {
            return false;
        }
        ScreenHostState state = HOST_STATES.get(docScreen);
        if (state == null) {
            return false;
        }
        if (state.takeoverActiveThisFrame) {
            return state.view.keyPressed(keyCode, scanCode, modifiers);
        }
        return dispatchEmbeddedKeyPressed(state.lastDocument, keyCode, scanCode, modifiers);
    }

    public static boolean dispatchEmbeddedKeyPressed(LytDocument document, int keyCode, int scanCode, int modifiers) {
        if (document == null) {
            return false;
        }
        for (LytBlock block : document.getBlocks()) {
            if (dispatchNodeKeyPressed(block, keyCode, scanCode, modifiers)) {
                return true;
            }
        }
        return false;
    }

    public static boolean refreshEmbedded(LytNode node) {
        if (node == null) return false;
        if (node instanceof LytMcmcDocument block) return block.refreshPreview();
        boolean changed = false;
        for (LytNode child : node.getChildren()) changed |= refreshEmbedded(child);
        return changed;
    }

    private static boolean dispatchNodeKeyPressed(LytNode node, int keyCode, int scanCode, int modifiers) {
        if (node instanceof LytMcmcDocument mcmcBlock) {
            if (mcmcBlock.handleKeyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
        }
        for (LytNode child : node.getChildren()) {
            if (dispatchNodeKeyPressed(child, keyCode, scanCode, modifiers)) {
                return true;
            }
        }
        return false;
    }

    private static void renderEmbeddedOverlays(
            LytNode node,
            GuiGraphicsExtractor graphics,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY
    ) {
        if (node instanceof LytMcmcDocument mcmcBlock) {
            mcmcBlock.renderHoveredOverlay(graphics, screenWidth, screenHeight, mouseX, mouseY);
        }
        for (LytNode child : node.getChildren()) {
            renderEmbeddedOverlays(child, graphics, screenWidth, screenHeight, mouseX, mouseY);
        }
    }

    private static void syncWholePage(
            GuideScreen guideScreen,
            ScreenHostState state,
            String pageId,
            GuideMeBindings.BindingEntry binding
    ) {
        int gen = McmcResourceManager.INSTANCE.reloadGeneration();
        boolean pageChanged = !Objects.equals(state.boundPageId, pageId);
        boolean bindingChanged = !Objects.equals(state.boundEntry, binding);
        if (!pageChanged && !bindingChanged && state.lastReloadGen == gen) {
            return;
        }
        if (pageChanged || bindingChanged) {
            state.activeDocOverride = null;
        }
        state.boundPageId = pageId;
        state.boundEntry = binding;
        state.lastReloadGen = gen;

        DocumentTheme theme = (binding.themeId() != null && !binding.themeId().isBlank())
                ? McmcResourceManager.INSTANCE.getTheme(binding.themeId())
                : DocumentTheme.DARK_HOST;
        state.view.setTheme(theme);
        state.view.setOnDocumentLinkClick(target -> handleLinkClick(guideScreen, state, target));

        Document doc = resolveDocument(binding, state.activeDocOverride);
        state.view.setDocument(doc);
    }

    private static Document resolveDocument(GuideMeBindings.BindingEntry binding, String activeDocOverride) {
        String targetRes = (activeDocOverride != null && !activeDocOverride.isBlank())
                ? activeDocOverride
                : binding.resourceId();
        return McmcResourceManager.INSTANCE.loadDocument(targetRes).orElse(null);
    }

    private static void handleLinkClick(GuideScreen guideScreen, ScreenHostState state, String target) {
        if (target == null || target.isBlank()) {
            return;
        }
        String trimmed = target.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith("guideme:")) {
            String pagePart = trimmed.substring("guideme:".length()).trim();
            Identifier pageRl = Identifier.tryParse(pagePart);
            if (pageRl != null) {
                guideScreen.navigateTo(PageAnchor.page(pageRl));
            }
            return;
        }
        if (state.boundEntry != null) {
            Document targetDoc = resolveDocument(state.boundEntry, trimmed);
            if (targetDoc != null && !targetDoc.blocks().isEmpty()) {
                state.activeDocOverride = trimmed;
                state.view.setDocument(targetDoc);
            }
        }
    }

    private static boolean isInside(LytRect rect, double x, double y) {
        return rect != null && !rect.isEmpty()
                && x >= rect.x() && x < rect.x() + rect.width()
                && y >= rect.y() && y < rect.y() + rect.height();
    }
}
