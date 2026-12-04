package io.github._1nsaneeee.mcmc.screen;

import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

/**
 * Lightweight debug/author preview shell for MinecraftMarkCapability (MC).
 * Loads documents directly from McmcResourceManager (F3+T hot-reloadable), supports internal <Link> navigation,
 * and cycles through all loaded themes (vanilla, dark_host, and pack JSON themes).
 */
public final class PreviewDocumentScreen extends Screen {
    private final DocumentView documentView = new DocumentView();
    private String currentDocId;
    private int loadedGeneration = -1;
    private int themeIndex = 0;

    public PreviewDocumentScreen() {
        this("mcmc:demo");
    }

    public PreviewDocumentScreen(String docId) {
        super(Component.translatable("screen.mcmc.probe.title"));
        this.currentDocId = (docId == null || docId.isBlank()) ? "mcmc:demo" : docId.trim();
        this.documentView.setOnDocumentLinkClick(this::navigateTo);
        reloadCurrentDocument();
    }

    private void navigateTo(String targetDocId) {
        if (targetDocId == null || targetDocId.isBlank()) {
            return;
        }
        this.currentDocId = targetDocId.trim();
        reloadCurrentDocument();
    }

    private void reloadCurrentDocument() {
        McmcResourceManager rm = McmcResourceManager.INSTANCE;
        this.loadedGeneration = rm.reloadGeneration();
        Optional<Document> docOpt = rm.loadDocument(this.currentDocId);
        if (docOpt.isPresent()) {
            this.documentView.setDocument(docOpt.get());
        } else {
            String missingMd = "# 文档未找到\n\n未能从资源包加载 `" + this.currentDocId + "`。\n\n"
                    + "请检查 `assets/<namespace>/mcmc/documents/<lang>/<path>.md` 是否存在，然后按 `F3+T` 重载。\n\n"
                    + "<Link to=\"mcmc:demo\">← 返回默认示例页</Link>";
            this.documentView.setDocument(rm.compileSource(missingMd, "mcmc"));
        }
    }

    private DocumentTheme currentTheme() {
        List<DocumentTheme> themes = McmcResourceManager.INSTANCE.availableThemes();
        if (themes.isEmpty()) {
            return DocumentTheme.VANILLA;
        }
        return themes.get(Math.floorMod(this.themeIndex, themes.size()));
    }

    @Override
    protected void init() {
        super.init();
        this.documentView.setTheme(currentTheme());
        int btnY = this.height - 28;
        this.addRenderableWidget(
                Button.builder(Component.literal("主题: " + currentTheme().id()), btn -> {
                            List<DocumentTheme> themes = McmcResourceManager.INSTANCE.availableThemes();
                            if (!themes.isEmpty()) {
                                this.themeIndex = (this.themeIndex + 1) % themes.size();
                            }
                            DocumentTheme next = currentTheme();
                            this.documentView.setTheme(next);
                            btn.setMessage(Component.literal("主题: " + next.id()));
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
        // Automatically refresh if F3+T resource reload happened while screen is open
        if (this.loadedGeneration != McmcResourceManager.INSTANCE.reloadGeneration()) {
            reloadCurrentDocument();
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
