package io.github._1nsaneeee.mcmc.integration.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;

/**
 * Optional KubeJS 2101 (MC 1.21.1) plugin discovered via {@code kubejs.plugins.txt}.
 * Exposes full client UI/document bindings only to client scripts and ItemStack tagging helpers
 * to server/startup scripts. On script reload, only KubeJS-owned registrations are cleared.
 */
public final class McmcKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (bindings.type().isClient()) {
            McmcKubeJSBindings.INSTANCE.clearOwnedRegistrations();
            bindings.add("Mcmc", McmcKubeJSBindings.INSTANCE);
        } else {
            bindings.add("Mcmc", McmcKubeJSBindings.COMMON);
        }
    }

    @Override
    public void clearCaches() {
        McmcKubeJSBindings.INSTANCE.clearOwnedRegistrations();
    }
}
