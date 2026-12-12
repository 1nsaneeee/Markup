package io.github._1nsaneeee.mcmc.mixin.ftbquests;

import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.BlankPanel;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.SimpleButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.VerticalSpaceWidget;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.util.TextUtils;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.integration.ftbquests.FtbQuestsDocumentWidget;
import io.github._1nsaneeee.mcmc.integration.ftbquests.FtbQuestsHeaderParser;
import io.github._1nsaneeee.mcmc.integration.ftbquests.QuestDescriptionEdit;
import io.github._1nsaneeee.mcmc.integration.ftbquests.SelectMcmcDocumentScreen;
import io.github._1nsaneeee.mcmc.resource.FtbQuestsBindings;
import io.github._1nsaneeee.mcmc.resource.McmcResourceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

/**
 * Optional FTB Quests host adapter mixin (only applied when ftbquests is loaded via McmcMixinPlugin).
 * - Resolves Markup documents from explicit "#!markup" headers OR zero-intrusion bindings/ftbquests.json.
 * - Adapts quest panel width automatically for Markup quests.
 * - Adds a visual document picker button in edit mode (invisible to normal players).
 * - Renders hover tooltips & recipe bubbles outside FTB Quests' scissor clip.
 */
@Mixin(value = ViewQuestPanel.class, remap = false)
public abstract class ViewQuestPanelMixin extends Panel {
    @Unique
    private static final int MCMC_DEFAULT_QUEST_WIDTH = 340;

    @Shadow
    private Quest quest;

    @Shadow
    private BlankPanel panelText;

    @Shadow
    @Final
    private List<?> pageIndices;

    @Unique
    private FtbQuestsDocumentWidget mcmc$activeWidget;
    @Unique
    private int mcmc$generation = -1;
    @Unique
    private FtbQuestsDocumentWidget mcmc$missingWidget;
    @Unique
    private FtbQuestsDocumentWidget mcmc$previousWidget;

    protected ViewQuestPanelMixin(Panel panel) {
        super(panel);
    }

    @Unique
    private Optional<FtbQuestsHeaderParser.ParsedHeader> mcmc$resolveQuestDocument(Quest targetQuest) {
        if (targetQuest == null) {
            return Optional.empty();
        }
        // Priority 1: explicit #!markup header in quest description (handwritten or bound via picker)
        Optional<FtbQuestsHeaderParser.ParsedHeader> explicit = FtbQuestsHeaderParser.parse(targetQuest.getRawDescription());
        if (explicit.isPresent()) {
            return explicit;
        }
        // Priority 2: declarative zero-intrusion bindings/ftbquests.json matched by quest ID
        Optional<FtbQuestsBindings.BindingEntry> bound = McmcResourceManager.INSTANCE.ftbQuestsBindings().resolve(targetQuest.getCodeString());
        return bound.map(entry -> new FtbQuestsHeaderParser.ParsedHeader(
                entry.resourceId(),
                entry.themeId(),
                entry.namespace(),
                entry.preferredWidth(),
                ""
        ));
    }

    @Redirect(
            method = "addWidgets()V",
            at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbquests/quest/Quest;getMinWidth()I"),
            require = 2
    )
    private int mcmc$adaptQuestPanelWidth(Quest targetQuest) {
        int original = targetQuest.getMinWidth();
        Optional<FtbQuestsHeaderParser.ParsedHeader> headerOpt = mcmc$resolveQuestDocument(targetQuest);
        if (headerOpt.isEmpty()) {
            return original;
        }
        int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int maxSafeWidth = Math.max(200, screenWidth - 40);
        int requested = headerOpt.get().preferredWidth() > 0
                ? headerOpt.get().preferredWidth()
                : Math.max(original, MCMC_DEFAULT_QUEST_WIDTH);
        return Math.min(requested, maxSafeWidth);
    }

    @Inject(method = "addWidgets()V", at = @At("HEAD"))
    private void mcmc$resetDocumentWidget(CallbackInfo ci) {
        // FTB can rebuild the panel itself before our resource-generation check runs.
        this.mcmc$previousWidget = this.mcmc$activeWidget;
        this.mcmc$activeWidget = null;
        this.mcmc$missingWidget = null;
        this.mcmc$generation = McmcResourceManager.INSTANCE.reloadGeneration();
    }

    @Inject(method = "addWidgets()V", at = @At("TAIL"))
    private void mcmc$addEditModeDocumentPickerButton(CallbackInfo ci) {
        this.mcmc$previousWidget = null;
        if (this.quest == null || this.quest.getQuestFile() == null || !this.quest.getQuestFile().canEdit()) {
            return;
        }
        SimpleButton pickerBtn = new SimpleButton(
                this,
                Component.literal("绑定 Markup 外部文档"),
                Icons.BOOK,
                (btn, mouseButton) -> {
                    Minecraft mc = Minecraft.getInstance();
                    Screen currentScreen = mc.screen;
                    Optional<FtbQuestsHeaderParser.ParsedHeader> currentHeader = mcmc$resolveQuestDocument(this.quest);
                    Quest target = this.quest;
                    var file = target.getQuestFile();
                    var locale = file.getLocale();
                    String id = target.getCodeString();
                    var mapping = McmcResourceManager.INSTANCE.ftbQuestsBindings().resolve(id);
                    var edit = new QuestDescriptionEdit(target.getRawDescription(), mapping.isPresent());
                    mc.setScreen(new SelectMcmcDocumentScreen(
                            currentScreen,
                            this.quest.getCodeString(),
                            this.quest.getTitle().getString(),
                            currentHeader.orElse(null), edit,
                            newLines -> {
                                if (this.quest != target || target.getQuestFile() != file || !file.canEdit()
                                        || !id.equals(target.getCodeString()) || !java.util.Objects.equals(locale, file.getLocale())
                                        || !mapping.equals(McmcResourceManager.INSTANCE.ftbQuestsBindings().resolve(id))
                                        || !edit.unchanged(target.getRawDescription(), mapping.isPresent())) return false;
                                if (newLines.equals(target.getRawDescription())) return true;
                                // FTB synchronizes the translated description in this setter.
                                target.setRawDescription(newLines);
                                this.refreshWidgets();
                                return true;
                            }
                    ));
                }
        );
        // Match FTB Quests' Pin/Close title-bar buttons (10x10 at y=4, 2px gap: close=w-12, pin=w-24, picker=w-36)
        pickerBtn.setPosAndSize(Math.max(24, this.width - 36), 4, 10, 10);
        this.add(pickerBtn);
    }

    @Inject(method = "onClosed()V", at = @At("HEAD"))
    private void mcmc$forgetClosedQuest(CallbackInfo ci) {
        mcmc$activeWidget = null;
        mcmc$missingWidget = null;
        mcmc$previousWidget = null;
    }

    @Inject(
            method = "addWidgets()V",
            slice = @Slice(
                    from = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbquests/client/gui/quests/ViewQuestPanel;buildPageIndices()V"),
                    to = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbquests/client/gui/quests/ViewQuestPanel;addDescriptionText(ZLnet/minecraft/network/chat/Component;)V")
            ),
            at = @At(value = "INVOKE", target = "Ljava/util/List;isEmpty()Z")
    )
    private void mcmc$addDocumentWithoutNativeDescription(CallbackInfo ci) {
        // FTB checks description visibility before this point but skips addDescriptionText when there are no pages.
        if (this.pageIndices.isEmpty()) {
            mcmc$addDocumentDescription(this.quest.getSubtitle());
        }
    }

    @Inject(method = "addDescriptionText(ZLnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void mcmc$injectDocumentDescription(boolean canEdit, Component subtitle, CallbackInfo ci) {
        if (mcmc$addDocumentDescription(subtitle)) {
            ci.cancel();
        }
    }

    @Unique
    private boolean mcmc$addDocumentDescription(Component subtitle) {
        if (this.quest == null || this.panelText == null) {
            return false;
        }
        Optional<FtbQuestsHeaderParser.ParsedHeader> headerOpt = mcmc$resolveQuestDocument(this.quest);
        if (headerOpt.isEmpty()) {
            return false;
        }

        try {
            FtbQuestsDocumentWidget widget = new FtbQuestsDocumentWidget(
                    this.panelText, this.quest, headerOpt.get(), this::mcmc$isBlockedByModal
            );
            if (mcmc$previousWidget != null) widget.resumeAfterReload(mcmc$previousWidget);
            if (!widget.hasContent()) {
                mcmc$missingWidget = widget;
                return false;
            }
            if (!TextUtils.isComponentEmpty(subtitle)) {
                this.panelText.add(new VerticalSpaceWidget(this.panelText, 7));
            }
            this.panelText.add(widget);
            this.mcmc$activeWidget = widget;
            return true;
        } catch (Throwable t) {
            this.mcmc$activeWidget = null;
            McmcMod.LOGGER.error(
                    "Failed to build Markup FTB Quests widget for quest {}; falling back to native description.",
                    this.quest.getCodeString(),
                    t
            );
            return false;
        }
    }

    @Inject(
            method = "draw(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ldev/ftb/mods/ftblibrary/client/gui/theme/Theme;IIII)V",
            at = @At("HEAD")
    )
    private void mcmc$refreshOnResourceReload(GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
        int generation = McmcResourceManager.INSTANCE.reloadGeneration();
        if (this.quest == null || this.panelText == null) return;
        boolean reloaded = this.mcmc$generation != generation;
        this.mcmc$generation = generation;
        boolean changed = mcmc$activeWidget != null && mcmc$activeWidget.needsPanelRefresh();
        boolean recovered = mcmc$missingWidget != null && mcmc$missingWidget.refreshPreview()
                && mcmc$missingWidget.hasContent();
        if (changed || recovered || (reloaded && (mcmc$activeWidget != null || mcmc$resolveQuestDocument(quest).isPresent()))) {
            // FTB caches the outer content height. Rebuild before drawing, then clamp to the new bounds.
            this.refreshWidgets();
            if (mcmc$activeWidget != null) mcmc$activeWidget.restoreScroll();
        }
    }

    @Unique
    private boolean mcmc$isBlockedByModal() {
        var gui = getGui();
        // The quest is a modal itself; only a different panel above it blocks interaction.
        return gui.anyModalPanelOpen() && ((BaseScreenAccessor) gui).mcmc$getTopInputPanel() != this;
    }

    @Inject(
            method = "draw(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ldev/ftb/mods/ftblibrary/client/gui/theme/Theme;IIII)V",
            at = @At("TAIL")
    )
    private void mcmc$renderForegroundOverlay(GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
        if (this.mcmc$activeWidget != null && this.mcmc$activeWidget.shouldDraw() && !mcmc$isBlockedByModal()) {
            this.mcmc$activeWidget.renderOverlay(graphics);
        }
    }
}
