[← QuickStart](mcmc:quickstart) · [Component gallery](mcmc:components)

# MCMC KubeJS API

Minecraft 1.21.1 · KubeJS `2101.7.2-build.314`. With KubeJS installed, MCMC provides the global `Mcmc`.

- [Item Tooltips and Instance Markers](mcmc:kubejs/tooltips) · Bind cards by item, tag, instance, or condition.
- [Documents, Styles, and Variables](mcmc:kubejs/resources) · Register themes, templates, icons, presets, and globals.
- [Links, Hosts, and Diagnostics](mcmc:kubejs/interaction) · Handle clicks, open screens, bind quests or pages, and inspect state.

## First Script: Click to Open a Recipe

<Callout type="info">
**What you should see:** Open the Furnace Guide and click “View recipe.” A second page opens with the vanilla recipe, and the client script log records `recipe`.
</Callout>

Save this script as `kubejs/client_scripts/mcmc_hello.js`:

```js
Mcmc.registerDocument('kjs:hello', [
  '# Furnace Guide',
  '',
  '[View recipe](mcmc_demo:recipe)'
].join('\n'))

Mcmc.registerDocument('kjs:hello_recipe', [
  '# Furnace Recipe',
  '',
  '<Recipe id="minecraft:furnace" />',
  '',
  '[Back to the guide](kjs:hello)'
].join('\n'))

Mcmc.onDocLink('kjs:hello', 'mcmc_demo:', action => {
  console.info('[MCMC demo] ' + action)
  if (action === 'recipe') Mcmc.open('kjs:hello_recipe')
})
```

Return to the world, press **F3+T**, and run:

```mcfunction
/mcmc open kjs:hello
```

If the page is missing, run `/mcmc list kjs:`. Check the client script directory and log if `kjs:hello` is absent. If the document loads but renders incorrectly, run `/mcmc check kjs:hello` for diagnostics.

## Script Sides and Reloads

- **`kubejs/client_scripts/`**: The full `Mcmc` API is available. Before a client script reload, MCMC removes entries registered through the KubeJS registration API. The scripts add them again when they run. `clearAll()` explicitly removes these registrations across all KubeJS client scripts.
- **`kubejs/server_scripts/` and `kubejs/startup_scripts/`**: Only `tagInstance`, `untagInstance`, `attachDocument`, and `detachDocument` are available. Reloading server scripts does not clear client registrations.
- **Undo handles:** `register*`, `bind*`, `onLink`, `onDocLink`, `setGlobal`, and `addItemVariables` return a `Runnable`; call `handle.run()` to undo the registration. An older handle cannot remove a newer replacement, and calling it twice has no additional effect. To remove by key, use the corresponding `unbind*`, `unregister*`, or `removeGlobal`.
