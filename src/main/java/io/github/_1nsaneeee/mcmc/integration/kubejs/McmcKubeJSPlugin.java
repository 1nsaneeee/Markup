package io.github._1nsaneeee.mcmc.integration.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;

/**
 * Optional KubeJS 2101 (MC 1.21.1) plugin discovered via {@code kubejs.plugins.txt}.
 *
 * <p>Lifecycle:
 * <ul>
 *   <li>Client script reload invokes {@link #registerBindings} with {@code type().isClient() == true},
 *       which clears only KJS-owned client registrations before re-running client scripts.</li>
 *   <li>Server/startup script reloads receive {@link McmcKubeJSBindings#COMMON} (ItemStack tagging only)
 *       and never clear client-side registrations.</li>
 * </ul>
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
}
