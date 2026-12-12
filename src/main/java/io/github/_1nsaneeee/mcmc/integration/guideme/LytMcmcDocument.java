package io.github._1nsaneeee.mcmc.integration.guideme;

import guideme.PageAnchor;
import guideme.document.LytRect;
import guideme.document.block.LytBlock;
import guideme.document.interaction.InteractiveElement;
import guideme.layout.LayoutContext;
import guideme.render.RenderContext;
import guideme.ui.GuideUiHost;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * Native GuideME LytBlock embedding an Markup DocumentView inside any GuideME LytDocument.
 * Allows Markup documents to live side-by-side with GuideME's native blocks (such as <GameScene>).
 */
public final class LytMcmcDocument extends LytBlock implements InteractiveElement {
    private final String resourceId;
    private final String inlineMarkdown;
    private final String themeId;
    private final String namespace;

    private final DocumentView view = new DocumentView();
    private int lastReloadGen = -1;
    private String activeDocOverride;
    private int lastMouseDocX = -10000;
    private int lastMouseDocY = -10000;
    private boolean hoveredInDoc;

    public LytMcmcDocument(String resourceId, String inlineMarkdown, String themeId, String namespace) {
        this.resourceId = resourceId;
        this.inlineMarkdown = inlineMarkdown != null ? inlineMarkdown : "";
        this.themeId = themeId;
        this.namespace = (namespace != null && !namespace.isBlank()) ? namespace : "markup";
    }

    private void ensureSynced(GuideUiHost uiHost) {
        if (uiHost != null) {
            this.view.setOnDocumentLinkClick(target -> handleLinkClick(uiHost, target));
        }
        int gen = McmcResourceManager.INSTANCE.reloadGeneration();
        if (this.lastReloadGen == gen) {
            return;
        }
        this.lastReloadGen = gen;

        DocumentTheme theme = McmcResourceManager.INSTANCE.getTheme(this.themeId, DocumentTheme.DARK_HOST);
        this.view.setTheme(theme);

        this.view.setDocument(resolveDocument());
    }

    boolean refreshPreview() {
        ensureSynced(null);
        String target = activeDocOverride == null ? resourceId : activeDocOverride;
        return view.refreshPreview(target, namespace, inlineMarkdown);
    }

    private Document resolveDocument() {
        String targetRes = (this.activeDocOverride != null && !this.activeDocOverride.isBlank())
                ? this.activeDocOverride
                : this.resourceId;
        if (targetRes != null && !targetRes.isBlank()) {
            return McmcResourceManager.INSTANCE.loadDocument(targetRes)
                    .orElseGet(() -> McmcResourceManager.INSTANCE.compileSource(
                            "## Missing Markup Document\n\nResource `" + targetRes + "` was not found.",
                            this.namespace
                    ));
        }
        return McmcResourceManager.INSTANCE.compileSource(this.inlineMarkdown, this.namespace);
    }

    private void handleLinkClick(GuideUiHost uiHost, String target) {
        if (target == null || target.isBlank()) {
            return;
        }
        String trimmed = target.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith("guideme:")) {
            String pagePart = trimmed.substring("guideme:".length()).trim();
            ResourceLocation pageRl = ResourceLocation.tryParse(pagePart);
            if (pageRl != null) {
                uiHost.navigateTo(PageAnchor.page(pageRl));
            }
            return;
        }
        this.activeDocOverride = trimmed;
        this.lastReloadGen = -1;
        this.view.setDocument(resolveDocument());
    }

    @Override
    protected LytRect computeLayout(LayoutContext context, int x, int y, int availableWidth) {
        ensureSynced(null);
        int width = Math.max(40, availableWidth);
        int height = Math.max(16, this.view.measureHeight(width));
        return new LytRect(x, y, width, height);
    }

    @Override
    protected void onLayoutMoved(int deltaX, int deltaY) {
        // DocumentView uses getBounds() coordinates dynamically on each render pass.
    }

    @Override
    public void renderBatch(RenderContext context, MultiBufferSource buffers) {
        // Rendered in render(RenderContext) via DocumentView.renderEmbedded.
    }

    @Override
    public void render(RenderContext context) {
        ensureSynced(null);
        LytRect b = getBounds();
        if (b == null || b.isEmpty()) {
            return;
        }
        this.view.renderEmbedded(
                context.guiGraphics(),
                b.x(),
                b.y(),
                b.width(),
                this.hoveredInDoc ? this.lastMouseDocX : -10000,
                this.hoveredInDoc ? this.lastMouseDocY : -10000
        );
    }

    @Override
    public boolean mouseMoved(GuideUiHost screen, int x, int y) {
        ensureSynced(screen);
        this.lastMouseDocX = x;
        this.lastMouseDocY = y;
        LytRect b = getBounds();
        this.hoveredInDoc = b != null && x >= b.x() && x < b.x() + b.width() && y >= b.y() && y < b.y() + b.height();
        return false;
    }

    @Override
    public boolean mouseClicked(GuideUiHost screen, int x, int y, int button) {
        ensureSynced(screen);
        this.lastMouseDocX = x;
        this.lastMouseDocY = y;
        return this.view.mouseClicked(x, y, button);
    }

    public boolean handleKeyPressed(int keyCode, int scanCode, int modifiers) {
        return this.hoveredInDoc && this.view.keyPressed(keyCode, scanCode, modifiers);
    }

    public void renderHoveredOverlay(GuiGraphics graphics, int screenWidth, int screenHeight, int screenMouseX, int screenMouseY) {
        if (this.hoveredInDoc) {
            this.view.renderHoveredOverlay(graphics, screenWidth, screenHeight, screenMouseX, screenMouseY);
        }
    }

    public void clearHover() {
        this.hoveredInDoc = false;
    }
}
