package io.github._1nsaneeee.mcmc.render;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import io.github._1nsaneeee.mcmc.api.McmcDocumentApi;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.DocumentIndex;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.layout.DocumentLayoutEngine;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.interaction.ItemInteractionHandler;
import io.github._1nsaneeee.mcmc.resource.HostPreviews;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Host-agnostic embeddable document viewport.
 * Handles RenderTree caching (never reparses per frame), scissor clipping, scrolling,
 * hit testing, and pluggable tooltip bubble rendering.
 */
public final class DocumentView {
    private static final int TOOLTIP_MAX_WIDTH = 220;
    private static final int TOOLTIP_PADDING = 5;

    private Document document;
    private DocumentTheme theme = DocumentTheme.VANILLA;
    private TooltipSurfaceRenderer tooltipSurface = VanillaTooltipSurfaceRenderer.INSTANCE;
    private TextRenderBackend textBackend = VanillaTextRenderBackend.getDefault();
    private Consumer<String> onDocumentLinkClick;

    private RenderTree cachedTree;
    private int cachedWidth = -1;
    private int cachedExternalRevision;
    private BubbleLayout bubbleLayout;

    private double scrollOffset = 0.0;
    private int maxScroll = 0;

    private final List<Document> navigationHistory = new ArrayList<>();
    private final List<RecipeRenderer.SlotHit> frameRecipeSlotHits = new ArrayList<>();
    private final List<RecipeRenderer.SlotHit> frameStandaloneItemHits = new ArrayList<>();
    private RenderTree.HitRegion hoveredRegion;
    private RecipeRenderer.SlotHit hoveredSlotHit;
    private ItemStack hoveredRecipeSlotStack = ItemStack.EMPTY;
    private ItemStack hoveredAnyItemStack = ItemStack.EMPTY;
    private RenderTree.HitRegion lastCopiedRegion;
    private long lastCopiedAtMs = 0L;
    private int lastViewportX;
    private int lastViewportY;
    private int lastViewportW;
    private int lastViewportH;

    private BooleanSupplier hostCanGoBack;
    private Runnable hostBack;
    private final List<ReadingPosition.Mark> marks = new ArrayList<>();
    private ReadingPosition pendingPosition;
    private String pendingAnchor;

    public void jumpToHeading(String anchor) {
        pendingAnchor = anchor;
        cachedTree = null;
    }

    public void setHostBack(BooleanSupplier canGoBack, Runnable hostBack) {
        this.hostCanGoBack = canGoBack;
        this.hostBack = hostBack;
    }

    public void restorePosition(ReadingPosition position) {
        pendingAnchor = null;
        pendingPosition = position;
        cachedTree = null;
    }

    public ReadingPosition position() {
        return pendingPosition != null ? pendingPosition : ReadingPosition.at(marks, scrollOffset);
    }

    public void showDocument(Document document, ReadingPosition position) {
        this.document = document;
        cachedTree = null;
        bubbleLayout = null;
        hoveredRegion = lastCopiedRegion = null;
        hoveredSlotHit = null;
        hoveredAnyItemStack = hoveredRecipeSlotStack = ItemStack.EMPTY;
        frameRecipeSlotHits.clear();
        frameStandaloneItemHits.clear();
        pendingPosition = position;
        scrollOffset = 0;
        maxScroll = 0;
        marks.clear();
    }

    /** Use the currently displayed link target, including after Backspace. */
    public boolean refreshPreview(String initialId, String namespace, String inline) {
        if (!McmcClientConfig.active().livePreview()) return false;
        String target = document != null && document.documentId() != null ? document.documentId() : initialId;
        return applyPreview(HostPreviews.poll(target, namespace, inline, Map.of()));
    }

    public boolean applyPreview(Document next) {
        if (next == null || document == next || (document != null && document.sourceHash().equals(next.sourceHash()))) {
            return false;
        }
        showDocument(next, position());
        return true;
    }

    public void setDocument(Document document) {
        if (this.document != document) {
            if (this.document != null && document != null && !Objects.equals(this.document.sourceHash(), document.sourceHash())) {
                if (this.navigationHistory.size() >= 16) {
                    this.navigationHistory.removeFirst();
                }
                this.navigationHistory.add(this.document);
            }
            showDocument(document, null);
        }
    }

    public boolean canNavigateBack() {
        return hostCanGoBack != null ? hostCanGoBack.getAsBoolean() : !this.navigationHistory.isEmpty();
    }

    public boolean navigateBack() {
        if (hostBack != null) {
            if (!canNavigateBack()) return false;
            hostBack.run();
            return true;
        }
        if (this.navigationHistory.isEmpty()) {
            return false;
        }
        Document prev = this.navigationHistory.removeLast();
        showDocument(prev, null);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.9F));
        return true;
    }

    public void setTheme(DocumentTheme theme) {
        if (theme != null && !this.theme.equals(theme)) {
            this.theme = theme;
            this.cachedTree = null;
            this.bubbleLayout = null;
        }
    }

    public DocumentTheme getTheme() {
        return this.theme;
    }

    public void setTooltipSurfaceRenderer(TooltipSurfaceRenderer renderer) {
        this.tooltipSurface = renderer != null ? renderer : VanillaTooltipSurfaceRenderer.INSTANCE;
    }

    public void setTextRenderBackend(TextRenderBackend backend) {
        TextRenderBackend next = backend != null ? backend : VanillaTextRenderBackend.getDefault();
        if (this.textBackend != next) {
            this.textBackend = next;
            this.cachedTree = null;
            this.bubbleLayout = null;
        }
    }

    public void setOnDocumentLinkClick(Consumer<String> handler) {
        this.onDocumentLinkClick = handler;
    }

    public boolean mouseScrolled(double scrollY) {
        if (this.maxScroll > 0) {
            this.scrollOffset = Mth.clamp(this.scrollOffset - scrollY * 18.0, 0.0, this.maxScroll);
            return true;
        }
        return false;
    }

    /**
     * Measures full laid-out content height for host-managed scrolling containers (e.g. FTB Quests panelText).
     */
    public int measureHeight(int width) {
        if (this.document == null || width <= 8) {
            return 0;
        }
        RenderTree tree = ensureLayout(width);
        return tree.totalHeight();
    }

    public boolean hasVisibleContent(int width) {
        return this.document != null && width > 0 && ensureLayout(width).hasVisibleContent();
    }

    /**
     * Renders the document embedded inside a host-scrolled container (no internal scrollbar or scissor),
     * while preserving full hit testing for clicks and hover overlays.
     */
    public void renderEmbedded(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
        this.lastViewportX = x;
        this.lastViewportY = y;
        this.lastViewportW = width;
        this.scrollOffset = 0.0;
        this.maxScroll = 0;
        this.frameRecipeSlotHits.clear();
        this.frameStandaloneItemHits.clear();
        this.hoveredRegion = null;
        this.hoveredSlotHit = null;
        this.hoveredRecipeSlotStack = ItemStack.EMPTY;
        this.hoveredAnyItemStack = ItemStack.EMPTY;

        if (this.document == null || width <= 8) {
            return;
        }

        Font font = Minecraft.getInstance().font;
        RenderTree tree = ensureLayout(width);
        this.lastViewportH = tree.totalHeight();

        executeRenderTree(graphics, font, this.textBackend, this.theme, tree, x, y, this.frameRecipeSlotHits,
                this.frameStandaloneItemHits, Integer.MIN_VALUE, Integer.MAX_VALUE, null);

        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + tree.totalHeight()) {
            updateHoverState(tree, x, y, mouseX, mouseY);
            renderHoverHighlight(graphics, x, y);
        }
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!this.hoveredAnyItemStack.isEmpty()) {
            if (ItemInteractionHandler.dispatchKeyPressed(this.hoveredAnyItemStack, keyCode, scanCode, modifiers)) {
                return true;
            }
        }
        // Backspace navigates back to previous document when in-place link history exists
        if (keyCode == 259 && navigateBack()) {
            return true;
        }
        return false;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Mouse Back side button (GLFW_MOUSE_BUTTON_4 == 3)
        if (button == 3 && navigateBack()) {
            return true;
        }
        // Shift+Click on any hovered item triggers optional enhancers (e.g. JEI bookmark)
        if (!this.hoveredAnyItemStack.isEmpty() && Minecraft.getInstance().hasShiftDown()) {
            if (ItemInteractionHandler.dispatchItemClicked(this.hoveredAnyItemStack, button, true)) {
                return true;
            }
        }
        if (button != 0 || this.hoveredRegion == null || this.hoveredRegion.click() == null) {
            return false;
        }
        ClickAttachment click = this.hoveredRegion.click();
        if (click instanceof ClickAttachment.CopyText copyText) {
            Minecraft mc = Minecraft.getInstance();
            mc.keyboardHandler.setClipboard(copyText.text());
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.lastCopiedRegion = this.hoveredRegion;
            this.lastCopiedAtMs = System.currentTimeMillis();
            return true;
        }
        if (click instanceof ClickAttachment.DocumentLink link) {
            String docId = this.document != null ? this.document.documentId() : null;
            if (McmcDocumentApi.dispatchCustomLink(docId, link.target())) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            if (this.onDocumentLinkClick != null) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                this.onDocumentLinkClick.accept(link.target());
                return true;
            }
        }
        return false;
    }

    public void render(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int mouseX, int mouseY) {
        render(graphics, x, y, width, height, mouseX, mouseY, true);
    }

    /**
     * Renders a scrollable document viewport. Pass manageScissor=false when the host screen manages
     * its own scaled scissor stack (e.g. GuideME's IndepentScaleScreen via RenderContext.pushScissor).
     */
    public void render(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int mouseX, int mouseY, boolean manageScissor) {
        this.lastViewportX = x;
        this.lastViewportY = y;
        this.lastViewportW = width;
        this.lastViewportH = height;
        this.frameRecipeSlotHits.clear();
        this.frameStandaloneItemHits.clear();
        this.hoveredRegion = null;
        this.hoveredSlotHit = null;
        this.hoveredRecipeSlotStack = ItemStack.EMPTY;
        this.hoveredAnyItemStack = ItemStack.EMPTY;

        if (this.document == null || width <= 8 || height <= 8) {
            return;
        }

        Font font = Minecraft.getInstance().font;
        int contentWidth = width - 8;
        RenderTree tree = ensureLayout(contentWidth);

        this.maxScroll = Math.max(0, tree.totalHeight() - height);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0.0, this.maxScroll);

        int originX = x;
        int originY = y - (int) Math.round(this.scrollOffset);

        if (manageScissor) {
            graphics.enableScissor(x, y, x + width, y + height);
        }
        try {
            executeRenderTree(graphics, font, this.textBackend, this.theme, tree, originX, originY,
                    this.frameRecipeSlotHits, this.frameStandaloneItemHits, y, y + height, null);
            if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
                updateHoverState(tree, originX, originY, mouseX, mouseY);
                renderHoverHighlight(graphics, originX, originY);
            }
        } finally {
            if (manageScissor) {
                graphics.disableScissor();
            }
        }

        // Scrollbar indicator
        if (this.maxScroll > 0) {
            int trackX = x + width - 4;
            int trackTop = y + 2;
            int trackH = Math.max(12, height - 4);
            int thumbH = Math.max(16, (int) ((double) height / tree.totalHeight() * trackH));
            int thumbY = trackTop + (int) ((this.scrollOffset / this.maxScroll) * (trackH - thumbH));
            graphics.fill(trackX, trackTop, trackX + 3, trackTop + trackH, this.theme.dividerDark());
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, this.theme.textDropShadow() ? 0xFFAAB4C4 : 0xFF555555);
        }
    }

    private void renderHoverHighlight(GuiGraphicsExtractor graphics, int originX, int originY) {
        boolean hasItemEnhancer = !ItemInteractionHandler.HANDLERS.isEmpty();

        if (this.hoveredRegion != null && this.hoveredRegion.click() != null) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
            ClickAttachment click = this.hoveredRegion.click();
            if (click instanceof ClickAttachment.CopyText) {
                int rx = originX + this.hoveredRegion.x();
                int ry = originY + this.hoveredRegion.y();
                int rw = this.hoveredRegion.width();
                int rh = this.hoveredRegion.height();
                graphics.fill(rx, ry, rx + rw, ry + rh, this.theme.textDropShadow() ? 0x28FFFFFF : 0x20000000);
                graphics.outline(rx, ry, rw, rh, this.theme.linkColor());
            } else if (click instanceof ClickAttachment.DocumentLink) {
                int pillColor = this.theme.textDropShadow() ? 0x2E60A5FA : 0x202563EB;
                highlightMatchingRegions(graphics, originX, originY, this.hoveredRegion, pillColor);
            }
        } else if (this.hoveredRegion != null && this.hoveredRegion.hover() != null) {
            int pillColor = this.theme.textDropShadow() ? 0x1EFFFFFF : 0x16000000;
            highlightMatchingRegions(graphics, originX, originY, this.hoveredRegion, pillColor);
        }

        if (this.hoveredSlotHit != null) {
            boolean interactiveItem = hasItemEnhancer
                    || (this.hoveredRegion != null && (this.hoveredRegion.hover() != null || this.hoveredRegion.click() != null));
            if (interactiveItem) {
                int sx = this.hoveredSlotHit.x();
                int sy = this.hoveredSlotHit.y();
                int sw = this.hoveredSlotHit.width();
                int sh = this.hoveredSlotHit.height();
                graphics.fill(sx, sy, sx + sw, sy + sh, 0x45FFFFFF);
                if (hasItemEnhancer || (this.hoveredRegion != null && this.hoveredRegion.click() != null)) {
                    graphics.requestCursor(CursorTypes.POINTING_HAND);
                }
            }
        }
    }

    /**
     * Highlights all hit regions belonging to the same interactive link/span (including wrapped multi-line segments).
     */
    private void highlightMatchingRegions(
            GuiGraphicsExtractor graphics,
            int originX,
            int originY,
            RenderTree.HitRegion primary,
            int fillColor
    ) {
        if (this.cachedTree == null) {
            int rx = originX + primary.x();
            int ry = originY + primary.y();
            graphics.fill(rx - 1, ry, rx + primary.width() + 1, ry + primary.height(), fillColor);
            return;
        }
        for (RenderTree.HitRegion region : this.cachedTree.hits()) {
            boolean sameClick = primary.click() != null && region.click() == primary.click();
            boolean sameHover = primary.click() == null && primary.hover() != null && region.hover() == primary.hover();
            if (region == primary || sameClick || sameHover) {
                int rx = originX + region.x();
                int ry = originY + region.y();
                graphics.fill(rx - 1, ry, rx + region.width() + 1, ry + region.height(), fillColor);
            }
        }
    }

    private void updateHoverState(RenderTree tree, int originX, int originY, int mouseX, int mouseY) {
        int localX = mouseX - originX;
        int localY = mouseY - originY;
        for (int i = tree.hits().size() - 1; i >= 0; i--) {
            RenderTree.HitRegion hit = tree.hits().get(i);
            if (hit.contains(localX, localY)) {
                this.hoveredRegion = hit;
                break;
            }
        }
        for (RecipeRenderer.SlotHit slot : this.frameRecipeSlotHits) {
            if (mouseX >= slot.x() && mouseX < slot.x() + slot.width()
                    && mouseY >= slot.y() && mouseY < slot.y() + slot.height()) {
                this.hoveredSlotHit = slot;
                this.hoveredRecipeSlotStack = slot.stack();
                this.hoveredAnyItemStack = slot.stack();
                return;
            }
        }
        for (RecipeRenderer.SlotHit itemHit : this.frameStandaloneItemHits) {
            if (mouseX >= itemHit.x() && mouseX < itemHit.x() + itemHit.width()
                    && mouseY >= itemHit.y() && mouseY < itemHit.y() + itemHit.height()) {
                this.hoveredSlotHit = itemHit;
                this.hoveredAnyItemStack = itemHit.stack();
                return;
            }
        }
        if (this.hoveredRegion != null && this.hoveredRegion.hover() instanceof HoverAttachment.ItemTooltip it) {
            this.hoveredAnyItemStack = RecipeRenderer.resolveItemStack(it.itemId(), it.count(), it.componentsSpec());
        }
    }

    /**
     * Renders any active hover tooltip outside the document scissor clip so bubbles are never truncated.
     */
    public void renderHoveredOverlay(GuiGraphicsExtractor graphics, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;

        if (this.hoveredRegion != null && this.hoveredRegion.hover() != null) {
            renderHoverAttachment(graphics, font, this.hoveredRegion.hover(), this.hoveredRegion, screenWidth, screenHeight, mouseX, mouseY);
            return;
        }

        if (!this.hoveredRecipeSlotStack.isEmpty()) {
            graphics.setTooltipForNextFrame(font, this.hoveredRecipeSlotStack, mouseX, mouseY);
        }
    }

    private void renderHoverAttachment(
            GuiGraphicsExtractor graphics,
            Font font,
            HoverAttachment hover,
            RenderTree.HitRegion trigger,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY
    ) {
        if (hover instanceof HoverAttachment.ItemTooltip itemTooltip) {
            ItemStack stack = RecipeRenderer.resolveItemStack(itemTooltip.itemId(), itemTooltip.count(), itemTooltip.componentsSpec());
            if (!stack.isEmpty()) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
            return;
        }

        if (hover instanceof HoverAttachment.TextTooltip textTooltip) {
            String msg = textTooltip.text();
            if (I18n.exists(msg)) {
                msg = I18n.get(msg);
            }
            if (trigger == this.lastCopiedRegion && (System.currentTimeMillis() - this.lastCopiedAtMs) < 1500L) {
                msg = "已复制到剪贴板!";
            }
            graphics.setTooltipForNextFrame(font, Component.literal(msg), mouseX, mouseY);
            return;
        }

        int available = Math.min(TOOLTIP_MAX_WIDTH, screenWidth - 2 * (TOOLTIP_PADDING + 6));
        if (available < 20) {
            return;
        }
        if (hover instanceof HoverAttachment.RecipeTooltip recipeTooltip) {
            var prepared = ExternalContent.prepare("recipe", recipeTooltip.recipeId(), recipeTooltip.scale(), available);
            if (prepared.isEmpty()) {
                return;
            }
            ExternalContent content = prepared.get();
            BubblePos pos = drawBubble(graphics, trigger, content.width(), content.height(), screenWidth, screenHeight, mouseX, mouseY);
            if (pos != null) {
                content.drawer().draw(graphics, font, this.theme, pos.x() + TOOLTIP_PADDING, pos.y() + TOOLTIP_PADDING, null);
            }
        } else if (hover instanceof HoverAttachment.DocumentTooltip docTooltip) {
            int revision = ExternalContent.revision();
            if (this.bubbleLayout == null || this.bubbleLayout.hover() != docTooltip
                    || this.bubbleLayout.width() != available || this.bubbleLayout.externalRevision() != revision) {
                RenderTree tree = DocumentLayoutEngine.layoutBlocks(docTooltip.blocks(), available, this.textBackend, this.theme);
                int contentWidth = tree.contentWidth(this.textBackend, this.theme);
                this.bubbleLayout = new BubbleLayout(docTooltip, available, revision, contentWidth, tree);
            }
            RenderTree tree = this.bubbleLayout.tree();
            int contentWidth = Math.max(20, this.bubbleLayout.contentWidth());
            BubblePos pos = drawBubble(graphics, trigger, contentWidth, tree.totalHeight(), screenWidth, screenHeight, mouseX, mouseY);
            if (pos != null) {
                renderTreeStatic(graphics, font, this.textBackend, this.theme, tree,
                        pos.x() + TOOLTIP_PADDING, pos.y() + TOOLTIP_PADDING);
            } else {
                graphics.setTooltipForNextFrame(font, Component.translatable("markup.tooltip.too_large"), mouseX, mouseY);
            }
        }
    }

    private BubblePos drawBubble(GuiGraphicsExtractor graphics, RenderTree.HitRegion trigger, int contentWidth, int contentHeight,
                                 int screenWidth, int screenHeight, int mouseX, int mouseY) {
        int width = contentWidth + TOOLTIP_PADDING * 2;
        int height = contentHeight + TOOLTIP_PADDING * 2;
        if (width > screenWidth - 12 || height > screenHeight - 16) {
            return null;
        }
        BubblePos pos = computeBubblePosition(trigger, width, height, screenWidth, screenHeight, mouseX, mouseY);
        graphics.nextStratum();
        this.tooltipSurface.renderSurface(graphics, pos.x(), pos.y(), width, height, pos.pointerOnLeft(), pos.pointerY());
        return pos;
    }

    private record BubbleLayout(HoverAttachment.DocumentTooltip hover, int width, int externalRevision, int contentWidth, RenderTree tree) {
    }

    private record BubblePos(int x, int y, boolean pointerOnLeft, int pointerY) {
    }

    private BubblePos computeBubblePosition(
            RenderTree.HitRegion trigger,
            int boxW,
            int boxH,
            int screenW,
            int screenH,
            int mouseX,
            int mouseY
    ) {
        int originX = this.lastViewportX;
        int originY = this.lastViewportY - (int) Math.round(this.scrollOffset);
        int triggerRight = originX + trigger.x() + trigger.width();
        int triggerLeft = originX + trigger.x();
        int triggerMidY = originY + trigger.y() + trigger.height() / 2;

        boolean pointerOnLeft = true;
        int bx = triggerRight + 10;
        if (bx + boxW + 6 > screenW) {
            bx = triggerLeft - boxW - 10;
            pointerOnLeft = false;
        }
        if (bx < 6) {
            bx = Math.min(screenW - boxW - 6, mouseX + 12);
            pointerOnLeft = false;
        }
        int by = Mth.clamp(triggerMidY - boxH / 2, 8, Math.max(8, screenH - boxH - 8));
        return new BubblePos(bx, by, pointerOnLeft, triggerMidY);
    }

    private RenderTree ensureLayout(int width) {
        int revision = ExternalContent.revision();
        if (this.cachedTree != null && this.cachedWidth == width && this.cachedExternalRevision == revision) {
            return this.cachedTree;
        }
        marks.clear();
        this.cachedTree = DocumentLayoutEngine.layoutBlocks(document.blocks(), width, textBackend, theme,
                hostBack == null && !McmcClientConfig.active().livePreview() ? null : (block, top) -> marks.add(new ReadingPosition.Mark(block, top)));
        if (pendingPosition != null) {
            scrollOffset = pendingPosition.restore(marks);
            pendingPosition = null;
        }
        if (pendingAnchor != null) {
            int index = DocumentIndex.of("", document).blockFor(pendingAnchor);
            if (index >= 0) {
                var block = document.blocks().get(index);
                for (var mark : marks) {
                    if (mark.block() == block) {
                        scrollOffset = mark.top();
                        break;
                    }
                }
            }
            pendingAnchor = null;
        }
        this.cachedWidth = width;
        this.cachedExternalRevision = revision;
        return this.cachedTree;
    }

    /**
     * Stateless helper for rendering a pre-laid-out RenderTree directly (e.g. inside native Minecraft item tooltips).
     */
    public static void renderTreeStatic(
            GuiGraphicsExtractor graphics,
            Font font,
            TextRenderBackend textBackend,
            DocumentTheme theme,
            RenderTree tree,
            int originX,
            int originY
    ) {
        renderTreeStatic(graphics, font, textBackend, theme, tree, originX, originY, null);
    }

    public static void renderTreeStatic(
            GuiGraphicsExtractor graphics,
            Font font,
            TextRenderBackend textBackend,
            DocumentTheme theme,
            RenderTree tree,
            int originX,
            int originY,
            ItemStack contextStack
    ) {
        executeRenderTree(graphics, font, textBackend, theme, tree, originX, originY, null, null,
                Integer.MIN_VALUE, Integer.MAX_VALUE, contextStack);
    }

    private static void executeRenderTree(
            GuiGraphicsExtractor graphics, Font font, TextRenderBackend textBackend, DocumentTheme theme, RenderTree tree,
            int originX, int originY, List<RecipeRenderer.SlotHit> outSlotHits, List<RecipeRenderer.SlotHit> outStandaloneItemHits,
            int clipTop, int clipBottom, ItemStack contextStack
    ) {
        for (RenderTree.DrawOp op : tree.ops()) {
            int drawY = originY + op.y();
            if (drawY >= clipBottom || (drawY < clipTop && drawY + op.height(textBackend, theme) <= clipTop)) {
                continue;
            }
            if (op instanceof RenderTree.DrawOp.Rect rect) {
                graphics.fill(
                        originX + rect.x(),
                        originY + rect.y(),
                        originX + rect.x() + rect.width(),
                        originY + rect.y() + rect.height(),
                        rect.color()
                );
            } else if (op instanceof RenderTree.DrawOp.Outline outline) {
                graphics.outline(
                        originX + outline.x(),
                        originY + outline.y(),
                        outline.width(),
                        outline.height(),
                        outline.color()
                );
            } else if (op instanceof RenderTree.DrawOp.TextRun textRun) {
                textBackend.draw(
                        graphics,
                        textRun.text(),
                        originX + textRun.x(),
                        originY + textRun.y(),
                        textRun.style(),
                        theme,
                        textRun.color(),
                        textRun.dropShadow(),
                        textRun.scale()
                );
            } else if (op instanceof RenderTree.DrawOp.ItemDraw itemDraw) {
                drawItem(graphics, font, theme, itemDraw, originX, originY, outStandaloneItemHits, contextStack);
            } else if (op instanceof RenderTree.DrawOp.ExternalDraw external) {
                external.content().drawer().draw(graphics, font, theme, originX + external.x(), originY + external.y(), outSlotHits);
            } else if (op instanceof RenderTree.DrawOp.ImageDraw imageDraw) {
                drawImage(graphics, font, theme, imageDraw, originX, originY);
            } else if (op instanceof RenderTree.DrawOp.IconDraw iconDraw) {
                drawSemanticIcon(graphics, iconDraw, originX, originY);
            }
        }
    }

    private static void drawImage(
            GuiGraphicsExtractor graphics,
            Font font,
            DocumentTheme theme,
            RenderTree.DrawOp.ImageDraw imageDraw,
            int originX,
            int originY
    ) {
        int dx = originX + imageDraw.x();
        int dy = originY + imageDraw.y();
        int w = imageDraw.width();
        int h = imageDraw.height();
        String spec = imageDraw.textureId();
        if (McmcImageManager.isManagedSpec(spec)) {
            McmcImageManager.ResolvedTexture resolved = McmcImageManager.resolveForRender(spec);
            if (resolved.state() == McmcImageManager.State.READY && resolved.textureId() != null) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, resolved.textureId(), dx, dy, 0, 0, w, h, w, h);
                return;
            }
            // Subtle placeholder box while async image downloads or if unavailable
            graphics.fill(dx, dy, dx + w, dy + h, theme.codeBg());
            graphics.outline(dx, dy, w, h, theme.tableBorderColor());
            String marker = resolved.state() == McmcImageManager.State.LOADING ? "..." : "!";
            int tw = font.width(marker);
            graphics.text(font, marker, dx + (w - tw) / 2, dy + Math.max(0, (h - font.lineHeight) / 2),
                    theme.mutedTextColor(), theme.textDropShadow());
            return;
        }
        Identifier tex = Identifier.tryParse(spec);
        if (tex != null) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, tex, dx, dy, 0, 0, w, h, w, h);
        }
    }

    private static void drawSemanticIcon(GuiGraphicsExtractor graphics, RenderTree.DrawOp.IconDraw icon, int originX, int originY) {
        String spec = icon.iconSpec();
        if (spec == null || spec.isBlank()) {
            return;
        }
        int dx = originX + icon.x();
        int dy = originY + icon.y();
        if (spec.startsWith("icon:")) {
            BuiltinPixelIcons.render(graphics, spec.substring("icon:".length()), dx, dy, icon.tintColor());
            return;
        }
        if (spec.startsWith("item:")) {
            ItemStack stack = RecipeRenderer.resolveItemStack(spec.substring("item:".length()), 1);
            if (!stack.isEmpty()) {
                float scale = icon.size() / 16.0f;
                graphics.pose().pushMatrix();
                graphics.pose().translate(dx, dy);
                graphics.pose().scale(scale);
                graphics.item(stack, 0, 0);
                graphics.pose().popMatrix();
            }
            return;
        }
        Identifier tex = Identifier.tryParse(spec);
        if (tex != null) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, tex, dx, dy, 0, 0,
                    icon.size(), icon.size(), icon.size(), icon.size());
        }
    }

    private static void drawItem(
            GuiGraphicsExtractor graphics,
            Font font,
            DocumentTheme theme,
            RenderTree.DrawOp.ItemDraw draw,
            int originX,
            int originY,
            List<RecipeRenderer.SlotHit> outStandaloneItemHits, ItemStack contextStack
    ) {
        ItemStack stack = InlineNode.Item.SELF.equals(draw.itemId()) ? contextStack
                : RecipeRenderer.resolveItemStack(draw.itemId(), draw.count(), draw.componentsSpec());
        if (stack == null || stack.isEmpty()) {
            return;
        }
        int drawX = originX + draw.x();
        int drawY = originY + draw.y();
        graphics.pose().pushMatrix();
        graphics.pose().translate(drawX, drawY);
        if (Math.abs(draw.scale() - 1.0f) > 0.01f) {
            graphics.pose().scale(draw.scale());
        }
        int itemOffset = 0;
        if (draw.slotFrame()) {
            RecipeRenderer.drawVanillaSlot(graphics, theme, 0, 0, 18, 18);
            itemOffset = 1;
        }
        graphics.item(stack, itemOffset, itemOffset);
        graphics.itemDecorations(font, stack, itemOffset, itemOffset);
        graphics.pose().popMatrix();

        if (outStandaloneItemHits != null) {
            int size = Math.max(1, Math.round((draw.slotFrame() ? 18 : 16) * draw.scale()));
            outStandaloneItemHits.add(new RecipeRenderer.SlotHit(drawX, drawY, size, size, stack));
        }
    }
}
