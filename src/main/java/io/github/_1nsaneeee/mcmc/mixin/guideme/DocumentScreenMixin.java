package io.github._1nsaneeee.mcmc.mixin.guideme;

import guideme.document.block.LytDocument;
import guideme.internal.screen.DocumentScreen;
import guideme.render.RenderContext;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.integration.guideme.GuideMePageTakeover;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Conditional Mixin into GuideME's DocumentScreen.
 * Only loaded when "guideme" is installed (enforced by McmcMixinPlugin).
 * Handles whole-page bindings takeover and foreground hover overlays for embedded <McmcDoc> blocks.
 */
@Mixin(value = DocumentScreen.class, remap = false)
public abstract class DocumentScreenMixin {
    @Shadow
    protected abstract LytDocument getDocument();

    @Shadow
    protected abstract void updateDocumentLayout();

    @Inject(method = "renderDocument", at = @At("HEAD"), cancellable = true, require = 0)
    private void mcmc$onRenderDocument(RenderContext context, CallbackInfo ci) {
        DocumentScreen self = (DocumentScreen) (Object) this;
        if (GuideMePageTakeover.onRenderDocument(self, context)) {
            ci.cancel();
        } else if (McmcClientConfig.active().livePreview() && GuideMePageTakeover.refreshEmbedded(getDocument())) {
            // GuideME caches the document by width independently of the screen's scrollbar layout.
            ((LytDocumentAccessor) getDocument()).markup$invalidateLayout();
            updateDocumentLayout();
        }
    }

    @Inject(method = "renderDocumentTooltip", at = @At("TAIL"), require = 0)
    private void mcmc$onRenderDocumentTooltip(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo ci
    ) {
        DocumentScreen self = (DocumentScreen) (Object) this;
        GuideMePageTakeover.onRenderDocumentTooltip(self, this.getDocument(), graphics, mouseX, mouseY);
    }

    @Inject(method = "scaledMouseClicked", at = @At("HEAD"), cancellable = true, require = 0)
    private void mcmc$onScaledMouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        DocumentScreen self = (DocumentScreen) (Object) this;
        if (GuideMePageTakeover.onScaledMouseClicked(self, event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "scaledMouseScrolled", at = @At("HEAD"), cancellable = true, require = 0)
    private void mcmc$onScaledMouseScrolled(
            double x,
            double y,
            double deltaX,
            double deltaY,
            CallbackInfoReturnable<Boolean> cir
    ) {
        DocumentScreen self = (DocumentScreen) (Object) this;
        if (GuideMePageTakeover.onScaledMouseScrolled(self, x, y, deltaY)) {
            cir.setReturnValue(true);
        }
    }
}
