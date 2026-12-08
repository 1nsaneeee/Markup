package io.github._1nsaneeee.mcmc.mixin.ftbquests;

import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = BaseScreen.class, remap = false)
public interface BaseScreenAccessor {
    @Invoker("getDoubleClickTarget")
    Panel mcmc$getTopInputPanel();
}
