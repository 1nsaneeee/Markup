package io.github._1nsaneeee.mcmc.mixin.ftbquests;

import dev.ftb.mods.ftblibrary.ui.BlankPanel;
import dev.ftb.mods.ftblibrary.ui.VerticalSpaceWidget;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.util.TextUtils;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.integration.ftbquests.FtbQuestsProbeWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Optional FTB Quests host adapter mixin (only applied when ftbquests is loaded via McmcMixinPlugin).
 * Intercepts ViewQuestPanel.addDescriptionText only when quest raw description opts in with "#!mcmc".
 * Any failure falls back safely to FTB Quests' native description rendering.
 */
@Mixin(value = ViewQuestPanel.class, remap = false)
public abstract class ViewQuestPanelMixin {
    @Shadow
    private Quest quest;

    @Shadow
    private BlankPanel panelText;

    @Inject(method = "addDescriptionText(ZLnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void mcmc$injectDocumentDescription(boolean canEdit, Component subtitle, CallbackInfo ci) {
        if (this.quest == null || this.panelText == null) {
            return;
        }
        List<String> rawDescription = this.quest.getRawDescription();
        if (rawDescription == null || rawDescription.isEmpty()) {
            return;
        }
        String firstLine = rawDescription.getFirst();
        if (firstLine == null || !firstLine.trim().startsWith("#!mcmc")) {
            return;
        }

        try {
            FtbQuestsProbeWidget widget = new FtbQuestsProbeWidget(this.panelText, rawDescription);
            if (!TextUtils.isComponentEmpty(subtitle)) {
                this.panelText.add(new VerticalSpaceWidget(this.panelText, 7));
            }
            this.panelText.add(widget);
            ci.cancel();
        } catch (Throwable t) {
            McmcMod.LOGGER.error(
                    "Failed to build MCMC FTB Quests widget for quest {}; falling back to native description.",
                    this.quest.getCodeString(),
                    t
            );
        }
    }
}
