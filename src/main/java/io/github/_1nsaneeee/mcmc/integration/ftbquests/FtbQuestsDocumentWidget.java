package io.github._1nsaneeee.mcmc.integration.ftbquests;

import dev.ftb.mods.ftblibrary.client.gui.input.Key;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.layout.WidgetLayout;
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
    private String activeResourceId;
    private int loadedGeneration = -1;
    private boolean lastCompleted = false;
    private int lastProgress = -1;

    public FtbQuestsDocumentWidget(
            Panel panel, Quest quest, FtbQuestsHeaderParser.ParsedHeader header, BooleanSupplier isBlockedByModal
    ) {
        super(panel);
        this.quest = quest;
        this.initialHeader = header;
        this.isBlockedByModal = isBlockedByModal;
        this.activeResourceId = header.isExternalResource() ? header.resourceId() : null;

        this.documentView.setOnDocumentLinkClick(this::navigateTo);

        reloadDocument();
        updateMeasuredSize();
    }

    private void navigateTo(String targetDocId) {
        if (targetDocId == null || targetDocId.isBlank()) {
            return;
        }
        String trimmed = targetDocId.trim();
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

        Optional<Document> target = McmcResourceManager.INSTANCE.loadDocument(
                trimmed,
                this.initialHeader.namespace(),
                currentQuestVariables()
        );
        if (target.isEmpty() || target.get().blocks().isEmpty()) {
            return;
        }
        this.activeResourceId = trimmed;
        this.documentView.setDocument(target.get());
        updateMeasuredSize();
        relayoutHostPanels(true);
    }

    /**
     * Re-aligns FTB Quests' BlankPanel (panelText) with Vertical layout so trailing widgets
     * such as the edit button move below the resized document, and resets scroll to top on navigation.
     */
    private void relayoutHostPanels(boolean resetScroll) {
        if (this.parent == null) {
            return;
        }
        int alignedH = this.parent.align(new WidgetLayout.Vertical(0, 1, 0));
        this.parent.setHeight(Math.max(this.height, alignedH));
        if (resetScroll) {
            this.parent.setScrollY(0);
        }
        Panel contentPanel = this.parent.getParent();
        if (contentPanel != null) {
            if (resetScroll) {
                contentPanel.setScrollY(0);
            }
            Panel viewPanel = contentPanel.getParent();
            if (viewPanel != null) {
                int maxPanelH = Math.max(120, getScreen().getGuiScaledHeight() - 32);
                int desiredPanelH = Math.min(maxPanelH, contentPanel.getContentHeight() + 20);
                if (desiredPanelH > viewPanel.getHeight()) {
                    viewPanel.setHeight(desiredPanelH);
                    contentPanel.setHeight(Math.max(40, desiredPanelH - 18));
                    viewPanel.setY(Math.max(8, (getScreen().getGuiScaledHeight() - viewPanel.getHeight()) / 2));
                }
            }
        }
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

        Map<String, TypedValue> vars = currentQuestVariables();
        Document doc;
        if (this.activeResourceId != null) {
            doc = rm.loadDocument(this.activeResourceId, this.initialHeader.namespace(), vars).orElse(null);
        } else {
            doc = rm.compileSource(this.initialHeader.inlineBody(), this.initialHeader.namespace(), vars);
        }
        this.documentView.setDocument(doc);
    }

    public boolean hasContent() {
        return this.documentView.hasVisibleContent(Math.max(1, this.parent.getWidth() - HORIZONTAL_PADDING * 2));
    }

    private void updateMeasuredSize() {
        int targetW = Math.max(1, this.parent.getWidth() - HORIZONTAL_PADDING * 2);
        int contentH = this.documentView.measureHeight(targetW);
        this.setSize(targetW + HORIZONTAL_PADDING * 2, Math.max(16, contentH + VERTICAL_PADDING * 2));
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h) {
        boolean completedNow = isQuestCompleted();
        int progressNow = questProgress();
        if (this.loadedGeneration != McmcResourceManager.INSTANCE.reloadGeneration()
                || this.lastCompleted != completedNow
                || this.lastProgress != progressNow) {
            reloadDocument();
            updateMeasuredSize();
            relayoutHostPanels(false);
        }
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
        if (button != null && button.isLeft() && isMouseOver() && !this.isBlockedByModal.getAsBoolean()) {
            if (this.documentView.mouseClicked(getMouseX(), getMouseY(), 0)) {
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
