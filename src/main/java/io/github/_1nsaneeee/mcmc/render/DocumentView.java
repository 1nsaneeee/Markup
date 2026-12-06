package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.Document;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.layout.DocumentLayoutEngine;
import io.github._1nsaneeee.mcmc.document.layout.RenderTree;
import io.github._1nsaneeee.mcmc.interaction.ItemInteractionHandler;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
    private String cachedHash;
    private int cachedWidth = -1;
    private String cachedThemeId;
    private String cachedTextBackendId;

    private double scrollOffset = 0.0;
    private int maxScroll = 0;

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

    public void setDocument(Document document) {
        if (this.document != document) {
            this.document = document;
            this.cachedTree = null;
            this.scrollOffset = 0.0;
        }
    }

    public void setTheme(DocumentTheme theme) {
        if (theme != null && !Objects.equals(this.theme.id(), theme.id())) {
            this.theme = theme;
            this.cachedTree = null;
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
        if (!Objects.equals(this.textBackend.id(), next.id())) {
            this.textBackend = next;
            this.cachedTree = null;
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
        RenderTree tree = ensureLayout(Math.max(40, width));
        return tree.totalHeight();
    }

    /**
     * Renders the document embedded inside a host-scrolled container (no internal scrollbar or scissor),
     * while preserving full hit testing for clicks and hover overlays.
     */
    public void renderEmbedded(GuiGraphics graphics, int x, int y, int width, int mouseX, int mouseY) {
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
        RenderTree tree = ensureLayout(Math.max(40, width));
        this.lastViewportH = tree.totalHeight();

        executeRenderTree(graphics, font, this.textBackend, this.theme, tree, x, y, this.frameRecipeSlotHits, this.frameStandaloneItemHits);

        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + tree.totalHeight()) {
            updateHoverState(tree, x, y, mouseX, mouseY);
            renderHoverHighlight(graphics, x, y);
        }
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!this.hoveredAnyItemStack.isEmpty()) {
            return ItemInteractionHandler.dispatchKeyPressed(this.hoveredAnyItemStack, keyCode, scanCode, modifiers);
        }
        return false;
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Shift+Click on any hovered item triggers optional enhancers (e.g. JEI bookmark)
        if (!this.hoveredAnyItemStack.isEmpty() && Screen.hasShiftDown()) {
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
        if (click instanceof ClickAttachment.DocumentLink link && this.onDocumentLinkClick != null) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.onDocumentLinkClick.accept(link.target());
            return true;
        }
        return false;
    }

    public void render(GuiGraphics graphics, int x, int y, int width, int height, int mouseX, int mouseY) {
        render(graphics, x, y, width, height, mouseX, mouseY, true);
    }

    /**
     * Renders a scrollable document viewport. Pass manageScissor=false when the host screen manages
     * its own scaled scissor stack (e.g. GuideME's IndepentScaleScreen via RenderContext.pushScissor).
     */
    public void render(GuiGraphics graphics, int x, int y, int width, int height, int mouseX, int mouseY, boolean manageScissor) {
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
        int contentWidth = Math.max(40, width - 8);
        RenderTree tree = ensureLayout(contentWidth);

        this.maxScroll = Math.max(0, tree.totalHeight() - height);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0.0, this.maxScroll);

        int originX = x;
        int originY = y - (int) Math.round(this.scrollOffset);

        if (manageScissor) {
            graphics.enableScissor(x, y, x + width, y + height);
        }
        executeRenderTree(graphics, font, this.textBackend, this.theme, tree, originX, originY, this.frameRecipeSlotHits, this.frameStandaloneItemHits);

        // Hit testing & hover visual feedback inside viewport scissor
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            updateHoverState(tree, originX, originY, mouseX, mouseY);
            renderHoverHighlight(graphics, originX, originY);
        }
        if (manageScissor) {
            graphics.disableScissor();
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

    private void renderHoverHighlight(GuiGraphics graphics, int originX, int originY) {
        boolean hasItemEnhancer = !ItemInteractionHandler.HANDLERS.isEmpty();

        if (this.hoveredRegion != null && this.hoveredRegion.click() != null) {
            McmcCursor.requestHand();
            ClickAttachment click = this.hoveredRegion.click();
            if (click instanceof ClickAttachment.CopyText) {
                int rx = originX + this.hoveredRegion.x();
                int ry = originY + this.hoveredRegion.y();
                int rw = this.hoveredRegion.width();
                int rh = this.hoveredRegion.height();
                graphics.fill(rx, ry, rx + rw, ry + rh, this.theme.textDropShadow() ? 0x28FFFFFF : 0x20000000);
                graphics.renderOutline(rx, ry, rw, rh, this.theme.linkColor());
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
                    McmcCursor.requestHand();
                }
            }
        }
    }

    /**
     * Highlights all hit regions belonging to the same interactive link/span (including wrapped multi-line segments).
     */
    private void highlightMatchingRegions(
            GuiGraphics graphics,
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
            this.hoveredAnyItemStack = RecipeRenderer.resolveItemStack(it.itemId(), it.count());
        }
    }

    /**
     * Renders any active hover tooltip outside the document scissor clip so bubbles are never truncated.
     */
    public void renderHoveredOverlay(GuiGraphics graphics, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;

        if (this.hoveredRegion != null && this.hoveredRegion.hover() != null) {
            renderHoverAttachment(graphics, font, this.hoveredRegion.hover(), this.hoveredRegion, screenWidth, screenHeight, mouseX, mouseY);
            return;
        }

        if (!this.hoveredRecipeSlotStack.isEmpty()) {
            graphics.renderTooltip(font, this.hoveredRecipeSlotStack, mouseX, mouseY);
        }
    }

    private void renderHoverAttachment(
            GuiGraphics graphics,
            Font font,
            HoverAttachment hover,
            RenderTree.HitRegion trigger,
            int screenWidth,
            int screenHeight,
            int mouseX,
            int mouseY
    ) {
        if (hover instanceof HoverAttachment.ItemTooltip itemTooltip) {
            ItemStack stack = RecipeRenderer.resolveItemStack(itemTooltip.itemId(), itemTooltip.count());
            if (!stack.isEmpty()) {
                graphics.renderTooltip(font, stack, mouseX, mouseY);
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
            graphics.renderTooltip(font, Component.literal(msg), mouseX, mouseY);
            return;
        }

        // Rich bubble tooltip (RecipeTooltip or DocumentTooltip) rendered via pluggable TooltipSurfaceRenderer
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);

        if (hover instanceof HoverAttachment.RecipeTooltip recipeTooltip) {
            RecipeRenderer.Size size = RecipeRenderer.measure(recipeTooltip.recipeId(), recipeTooltip.scale());
            int boxW = size.width() + TOOLTIP_PADDING * 2;
            int boxH = size.height() + TOOLTIP_PADDING * 2;
            BubblePos pos = computeBubblePosition(trigger, boxW, boxH, screenWidth, screenHeight, mouseX, mouseY);
            this.tooltipSurface.renderSurface(graphics, pos.x(), pos.y(), boxW, boxH, pos.pointerOnLeft(), pos.pointerY());
            RecipeRenderer.render(
                    graphics,
                    font,
                    DocumentTheme.VANILLA,
                    recipeTooltip.recipeId(),
                    pos.x() + TOOLTIP_PADDING,
                    pos.y() + TOOLTIP_PADDING,
                    recipeTooltip.scale(),
                    null
            );
        } else if (hover instanceof HoverAttachment.DocumentTooltip docTooltip) {
            RenderTree subTree = DocumentLayoutEngine.layoutBlocks(docTooltip.blocks(), TOOLTIP_MAX_WIDTH, this.textBackend, DocumentTheme.VANILLA);
            int contentW = computeTightContentWidth(subTree, this.textBackend, DocumentTheme.VANILLA);
            int boxW = Math.max(20, contentW) + TOOLTIP_PADDING * 2;
            int boxH = Math.max(14, subTree.totalHeight()) + TOOLTIP_PADDING * 2;
            BubblePos pos = computeBubblePosition(trigger, boxW, boxH, screenWidth, screenHeight, mouseX, mouseY);
            this.tooltipSurface.renderSurface(graphics, pos.x(), pos.y(), boxW, boxH, pos.pointerOnLeft(), pos.pointerY());
            executeRenderTree(graphics, font, this.textBackend, DocumentTheme.VANILLA, subTree, pos.x() + TOOLTIP_PADDING, pos.y() + TOOLTIP_PADDING, null, null);
        }

        graphics.pose().popPose();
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

    private static int computeTightContentWidth(RenderTree tree, TextRenderBackend textBackend, DocumentTheme theme) {
        int maxRight = 0;
        for (RenderTree.DrawOp op : tree.ops()) {
            if (op instanceof RenderTree.DrawOp.Rect r) {
                maxRight = Math.max(maxRight, r.x() + r.width());
            } else if (op instanceof RenderTree.DrawOp.Outline o) {
                maxRight = Math.max(maxRight, o.x() + o.width());
            } else if (op instanceof RenderTree.DrawOp.TextRun t) {
                int w = textBackend.measureWidth(t.text(), t.style(), theme, t.scale());
                maxRight = Math.max(maxRight, t.x() + w);
            } else if (op instanceof RenderTree.DrawOp.ItemDraw item) {
                int s = Math.round((item.slotFrame() ? 18 : 16) * item.scale());
                maxRight = Math.max(maxRight, item.x() + s);
            } else if (op instanceof RenderTree.DrawOp.RecipeDraw r) {
                RecipeRenderer.Size sz = RecipeRenderer.measure(r.recipeId(), r.scale());
                maxRight = Math.max(maxRight, r.x() + sz.width());
            } else if (op instanceof RenderTree.DrawOp.ImageDraw img) {
                maxRight = Math.max(maxRight, img.x() + img.width());
            } else if (op instanceof RenderTree.DrawOp.IconDraw icon) {
                maxRight = Math.max(maxRight, icon.x() + icon.size());
            }
        }
        return maxRight > 0 ? Math.min(tree.width(), maxRight) : tree.width();
    }

    private RenderTree ensureLayout(int width) {
        if (this.cachedTree != null
                && this.cachedWidth == width
                && Objects.equals(this.cachedHash, this.document.sourceHash())
                && Objects.equals(this.cachedThemeId, this.theme.id())
                && Objects.equals(this.cachedTextBackendId, this.textBackend.id())) {
            return this.cachedTree;
        }
        this.cachedTree = DocumentLayoutEngine.layout(this.document, width, this.textBackend, this.theme);
        this.cachedWidth = width;
        this.cachedHash = this.document.sourceHash();
        this.cachedThemeId = this.theme.id();
        this.cachedTextBackendId = this.textBackend.id();
        return this.cachedTree;
    }

    /**
     * Stateless helper for rendering a pre-laid-out RenderTree directly (e.g. inside native Minecraft item tooltips).
     */
    public static void renderTreeStatic(
            GuiGraphics graphics,
            Font font,
            TextRenderBackend textBackend,
            DocumentTheme theme,
            RenderTree tree,
            int originX,
            int originY
    ) {
        executeRenderTree(graphics, font, textBackend, theme, tree, originX, originY, null, null);
    }

    private static void executeRenderTree(
            GuiGraphics graphics,
            Font font,
            TextRenderBackend textBackend,
            DocumentTheme theme,
            RenderTree tree,
            int originX,
            int originY,
            List<RecipeRenderer.SlotHit> outSlotHits,
            List<RecipeRenderer.SlotHit> outStandaloneItemHits
    ) {
        for (RenderTree.DrawOp op : tree.ops()) {
            if (op instanceof RenderTree.DrawOp.Rect rect) {
                graphics.fill(
                        originX + rect.x(),
                        originY + rect.y(),
                        originX + rect.x() + rect.width(),
                        originY + rect.y() + rect.height(),
                        rect.color()
                );
            } else if (op instanceof RenderTree.DrawOp.Outline outline) {
                graphics.renderOutline(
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
                drawItem(graphics, font, theme, itemDraw, originX, originY, outStandaloneItemHits);
            } else if (op instanceof RenderTree.DrawOp.RecipeDraw recipeDraw) {
                RecipeRenderer.render(
                        graphics,
                        font,
                        theme,
                        recipeDraw.recipeId(),
                        originX + recipeDraw.x(),
                        originY + recipeDraw.y(),
                        recipeDraw.scale(),
                        outSlotHits
                );
            } else if (op instanceof RenderTree.DrawOp.ImageDraw imageDraw) {
                ResourceLocation tex = ResourceLocation.tryParse(imageDraw.textureId());
                if (tex != null) {
                    graphics.blit(
                            tex,
                            originX + imageDraw.x(),
                            originY + imageDraw.y(),
                            0,
                            0,
                            imageDraw.width(),
                            imageDraw.height(),
                            imageDraw.width(),
                            imageDraw.height()
                    );
                }
            } else if (op instanceof RenderTree.DrawOp.IconDraw iconDraw) {
                drawSemanticIcon(graphics, iconDraw, originX, originY);
            }
        }
    }

    private static void drawSemanticIcon(GuiGraphics graphics, RenderTree.DrawOp.IconDraw icon, int originX, int originY) {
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
                graphics.pose().pushPose();
                graphics.pose().translate(dx, dy, 0);
                graphics.pose().scale(scale, scale, 1.0f);
                graphics.renderItem(stack, 0, 0);
                graphics.pose().popPose();
            }
            return;
        }
        ResourceLocation tex = ResourceLocation.tryParse(spec);
        if (tex != null) {
            graphics.blit(tex, dx, dy, 0, 0, icon.size(), icon.size(), icon.size(), icon.size());
        }
    }

    private static void drawItem(
            GuiGraphics graphics,
            Font font,
            DocumentTheme theme,
            RenderTree.DrawOp.ItemDraw draw,
            int originX,
            int originY,
            List<RecipeRenderer.SlotHit> outStandaloneItemHits
    ) {
        ItemStack stack = RecipeRenderer.resolveItemStack(draw.itemId(), draw.count());
        if (stack.isEmpty()) {
            return;
        }
        int drawX = originX + draw.x();
        int drawY = originY + draw.y();
        graphics.pose().pushPose();
        graphics.pose().translate(drawX, drawY, 0);
        if (Math.abs(draw.scale() - 1.0f) > 0.01f) {
            graphics.pose().scale(draw.scale(), draw.scale(), 1.0f);
        }
        int itemOffset = 0;
        if (draw.slotFrame()) {
            RecipeRenderer.drawVanillaSlot(graphics, theme, 0, 0, 18, 18);
            itemOffset = 1;
        }
        graphics.renderItem(stack, itemOffset, itemOffset);
        graphics.renderItemDecorations(font, stack, itemOffset, itemOffset);
        graphics.pose().popPose();

        if (outStandaloneItemHits != null) {
            int size = Math.max(8, Math.round((draw.slotFrame() ? 18 : 16) * draw.scale()));
            outStandaloneItemHits.add(new RecipeRenderer.SlotHit(drawX, drawY, size, size, stack));
        }
    }
}
