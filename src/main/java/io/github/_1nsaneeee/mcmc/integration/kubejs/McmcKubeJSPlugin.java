package io.github._1nsaneeee.mcmc.integration.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptManager;

/**
 * Optional KubeJS 2101 (MC 1.21.1) plugin discovered via {@code kubejs.plugins.txt}.
 *
 * <p>Lifecycle:
 * <ul>
 *   <li>{@link #beforeScriptsLoaded(ScriptManager)} fires once per script-type reload; when
 *       {@code manager.scriptType.isClient()} is true, we clear only KJS-owned client registrations
 *       before client scripts execute.</li>
 *   <li>{@link #registerBindings(BindingRegistry)} is purely side-effect-free (KubeJS may invoke it
 *       per-script or when building auxiliary contexts), so it never clears existing registrations.</li>
 *   <li>Server/startup scripts receive {@link McmcKubeJSBindings#COMMON} (ItemStack tagging only)
 *       and never touch client-side registrations.</li>
 * </ul>
 */
public final class McmcKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void beforeScriptsLoaded(ScriptManager manager) {
        if (manager != null && manager.scriptType.isClient()) {
            McmcKubeJSBindings.INSTANCE.clearOwnedRegistrations();
        }
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (bindings.type().isClient()) {
            bindings.add("Mcmc", McmcKubeJSBindings.INSTANCE);
        } else {
            bindings.add("Mcmc", McmcKubeJSBindings.COMMON);
        }
    }
}
