[← KubeJS API](markup:kubejs) · [Declarative Themes and Templates](markup:components/reuse)

# Documents, Styles, and Variables

Save this as `kubejs/client_scripts/markup_styles.js`, then press **F3+T**. Bare document, template, and theme IDs default to `local:`. Document and template IDs can omit `.md`.

```js
Mcmc.setGlobal('kjs', 'event.rate', 2.5)
Mcmc.registerPreset('Mana', 'Stat', { icon: 'fluid', unit: 'MP' })
Mcmc.registerIcon('pack_rune', ['..#..', '.#+#.', '..#..'])
Mcmc.registerTheme('kjs:amber', {
  extends: 'markup:dark_host',
  colors: { heading: '#FFB84D' }
})
Mcmc.registerTemplate('kjs:badge', [
  '<Template params="label:text">',
  '<Span bg="#3A2610" color="#FFB84D">{{ param.label }}</Span>',
  '</Template>'
].join('\n'))
Mcmc.registerDocument('kjs:styles', [
  '# Style Example',
  '',
  '<Icon name="pack_rune" color="#FFB84D" /> <Mana>45</Mana>',
  '',
  '<Include src="kjs:badge" label="Event Active" />',
  '',
  'Drop rate: **{{ pack.event.rate }}x**'
].join('\n'))
```

Run `/markup open kjs:styles` and use **Theme** at the bottom to switch to `kjs:amber`. A `setGlobal` value is available to documents in the given namespace. Use `addItemVariables(stack => ({ ... }))` to provide variables for the current item tooltip; use `custom.*` keys for your own variables.

## API Reference

- `registerDocument(id, markdown)` / `unregisterDocument(id)`; `registerTemplate(id, markdown)` / `unregisterTemplate(id)`.
- `registerPreset(tag, base, defaults)` / `unregisterPreset(tag)`.
- `registerIcon(name, rows)` / `unregisterIcon(name)` / `listIcons()`. A glyph can have up to 16 rows and 16 characters per row.
- `registerTheme(id, spec)` or `registerThemeJson(id, json)` / `unregisterTheme(id)`. Use `listThemes()` to look up available IDs.
- `setGlobal(namespace, key, value)` / `removeGlobal(namespace, key)`.
