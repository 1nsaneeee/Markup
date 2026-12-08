package io.github._1nsaneeee.mcmc.mixin.guideme;

import guideme.internal.screen.GuideScreen;
import guideme.render.RenderContext;
import io.github._1nsaneeee.mcmc.integration.guideme.GuideMePageTakeover;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures scaled mouse coordinates at the start of GuideScreen.scaledRender
 * so GuideMePageTakeover has exact cursor coordinates during DocumentScreen.renderDocument.
 */
@Mixin(value = GuideScreen.class, remap = false)
public abstract class GuideScreenMixin {
    @Inject(method = "scaledExtractRenderState", at = @At("HEAD"), require = 0)
    private void mcmc$captureScaledMouse(
            GuiGraphicsExtractor graphics,
            RenderContext context,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo ci
    ) {
        GuideMePageTakeover.onScaledRenderStart((GuideScreen) (Object) this, mouseX, mouseY);
    }
}
