package io.github._1nsaneeee.mcmc.mixin.ftbquests;

import dev.ftb.mods.ftblibrary.ui.BlankPanel;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.VerticalSpaceWidget;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.util.TextUtils;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.integration.ftbquests.FtbQuestsDocumentWidget;
import io.github._1nsaneeee.mcmc.integration.ftbquests.FtbQuestsHeaderParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/**
 * Optional FTB Quests host adapter mixin (only applied when ftbquests is loaded via McmcMixinPlugin).
 * Intercepts ViewQuestPanel.addDescriptionText and adapts quest panel width only when quest opts in with "#!mcmc".
 * Any failure falls back safely to FTB Quests' native description rendering.
 */
@Mixin(value = ViewQuestPanel.class, remap = false)
public abstract class ViewQuestPanelMixin {
    @Unique
    private static final int MCMC_DEFAULT_QUEST_WIDTH = 340;

    @Shadow
    private Quest quest;

    @Shadow
    private BlankPanel panelText;

    @Unique
    private FtbQuestsDocumentWidget mcmc$activeWidget;

    @Redirect(
            method = "addWidgets()V",
            at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbquests/quest/Quest;getMinWidth()I")
    )
    private int mcmc$adaptQuestPanelWidth(Quest targetQuest) {
        int original = targetQuest.getMinWidth();
        Optional<FtbQuestsHeaderParser.ParsedHeader> headerOpt = FtbQuestsHeaderParser.parse(targetQuest.getRawDescription());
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

    @Inject(method = "addDescriptionText(ZLnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void mcmc$injectDocumentDescription(boolean canEdit, Component subtitle, CallbackInfo ci) {
        this.mcmc$activeWidget = null;
        if (this.quest == null || this.panelText == null) {
            return;
        }
        Optional<FtbQuestsHeaderParser.ParsedHeader> headerOpt = FtbQuestsHeaderParser.parse(this.quest.getRawDescription());
        if (headerOpt.isEmpty()) {
            return;
        }

        try {
            FtbQuestsDocumentWidget widget = new FtbQuestsDocumentWidget(this.panelText, headerOpt.get());
            if (!TextUtils.isComponentEmpty(subtitle)) {
                this.panelText.add(new VerticalSpaceWidget(this.panelText, 7));
            }
            this.panelText.add(widget);
            this.mcmc$activeWidget = widget;
            ci.cancel();
        } catch (Throwable t) {
            this.mcmc$activeWidget = null;
            McmcMod.LOGGER.error(
                    "Failed to build MCMC FTB Quests widget for quest {}; falling back to native description.",
                    this.quest.getCodeString(),
                    t
            );
        }
    }

    @Inject(
            method = "draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/ftb/mods/ftblibrary/ui/Theme;IIII)V",
            at = @At("TAIL")
    )
    private void mcmc$renderForegroundOverlay(GuiGraphics graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
        if (this.mcmc$activeWidget != null && this.mcmc$activeWidget.shouldDraw()) {
            this.mcmc$activeWidget.renderOverlay(graphics);
        }
    }
}
