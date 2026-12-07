package io.github._1nsaneeee.mcmc.mixin.patchouli;

import io.github._1nsaneeee.mcmc.integration.patchouli.PatchouliPageTakeover;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookEntry;

/**
 * Conditional Mixin into Patchouli's GuiBook to allow in-page scrolling on Markup takeover pages
 * before falling back to Patchouli's native wheel-to-turn-page behavior.
 */
@Mixin(value = GuiBook.class, remap = false)
public abstract class GuiBookMixin {
    @Shadow
    private float scaleFactor;

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true, require = 0)
    private void mcmc$onMouseScrolled(
            double mouseX,
            double mouseY,
            double scrollX,
            double scrollY,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if ((Object) this instanceof GuiBookEntry entry) {
            float scale = this.scaleFactor > 0.0f ? this.scaleFactor : 1.0f;
            if (PatchouliPageTakeover.onMouseScrolled(entry, mouseX / scale, mouseY / scale, scrollY)) {
                cir.setReturnValue(true);
            }
        }
    }
}
