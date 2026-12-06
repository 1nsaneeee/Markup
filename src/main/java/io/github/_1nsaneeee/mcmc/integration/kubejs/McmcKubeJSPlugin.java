package io.github._1nsaneeee.mcmc.integration.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;

/**
 * Optional KubeJS 2101 (MC 1.21.1) plugin discovered via META-INF/services.
 * Safe when KubeJS is not installed (ServiceLoader is only queried by KubeJS itself).
 */
public final class McmcKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void registerBindings(BindingRegistry bindings) {
        bindings.add("Mcmc", McmcKubeJSBindings.INSTANCE);
    }

    @Override
    public void clearCaches() {
        McmcKubeJSBindings.INSTANCE.clearAll();
    }
}
