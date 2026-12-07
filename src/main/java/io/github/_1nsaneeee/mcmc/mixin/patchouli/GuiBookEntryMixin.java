package io.github._1nsaneeee.mcmc.mixin.patchouli;

import io.github._1nsaneeee.mcmc.integration.patchouli.PatchouliPageTakeover;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.BookPage;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookEntry;
import vazkii.patchouli.common.book.Book;

/**
 * Conditional Mixin into Patchouli's GuiBookEntry.
 * Only loaded when "patchouli" is installed (enforced by McmcMixinPlugin).
 * Takes over rendering, clicks, keys, and foreground hover overlays for opt-in Markup pages only.
 */
@Mixin(value = GuiBookEntry.class, remap = false)
public abstract class GuiBookEntryMixin {
    @Shadow
    private BookPage leftPage;

    @Shadow
    private BookPage rightPage;

    @Inject(method = "drawPage", at = @At("HEAD"), cancellable = true, require = 0)
    private void mcmc$onDrawPage(
            GuiGraphics graphics,
            BookPage page,
            int mouseX,
            int mouseY,
            float pticks,
            CallbackInfo ci
    ) {
        GuiBookEntry self = (GuiBookEntry) (Object) this;
        if (PatchouliPageTakeover.onDrawPage(self, this.leftPage, this.rightPage, page, graphics, mouseX, mouseY)) {
            ci.cancel();
        }
    }

    @Redirect(
            method = "drawForegroundElements",
            at = @At(
                    value = "INVOKE",
                    target = "Lvazkii/patchouli/client/book/gui/GuiBookEntry;drawPageFiller(Lnet/minecraft/client/gui/GuiGraphics;Lvazkii/patchouli/common/book/Book;)V"
            ),
            require = 0
    )
    private void mcmc$skipFillerWhenSpanningBoth(GuiGraphics graphics, Book book) {
        GuiBookEntry self = (GuiBookEntry) (Object) this;
        if (!PatchouliPageTakeover.isLeftSpanningBoth(self, this.leftPage)) {
            GuiBook.drawPageFiller(graphics, book);
        }
    }

    @Inject(method = "drawForegroundElements", at = @At("TAIL"), require = 0)
    private void mcmc$drawHoveredOverlay(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float pticks,
            CallbackInfo ci
    ) {
        GuiBookEntry self = (GuiBookEntry) (Object) this;
        PatchouliPageTakeover.onDrawForegroundOverlay(self, graphics, mouseX, mouseY);
    }

    @Inject(method = "mouseClickedScaled", at = @At("HEAD"), cancellable = true, require = 0)
    private void mcmc$onMouseClickedScaled(
            double mouseX,
            double mouseY,
            int mouseButton,
            CallbackInfoReturnable<Boolean> cir
    ) {
        GuiBookEntry self = (GuiBookEntry) (Object) this;
        if (PatchouliPageTakeover.onMouseClicked(self, mouseX, mouseY, mouseButton)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, require = 0)
    private void mcmc$onKeyPressed(
            int keyCode,
            int scanCode,
            int modifiers,
            CallbackInfoReturnable<Boolean> cir
    ) {
        GuiBookEntry self = (GuiBookEntry) (Object) this;
        if (PatchouliPageTakeover.onKeyPressed(self, keyCode, scanCode, modifiers)) {
            cir.setReturnValue(true);
        }
    }
}
