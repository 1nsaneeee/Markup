[← Component gallery](markup:components) · [Register resources with KubeJS](markup:kubejs/resources)

# Themes, Variables, and Reuse

These previews use bundled resources. Copy the files into `config/markup/` and press **F3+T**; refer to a copied theme or template by its `local:` ID, such as `local:example_card`. Icons are still looked up by name, and globals come from the document's namespace.

## Custom Pixel Icon (`config/markup/icons/example_mana.json`)
This example is 9×9. A glyph can have up to 16 rows and 16 characters per row. `.` is transparent, `#` uses the tint, and `+` adds a highlight. You can also register it with `Mcmc.registerIcon(name, rows)`.

```json
{
  "name": "example_mana",
  "rows": [
    "....#....", "...###...", "..##+##..",
    ".##++###.", ".##+####.", ".#######.",
    "..#####..", "...###...", "........."
  ]
}
```

## Custom Tag Preset (`config/markup/tokens/example_mana.json`)
Map a custom tag to a base component with default attributes. The tag accepts a body because `<Stat>` does, and a call-site `unit` overrides the default.

<Icon name="example_mana" color="#6BC5FF" /> <ExampleMana>45</ExampleMana> · <ExampleMana unit="pts">12</ExampleMana>

```json
{
  "tag": "ExampleMana",
  "base": "Stat",
  "defaults": { "icon": "example_mana", "color": "#6BC5FF", "bold": "true", "unit": "MP" }
}
```

Usage:

```xml
<Icon name="example_mana" color="#6BC5FF" /> <ExampleMana>45</ExampleMana> · <ExampleMana unit="pts">12</ExampleMana>
```

## Custom Theme (`config/markup/themes/example_amber.json`)
Inherit `markup:dark_host` or `markup:vanilla` via `extends` and override colors and spacing. Switch to `markup:example_amber` with the **Theme** button at the bottom and watch the callout accent change.

<Callout type="info">
**Theme preview** · The callout's colors follow the active theme.
</Callout>

```json
{
  "extends": "markup:dark_host",
  "colors": {
    "heading": "#FFB84D",
    "link": "#FFD166",
    "callout.info.accent": "#FFB84D",
    "callout.tip.accent": "#6BC5FF"
  },
  "spacing": { "paragraph": 4, "section": 8 }
}
```

## Globals and `<When>` Conditionals (`config/markup/data/globals.json`)
Variables come from globals (`pack.*`), the item context (`item.*`), template parameters (`param.*`), or KubeJS (`custom.*`). `has` checks whether a value is truthy; use `var` with `gt` or `lt` for numbers or `eq` for a text match. The JSON below feeds `local:` documents when copied to `config/markup/`; this page uses the bundled equivalent.

```json
{
  "example": { "power": 24000, "tier": "T3 Example Core" }
}
```

<When var="pack.example.power" gt="10000">
<Callout type="info">
**{{ pack.example.tier }}** · Output: {{ pack.example.power }} FE/t
</Callout>
</When>

```xml
<When var="pack.example.power" gt="10000">
<Callout type="info">
**{{ pack.example.tier }}** · Output: {{ pack.example.power }} FE/t
</Callout>
</When>
```

## Parameterized Templates (`config/markup/templates/example_card.md` + `<Include>`)
Declare parameters with `<Template params="title:text, desc:text">` and read them in the template with `{{ param.title }}`. The two cards below share a template and differ only in their arguments.

<Include src="markup:example_card" title="Furnace · Idle" desc="Waiting for ingredients." />

<Include src="markup:example_card" title="Furnace · Working" desc="Smelting iron ore." />

```markdown
<Template params="title:text, desc:text">
<Box bg="callout.info.bg" accent="callout.info.accent" border="table.border" pad="5">
**{{ param.title }}**
<Span color="text.muted">{{ param.desc }}</Span>
</Box>
</Template>
```

Pass arguments from a document with `<Include>`. Parameters support `text`, `int`, `number`, and `bool`. Use `default-parameterName` for a default or a `<Fallback>` inside `<Include>` to handle an unavailable template.

```xml
<Include src="markup:example_card" title="Furnace · Idle" desc="Waiting for ingredients." />

<Include src="markup:example_card" title="Furnace · Working" desc="Smelting iron ore." />
```

## Slots and classes

`markup:example_panel` has a named slot and a default body. Place `Fill` directly inside `Include`. An omitted slot can use `<Slot>Default text</Slot>`. Supplied Markdown keeps the caller’s namespace and parameters. `Fallback` handles failed includes.

`class` accepts space-separated preset names for the same base component. Later names override earlier ones. Explicit attributes win.

```xml
<Template>
<Box bg="callout.info.bg" accent="callout.info.accent" pad="5">
<Slot name="heading" />
<Slot />
</Box>
</Template>
```

<Include src="markup:example_panel">
  <Fill name="heading">**Mana**</Fill>
  <Stat class="markup:ExampleMana" value="24" unit="MP" />
</Include>

```xml
<Include src="markup:example_panel">
  <Fill name="heading">**Mana**</Fill>
  <Stat class="markup:ExampleMana" value="24" unit="MP" />
</Include>
```

## Generate content from data

The built-in array `pack.example.costs` contains `[12, 24, 48]`. Use `cost.value` for scalars, `cost.field` for object fields and `cost.index` for the zero-based index. In item context `source="item.modifiers"` exposes `name`, `amount`, `attributeId`, `slot` and `operation`. Each loop accepts up to 64 rows and each document allows 256 iterations. Use `Fallback` for an empty collection.

<ForEach source="pack.example.costs" as="cost">
  <When var="cost.value" gt="20">
    **{{ cost.value }} MP**
    <Else>{{ cost.value }} MP</Else>
  </When>
</ForEach>

```xml
<ForEach source="pack.example.costs" as="cost">
  <When var="cost.value" gt="20">
    **{{ cost.value }} MP**
    <Else>{{ cost.value }} MP</Else>
  </When>
</ForEach>
```

## Shipping Documents

Put `hello.md` in a resource pack under `assets/my_pack/markup/documents/` to get `my_pack:hello`. Document and template lookup tries the active language, then `en_us/`, then the path without a language folder. A runtime resource with the same ID takes precedence.

---

[← Component gallery](markup:components)
