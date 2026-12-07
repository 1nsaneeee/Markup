[← KubeJS API](markup:kubejs) · [Queries and Diagnostics](markup:kubejs/interaction)

# Item Tooltips and Instance Markers

## Match an Instance: Add a Card to Marked Swords

Save this as `kubejs/client_scripts/markup_frost_blade.js`:

```js
Mcmc.registerDocument('kjs:frost_blade', [
  '<Item self="true" /> **Frost Blade**',
  '',
  '<Stat icon="star" value="{{ custom.tier }}" />'
].join('\n'))

Mcmc.addItemVariables(stack => ({
  'custom.tier': stack.isEnchanted() ? 'Awakened' : 'Dormant'
}))

Mcmc.bindInstance('frost_blade', {
  resource: 'kjs:frost_blade',
  mode: 'append',
  requireShift: true
})
```

Press **F3+T**. In a world where you have `/give` permission, run the command below, hover over the resulting sword, and hold **Shift**. Regular diamond swords are unaffected by this rule.

```mcfunction
/give @s minecraft:diamond_sword[minecraft:custom_data={mcmc_id:"frost_blade"}]
```

## Try Another Match

Keep `registerDocument` and `addItemVariables` from the first example. Replace just `bindInstance(...)` with one of the following calls, then press **F3+T** and hover to check the result.

**Exact item ID:** Try an ordinary diamond sword. It matches even without `mcmc_id`.

```js
Mcmc.bindItem('minecraft:diamond_sword', 'kjs:frost_blade')
```

**Item tag:** Compare an iron sword and an iron axe. Only the sword matches this rule.

```js
Mcmc.bindTag('#minecraft:swords', 'kjs:frost_blade')
```

**Dynamic condition:** Hover over an enchanted item to see the appended card. Unenchanted items do not match.

```js
Mcmc.bindWhen(stack => stack.isEnchanted(), { resource: 'kjs:frost_blade', mode: 'append' })
```

## Options and Priority

- **Arguments:** `bindItem`, `bindTag`, and `bindInstance` accept `(key, docId)`, `(key, docId, mode, width)`, or `(key, options)`. `bindWhen` accepts `(predicate, options)` or `(predicate, docId, mode, width)`.
- **Options:** `resource` (aliases: `document`, `doc`), `mode`, `theme` (default: `markup:dark_host`), `width` (default: `216`, clamped to `120`–`360`), `requireShift` (default: `false`, alias: `shift`), and `shiftHint`.
- **Modes:** `append` adds the card after the vanilla tooltip, `replace` replaces the whole tooltip, and `replace_attributes` replaces the vanilla attribute section. `bindTag` defaults to `replace_attributes`; the other three bindings default to `replace`. JSON bindings default to `append`.
- **Priority:** Document attached to the stack → first matching `bindWhen` rule → instance ID → exact item ID → item tag. Within a tier, runtime rules win over JSON rules.
- **Removal:** Call `unbindItem(itemId)`, `unbindTag(tagId)`, or `unbindInstance(instanceId)`. To remove a `bindWhen` rule, use its undo handle.

## Mark an Item Before Giving It to a Player

These methods mutate the given `ItemStack` and return the same object. `tagInstance` writes `custom_data.mcmc_id` for `bindInstance` or a JSON key such as `id:frost_blade`; several stacks may share the same marker. `attachDocument` writes a document ID and tooltip settings directly. The client still needs to load that document.

```js
// stack is the ItemStack you are about to give to the player
Mcmc.tagInstance(stack, 'frost_blade')
// Or attach a document without an extra binding:
// Mcmc.attachDocument(stack, { resource: 'kjs:frost_blade', mode: 'append' })
```

Use `untagInstance(stack)` or `detachDocument(stack)` to undo these changes. `detachDocument` leaves `mcmc_id` intact. `attachDocument` also accepts `(stack, docId, mode, width)`.
