package io.github._1nsaneeee.mcmc.integration.ftbquests;

import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.render.DocumentView;
import io.github._1nsaneeee.mcmc.render.DocumentNavigation;
import io.github._1nsaneeee.mcmc.resource.HostPreviews;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.BooleanSupplier;

/**
 * Production FTB Quests host Widget embedding DocumentView directly inside ViewQuestPanel.panelText.
 * Delegates vertical scrolling to FTB Quests' outer scroll panel, supports F3+T hot-reload,
 * in-place <Link> navigation, code Copy buttons, and unclipped foreground hover tooltips.
 */
public final class FtbQuestsDocumentWidget extends Widget {
    private static final int HORIZONTAL_PADDING = 4;
    private static final int VERTICAL_PADDING = 4;

    private final DocumentView documentView = new DocumentView();
    private final Quest quest;
    private final FtbQuestsHeaderParser.ParsedHeader initialHeader;
    private final BooleanSupplier isBlockedByModal;
    private record Scroll(double inner, double outer) {}
    private DocumentNavigation<Scroll> navigation;
    private Scroll pendingScroll;
    private boolean pageChanged;
    private int loadedGeneration = -1;
    private boolean lastCompleted = false;
    private int lastProgress = -1;
    private Map<String, TypedValue> variables;

    public FtbQuestsDocumentWidget(
            Panel panel, Quest quest, FtbQuestsHeaderParser.ParsedHeader header, BooleanSupplier isBlockedByModal
    ) {
        super(panel);
        this.quest = quest;
        this.initialHeader = header;
        this.isBlockedByModal = isBlockedByModal;
        this.navigation = new DocumentNavigation<>(header.isExternalResource() ? header.resourceId() : null);
        this.documentView.setHostBack(() -> navigation.canGoBack(), () -> {
            pendingScroll = navigation.back();
            pageChanged = true;
        });

        this.documentView.setOnDocumentLinkClick(this::navigateTo);

        reloadDocument();
        updateMeasuredSize();
    }

    private Scroll scroll() {
        Panel outer = parent.getParent();
        return new Scroll(parent.getScrollY(), outer == null ? 0 : outer.getScrollY());
    }

    public void resumeAfterReload(FtbQuestsDocumentWidget old) {
        if (old.quest != quest || !old.initialHeader.equals(initialHeader)) return;
        navigation = old.navigation;
        pendingScroll = old.pendingScroll != null ? old.pendingScroll : old.scroll();
        reloadDocument();
        updateMeasuredSize();
    }

    private void navigateTo(String targetDocId) {
        if (targetDocId == null || targetDocId.isBlank()) {
            return;
        }
        String trimmed = targetDocId.trim();
        if (trimmed.equals(navigation.current())) return;
        OptionalLong questLink = FtbQuestsContext.parseQuestLinkTarget(trimmed);
        if (questLink.isPresent()) {
            if (this.quest != null && this.quest.getQuestFile() != null) {
                Quest targetQuest = this.quest.getQuestFile().getQuest(questLink.getAsLong());
                if (targetQuest != null && getGui() instanceof QuestScreen questScreen) {
                    questScreen.open(targetQuest, true);
                }
            }
            return;
        }

        Map<String, TypedValue> context = currentQuestVariables();
        Optional<Document> target = Optional.ofNullable(HostPreviews.poll(trimmed, initialHeader.namespace(), null, context))
                .or(() -> McmcResourceManager.INSTANCE.loadDocument(trimmed, initialHeader.namespace(), context));
        if (target.isEmpty() || target.get().blocks().isEmpty()) {
            return;
        }
        navigation.open(trimmed, pendingScroll == null ? scroll() : pendingScroll);
        pendingScroll = new Scroll(0, 0);
        pageChanged = true;
    }

    /** The panel owns the scroll bounds. Rebuild it before drawing a new page or a resized document. */
    public boolean needsPanelRefresh() {
        return pageChanged || loadedGeneration != McmcResourceManager.INSTANCE.reloadGeneration()
                || lastCompleted != isQuestCompleted() || lastProgress != questProgress() || refreshPreview();
    }

    private Map<String, TypedValue> currentQuestVariables() {
        if (this.quest == null) {
            return Map.of();
        }
        boolean completed = isQuestCompleted();
        int progress = questProgress();
        return FtbQuestsContext.buildVariables(
                this.quest.getCodeString(),
                this.quest.getTitle().getString(),
                completed,
                progress
        );
    }

    private boolean isQuestCompleted() {
        if (this.quest == null || !(this.quest.getQuestFile() instanceof ClientQuestFile clientFile)) {
            return false;
        }
        TeamData data = clientFile.selfTeamData;
        return data != null && data.isCompleted(this.quest);
    }

    private int questProgress() {
        if (this.quest == null || !(this.quest.getQuestFile() instanceof ClientQuestFile clientFile)) {
            return 0;
        }
        TeamData data = clientFile.selfTeamData;
        return data != null ? data.getRelativeProgress(this.quest) : 0;
    }

    private void reloadDocument() {
        McmcResourceManager rm = McmcResourceManager.INSTANCE;
        this.loadedGeneration = rm.reloadGeneration();
        this.lastCompleted = isQuestCompleted();
        this.lastProgress = questProgress();
        this.documentView.setTheme(rm.getTheme(this.initialHeader.themeId(), DocumentTheme.DARK_HOST));

        variables = currentQuestVariables();
        Document doc;
        if (navigation.current() != null) {
            doc = rm.loadDocument(navigation.current(), this.initialHeader.namespace(), variables).orElse(null);
        } else {
            doc = rm.compileSource(this.initialHeader.inlineBody(), this.initialHeader.namespace(), variables);
        }
        this.documentView.showDocument(doc, null);
        refreshPreview();
    }

    public boolean refreshPreview() {
        return documentView.applyPreview(HostPreviews.poll(navigation.current(), initialHeader.namespace(),
                initialHeader.inlineBody(), variables));
    }

    public boolean hasContent() {
        return this.documentView.hasVisibleContent(Math.max(1, this.parent.getWidth() - HORIZONTAL_PADDING * 2));
    }

    private void updateMeasuredSize() {
        int targetW = Math.max(1, this.parent.getWidth() - HORIZONTAL_PADDING * 2);
        int contentH = this.documentView.measureHeight(targetW);
        this.setSize(targetW + HORIZONTAL_PADDING * 2, Math.max(16, contentH + VERTICAL_PADDING * 2));
    }

    public void restoreScroll() {
        if (pendingScroll == null) return;
        parent.setScrollY(pendingScroll.inner());
        Panel outer = parent.getParent();
        if (outer != null) {
            int limit = Math.max(0, outer.getContentHeight() - outer.getHeight());
            outer.setScrollY(Math.clamp(pendingScroll.outer(), 0, limit));
        }
        pendingScroll = null;
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h) {
        restoreScroll();
        int contentW = Math.max(1, w - HORIZONTAL_PADDING * 2);
        boolean blocked = this.isBlockedByModal.getAsBoolean();
        this.documentView.renderEmbedded(
                graphics,
                x + HORIZONTAL_PADDING,
                y + VERTICAL_PADDING,
                contentW,
                blocked ? Integer.MIN_VALUE : getMouseX(),
                blocked ? Integer.MIN_VALUE : getMouseY()
        );
    }

    /**
     * Invoked from ViewQuestPanelMixin after panel draw finishes so recipe bubbles & tooltips
     * render cleanly above FTB Quests' scissor region.
     */
    public void renderOverlay(GuiGraphicsExtractor graphics) {
        int screenW = getScreen().getGuiScaledWidth();
        int screenH = getScreen().getGuiScaledHeight();
        this.documentView.renderHoveredOverlay(graphics, screenW, screenH, getMouseX(), getMouseY());
    }

    @Override
    public boolean mousePressed(MouseButton button) {
        if (button != null && (button.isLeft() || button == MouseButton.BACK) && isMouseOver() && !this.isBlockedByModal.getAsBoolean()) {
            if (this.documentView.mouseClicked(getMouseX(), getMouseY(), button.getId())) {
                return true;
            }
        }
        return super.mousePressed(button);
    }

    @Override
    public boolean keyPressed(Key key) {
        KeyEvent event = key.event();
        if (isMouseOver() && !this.isBlockedByModal.getAsBoolean()
                && this.documentView.keyPressed(event.key(), event.scancode(), event.modifiers())) {
            return true;
        }
        return super.keyPressed(key);
    }
}
