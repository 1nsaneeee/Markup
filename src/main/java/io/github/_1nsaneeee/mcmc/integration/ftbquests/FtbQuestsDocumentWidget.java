package io.github._1nsaneeee.mcmc.integration.ftbquests;

import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

/**
 * Production FTB Quests host Widget embedding DocumentView directly inside ViewQuestPanel.panelText.
 * Delegates vertical scrolling to FTB Quests' outer scroll panel, supports F3+T hot-reload,
 * in-place <Link> navigation, code Copy buttons, and unclipped foreground hover tooltips.
 */
public final class FtbQuestsDocumentWidget extends Widget {
    private static final int HORIZONTAL_PADDING = 4;
    private static final int VERTICAL_PADDING = 4;

    private final DocumentView documentView = new DocumentView();
    private final FtbQuestsHeaderParser.ParsedHeader initialHeader;
    private String activeResourceId;
    private int loadedGeneration = -1;

    public FtbQuestsDocumentWidget(Panel panel, FtbQuestsHeaderParser.ParsedHeader header) {
        super(panel);
        this.initialHeader = header;
        this.activeResourceId = header.isExternalResource() ? header.resourceId() : null;

        DocumentTheme theme = header.themeId() != null
                ? McmcResourceManager.INSTANCE.getTheme(header.themeId())
                : DocumentTheme.DARK_HOST;
        this.documentView.setTheme(theme);
        this.documentView.setOnDocumentLinkClick(this::navigateTo);

        reloadDocument();
        updateMeasuredSize();
    }

    private void navigateTo(String targetDocId) {
        if (targetDocId == null || targetDocId.isBlank()) {
            return;
        }
        this.activeResourceId = targetDocId.trim();
        reloadDocument();
        updateMeasuredSize();
        this.parent.alignWidgets();
    }

    private void reloadDocument() {
        McmcResourceManager rm = McmcResourceManager.INSTANCE;
        this.loadedGeneration = rm.reloadGeneration();

        Document doc;
        if (this.activeResourceId != null) {
            Optional<Document> loaded = rm.loadDocument(this.activeResourceId);
            if (loaded.isPresent()) {
                doc = loaded.get();
            } else {
                String missing = "> 未找到外部文档 `" + this.activeResourceId + "`（请检查资源包路径并按 `F3+T` 重载）。";
                doc = rm.compileSource(missing, this.initialHeader.namespace());
            }
        } else {
            doc = rm.compileSource(this.initialHeader.inlineBody(), this.initialHeader.namespace());
        }
        this.documentView.setDocument(doc);
    }

    private void updateMeasuredSize() {
        int targetW = Math.max(100, this.parent.getWidth() - HORIZONTAL_PADDING * 2);
        int contentH = this.documentView.measureHeight(targetW);
        this.setSize(targetW + HORIZONTAL_PADDING * 2, Math.max(16, contentH + VERTICAL_PADDING * 2));
    }

    @Override
    public void draw(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
        if (this.loadedGeneration != McmcResourceManager.INSTANCE.reloadGeneration()) {
            reloadDocument();
            updateMeasuredSize();
        }
        int contentW = Math.max(60, w - HORIZONTAL_PADDING * 2);
        this.documentView.renderEmbedded(
                graphics,
                x + HORIZONTAL_PADDING,
                y + VERTICAL_PADDING,
                contentW,
                getMouseX(),
                getMouseY()
        );
    }

    /**
     * Invoked from ViewQuestPanelMixin after panel draw finishes so recipe bubbles & tooltips
     * render cleanly above FTB Quests' scissor region.
     */
    public void renderOverlay(GuiGraphics graphics) {
        int screenW = getScreen().getGuiScaledWidth();
        int screenH = getScreen().getGuiScaledHeight();
        this.documentView.renderHoveredOverlay(graphics, screenW, screenH, getMouseX(), getMouseY());
    }

    @Override
    public boolean mousePressed(MouseButton button) {
        if (button != null && button.isLeft() && isMouseOver()) {
            if (this.documentView.mouseClicked(getMouseX(), getMouseY(), 0)) {
                return true;
            }
        }
        return super.mousePressed(button);
    }

    @Override
    public boolean keyPressed(Key key) {
        if (isMouseOver() && this.documentView.keyPressed(key.keyCode, key.scanCode, 0)) {
            return true;
        }
        return super.keyPressed(key);
    }
}
