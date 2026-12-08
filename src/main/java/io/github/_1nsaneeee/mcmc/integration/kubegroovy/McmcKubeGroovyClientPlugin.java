package io.github._1nsaneeee.mcmc.integration.kubegroovy;

import dev.uncandango.kubegroovy.plugin.ClassFilter;
import dev.uncandango.kubegroovy.plugin.KubeGroovyPlugin;
import dev.uncandango.kubegroovy.script.BindingRegistry;
import dev.uncandango.kubegroovy.script.ScriptManager;
import io.github._1nsaneeee.mcmc.integration.script.McmcScriptBindings;

/**
 * Discovered only on physical clients; supplies the client script binding and owns its registrations.
 */
public final class McmcKubeGroovyClientPlugin implements KubeGroovyPlugin {
    private final McmcScriptBindings clientBindings = new McmcScriptBindings();

    @Override
    public void registerClasses(ClassFilter filter) {
        filter.deny(McmcKubeGroovyClientPlugin.class);
        filter.allow(McmcScriptBindings.class);
        // The policy is shared by script types; scripts only get a client facade through the binding.
        filter.denyConstructor(McmcScriptBindings.class);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (bindings.type().isClient()) {
            bindings.add("Mcmc", clientBindings);
        }
    }

    @Override
    public void beforeScriptsLoaded(ScriptManager manager) {
        if (manager.scriptType.isClient()) {
            clientBindings.clearAll();
        }
    }
}
