package io.github._1nsaneeee.mcmc.mixin.guideme;

import guideme.compiler.PageCompiler;
import guideme.compiler.TagCompiler;
import io.github._1nsaneeee.mcmc.integration.guideme.McmcDocTagCompiler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Registers <McmcDoc> / <McmcDocument> tag compiler globally into every GuideME PageCompiler
 * so any GuideME book can embed Markup documents without per-guide boilerplate.
 */
@Mixin(value = PageCompiler.class, remap = false)
public abstract class PageCompilerMixin {
    @Shadow
    @Final
    private Map<String, TagCompiler> tagCompilers;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void mcmc$registerMcmcDocTag(CallbackInfo ci) {
        for (String tag : McmcDocTagCompiler.INSTANCE.getTagNames()) {
            this.tagCompilers.putIfAbsent(tag, McmcDocTagCompiler.INSTANCE);
        }
    }
}
