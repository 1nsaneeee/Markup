package io.github._1nsaneeee.mcmc.screen;

import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.api.McmcTagPresetApi;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.document.DocumentIndex;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.render.DocumentNavigation;
import io.github._1nsaneeee.mcmc.render.ReadingPosition;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.resource.PreviewSession;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
    private PreviewSession session;
    private boolean automatic;
    private boolean details;
    private List<String> diagnostics = List.of();
    private Button statusButton;
    private Button themeButton;
    private List<FormattedCharSequence> messages = List.of();
    private int messageScroll;
    private Screen parent;

    PreviewDocumentScreen(String docId, Screen parent) {
        this(docId);
        this.parent = parent;
    }

    @Override
    public void onClose() {
        if (parent != null) minecraft.setScreen(parent);
        else super.onClose();
    }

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
        var target = DocumentIndex.Target.parse(docId == null ? "" : docId.trim(), "local:demo");
        this.navigation = new DocumentNavigation<>(target.id());
        if (!target.anchor().isEmpty()) documentView.jumpToHeading(target.anchor());
        this.itemVariables = Map.copyOf(itemVariables);
        this.themeId = themeId;
        this.documentView.setOnDocumentLinkClick(this::navigateTo);
        this.documentView.setHostBack(navigation::canGoBack, () -> {
            documentView.jumpToHeading(null);
            String old = navigation.current();
            var position = navigation.back();
            if (old.equals(navigation.current())) documentView.restorePosition(position);
            else changePage(position);
        });
        reloadCurrentDocument(null);
    }

    private void navigateTo(String targetDocId) {
        if (targetDocId == null || targetDocId.isBlank()) {
            return;
        }
        var target = DocumentIndex.Target.parse(targetDocId.trim(), navigation.current());
        if (navigation.current().equals(target.id())) {
            if (target.anchor().isEmpty()) return;
            navigation.remember(documentView.position());
        } else {
            navigation.open(target.id(), documentView.position());
            changePage(null);
        }
        documentView.jumpToHeading(target.anchor().isEmpty() ? null : target.anchor());
    }

    private void changePage(ReadingPosition position) {
        if (automatic) {
            updateStatus(null);
            documentView.showDocument(null, position);
        }
        reloadCurrentDocument(position);
    }

    private void reloadCurrentDocument(ReadingPosition position) {
        McmcResourceManager rm = McmcResourceManager.INSTANCE;
        this.loadedGeneration = rm.reloadGeneration();
        this.loadedDocRevision = McmcDocumentApi.revision();
        this.loadedPresetRevision = McmcTagPresetApi.revision();
        if (automatic) {
            requestPreview();
            return;
        }
        if (session != null) {
            session.close();
            session = null;
            updateStatus(null);
        }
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
        boolean startPreview = session == null && McmcClientConfig.active().livePreview();
        automatic = McmcClientConfig.active().livePreview();
        this.documentView.setTheme(currentTheme());
        int btnY = this.height - 28;
        int panelWidth = Math.min(460, width - 28);
        int left = (width - panelWidth) / 2;
        int themeWidth = panelWidth - 86;
        themeButton = this.addRenderableWidget(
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
                        .bounds(left, btnY, themeWidth, 20)
                        .build()
        );
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> onClose())
                .bounds(left + panelWidth - 80, btnY, 80, 20).build());
        wrapDiagnostics();
        Component status = statusButton == null ? Component.empty() : statusButton.getMessage();
        statusButton = addRenderableWidget(Button.builder(status, btn -> details = !details)
                .bounds(left, 4, panelWidth, 18).build());
        statusButton.visible = !messages.isEmpty();
        if (startPreview) requestPreview();
    }

    private void requestPreview() {
        if (session == null) session = new PreviewSession(itemVariables, this::updateStatus);
        session.request(navigation.current(), automatic);
    }

    private void updateStatus(PreviewSession.Result result) {
        diagnostics = result == null ? List.of() : result.messages();
        wrapDiagnostics();
        messageScroll = 0;
        if (result != null) {
            documentView.showDocument(result.visible(), documentView.position());
            if (!result.messages().isEmpty()) {
                String key = result.stale() ? "stale" : result.visible() == null ? "failed" : "warnings";
                statusButton.setMessage(Component.translatable("markup.preview." + key, result.version(), result.messages().size()));
                if (result.visible() == null) details = true;
            }
        }
        if (messages.isEmpty()) details = false;
        statusButton.visible = !messages.isEmpty();
    }

    private void wrapDiagnostics() {
        messages = diagnostics.isEmpty() ? List.of()
                : font.split(Component.literal(String.join("\n", diagnostics)), Math.min(460, width - 28) - 16);
    }

    @Override
    public void removed() {
        if (session != null) session.close();
        session = null;
        automatic = false;
        details = false;
        diagnostics = List.of();
        messages = List.of();
        super.removed();
    }

    private int detailRows() {
        return details ? Math.min(messages.size(), Math.max(2, (height - 135) / 20)) : 0;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (details && mouseY < 30 + detailRows() * 10) {
            messageScroll = Math.clamp(messageScroll - (int) Math.signum(scrollY), 0, messages.size() - detailRows());
            return true;
        }
        if (this.documentView.mouseScrolled(scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.documentView.mouseClicked(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_F5) {
            requestPreview();
            return true;
        }
        if (details && (keyCode == 266 || keyCode == 267)) {
            int count = detailRows();
            messageScroll = Math.clamp(messageScroll + (keyCode == 266 ? -count : count), 0, messages.size() - count);
            return true;
        }
        if (this.documentView.keyPressed(keyCode, event.scancode(), event.modifiers())) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Refresh after F3+T or a runtime script update.
        if (this.loadedGeneration != McmcResourceManager.INSTANCE.reloadGeneration()
                || this.loadedDocRevision != McmcDocumentApi.revision()
                || this.loadedPresetRevision != McmcTagPresetApi.revision()) {
            automatic = McmcClientConfig.active().livePreview();
            reloadCurrentDocument(documentView.position());
            this.documentView.setTheme(currentTheme());
            themeButton.setMessage(Component.translatable("markup.preview.theme", currentTheme().id()));
        }

        if (session != null) session.tick(Util.getMillis());

        int panelW = Math.min(460, this.width - 28);
        int panelLeft = (this.width - panelW) / 2;
        int rows = detailRows();
        int panelTop = statusButton.visible ? 26 + rows * 10 : 16;
        if (rows > 0) {
            messageScroll = Math.min(messageScroll, messages.size() - rows);
            graphics.fill(panelLeft, 23, panelLeft + panelW, panelTop, 0xEE18191B);
            for (int i = 0; i < rows; i++) {
                graphics.text(font, messages.get(messageScroll + i), panelLeft + 6, 25 + i * 10, 0xFFF0D9AF, false);
            }
        }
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

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        // Extract the active hover tooltip outside the panel's scissor clip.
        this.documentView.renderHoveredOverlay(graphics, this.width, this.height, mouseX, mouseY);
    }

    private static void drawVanillaPanel(GuiGraphicsExtractor graphics, DocumentTheme theme, int x, int y, int w, int h) {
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
