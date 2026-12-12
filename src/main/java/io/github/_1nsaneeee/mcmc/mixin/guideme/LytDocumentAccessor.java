package io.github._1nsaneeee.mcmc.mixin.guideme;

import guideme.document.block.LytDocument;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = LytDocument.class, remap = false)
public interface LytDocumentAccessor {
    @Invoker("invalidateLayout")
    void markup$invalidateLayout();
}
