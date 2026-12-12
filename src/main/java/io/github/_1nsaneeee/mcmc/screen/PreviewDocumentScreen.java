package io.github._1nsaneeee.mcmc.screen;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.render.DocumentNavigation;
import io.github._1nsaneeee.mcmc.render.ReadingPosition;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lightweight debug/author preview shell for Markup.
 * Loads documents directly from McmcResourceManager (F3+T hot-reloadable), supports internal <Link> navigation,
 * and cycles through all loaded themes (vanilla, dark_host, and pack JSON themes).
 */
public final class PreviewDocumentScreen extends Screen {
    private final DocumentView documentView = new DocumentView();
    private final Map<String, TypedValue> itemVariables;
    private final DocumentNavigation<ReadingPosition> navigation;
    private int loadedGeneration = -1;
    private int loadedDocRevision = -1;
    private int loadedPresetRevision = -1;
    private String themeId;

    public PreviewDocumentScreen() {
        this("local:demo");
    }

    public PreviewDocumentScreen(String docId) {
        this(docId, Map.of(), null);
    }

    public PreviewDocumentScreen(String docId, Map<String, TypedValue> itemVariables, String themeId) {
        this(Component.translatable("screen.markup.probe.title"), docId, itemVariables, themeId);
    }

    public PreviewDocumentScreen(Component title, String docId, Map<String, TypedValue> itemVariables, String themeId) {
        super(title == null ? Component.translatable("screen.markup.probe.title") : title);
        this.navigation = new DocumentNavigation<>(docId == null || docId.isBlank() ? "local:demo" : docId.trim());
        this.itemVariables = Map.copyOf(itemVariables);
        this.themeId = themeId;
        this.documentView.setOnDocumentLinkClick(this::navigateTo);
        this.documentView.setHostBack(navigation::canGoBack, () -> reloadCurrentDocument(navigation.back()));
        reloadCurrentDocument(null);
    }

    private void navigateTo(String targetDocId) {
        if (targetDocId == null || targetDocId.isBlank()) {
            return;
        }
        String target = targetDocId.trim();
        if (navigation.current().equals(target)) return;
        navigation.open(target, documentView.position());
        reloadCurrentDocument(null);
    }

    private void reloadCurrentDocument(ReadingPosition position) {
        McmcResourceManager rm = McmcResourceManager.INSTANCE;
        this.loadedGeneration = rm.reloadGeneration();
        this.loadedDocRevision = McmcDocumentApi.revision();
        this.loadedPresetRevision = McmcTagPresetApi.revision();
        Optional<Document> docOpt = rm.loadDocument(navigation.current(), this.itemVariables);
        if (docOpt.isPresent()) {
            this.documentView.showDocument(docOpt.get(), position);
        } else {
            String missingMd = Component.translatable("markup.author.missing", navigation.current()).getString()
                    + "\n\n[← /markup quickstart](markup:quickstart)";
            this.documentView.showDocument(rm.compileSource(missingMd, "markup"), position);
        }
    }

    private DocumentTheme currentTheme() {
        return McmcResourceManager.INSTANCE.getTheme(this.themeId, DocumentTheme.DARK_HOST);
    }

    @Override
    protected void init() {
        super.init();
        this.documentView.setTheme(currentTheme());
        int btnY = this.height - 28;
        this.addRenderableWidget(
                Button.builder(Component.translatable("markup.preview.theme", currentTheme().id()), btn -> {
                            List<DocumentTheme> themes = McmcResourceManager.INSTANCE.availableThemes();
                            if (!themes.isEmpty()) {
                                int nextIndex = (themes.indexOf(currentTheme()) + 1) % themes.size();
                                this.themeId = themes.get(nextIndex).id();
                            }
                            DocumentTheme next = currentTheme();
                            this.documentView.setTheme(next);
                            btn.setMessage(Component.translatable("markup.preview.theme", next.id()));
                        })
                        .bounds(this.width / 2 - 134, btnY, 150, 20)
                        .build()
        );
        this.addRenderableWidget(
                Button.builder(Component.translatable("gui.done"), btn -> this.onClose())
                        .bounds(this.width / 2 + 24, btnY, 100, 20)
                        .build()
        );
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.documentView.mouseScrolled(scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.documentView.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.documentView.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Automatically refresh if F3+T resource reload or runtime KJS update happened while screen is open
        if (this.loadedGeneration != McmcResourceManager.INSTANCE.reloadGeneration()
                || this.loadedDocRevision != McmcDocumentApi.revision()
                || this.loadedPresetRevision != McmcTagPresetApi.revision()) {
            reloadCurrentDocument(documentView.position());
            this.documentView.setTheme(currentTheme());
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        int panelW = Math.min(460, this.width - 28);
        int panelLeft = (this.width - panelW) / 2;
        int panelTop = 16;
        int panelBottom = Math.max(panelTop + 60, this.height - 36);
        int panelH = panelBottom - panelTop;

        drawVanillaPanel(graphics, this.documentView.getTheme(), panelLeft, panelTop, panelW, panelH);

        int pad = 12;
        this.documentView.render(
                graphics,
                panelLeft + pad,
                panelTop + pad,
                panelW - pad * 2,
                panelH - pad * 2,
                mouseX,
                mouseY
        );

        // Render active hover tooltip outside panel scissor clip
        this.documentView.renderHoveredOverlay(graphics, this.width, this.height, mouseX, mouseY);
    }

    private static void drawVanillaPanel(GuiGraphics graphics, DocumentTheme theme, int x, int y, int w, int h) {
        graphics.fill(x + 1, y, x + w - 1, y + 1, theme.panelOuterBorder());
        graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, theme.panelOuterBorder());
        graphics.fill(x, y + 1, x + 1, y + h - 1, theme.panelOuterBorder());
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, theme.panelOuterBorder());

        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, theme.panelBg());

        graphics.fill(x + 1, y + 1, x + w - 2, y + 3, theme.panelHighlight());
        graphics.fill(x + 1, y + 1, x + 3, y + h - 2, theme.panelHighlight());
        graphics.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, theme.panelShadow());
        graphics.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, theme.panelShadow());
    }
}
