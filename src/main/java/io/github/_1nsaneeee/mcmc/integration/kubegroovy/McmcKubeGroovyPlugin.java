package io.github._1nsaneeee.mcmc.integration.kubegroovy;

import dev.uncandango.kubegroovy.plugin.ClassFilter;
import dev.uncandango.kubegroovy.plugin.KubeGroovyPlugin;
import dev.uncandango.kubegroovy.script.BindingRegistry;
import io.github._1nsaneeee.mcmc.integration.script.McmcItemStackBindings;

/**
 * Provides the item-stack helper on startup and server script sides.
 */
public final class McmcKubeGroovyPlugin implements KubeGroovyPlugin {
    @Override
    public void registerClasses(ClassFilter filter) {
        filter.deny(McmcKubeGroovyPlugin.class);
        filter.allow(McmcItemStackBindings.class);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (!bindings.type().isClient()) {
            bindings.add("Mcmc", McmcItemStackBindings.INSTANCE);
        }
    }
}
