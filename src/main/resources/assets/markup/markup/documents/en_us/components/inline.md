[← Component gallery](markup:components) · [Cards and Layout](markup:components/layout)

# Inline, Media, and Interaction

## Inline Components

### `<Span>` Inline Color & Badges
Styles inline text with `color`, `bg` (pill background), or `underline`.

```xml
<Span bg="#3A2610" color="#FFB84D"> ✦ Legendary </Span> <Span color="#6BC5FF" underline="true">Highlighted</Span> <Span color="text.muted">Muted note</Span>
```

<Span bg="#3A2610" color="#FFB84D"> ✦ Legendary </Span> <Span color="#6BC5FF" underline="true">Highlighted</Span> <Span color="text.muted">Muted note</Span>

### `<Icon>` Icons
Inline icons (default `size="9"`) supporting three sources:
- `name="..."`: 12 built-in 9×9 tintable sprites (`energy` `heat` `danger` `material` `fluid` `stress` `time` `tip` `info` `heart` `check` `star`) plus custom JSON/KJS sprites, tinted via `color`;
- `src="item:<item_id>"`: renders any item scaled down as an icon;
- `src="<ns>:<texture_path>"`: renders a resource-pack texture.

```xml
<Icon name="star" color="#FFB84D" /> <Icon name="energy" color="energy" /> <Icon src="item:minecraft:blaze_powder" size="9" />
```

<Icon name="star" color="#FFB84D" /> <Icon name="energy" color="energy" /> <Icon src="item:minecraft:blaze_powder" size="9" />

### `<Stat>` Formatted Metrics
Inline numeric metric with optional icon, color, unit, and formatting. Attributes: `icon`, `color`, `bold`, `value` (or tag body), `unit`, `format` (`plain` / `number` / `integer` / `percent`).

```xml
<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" /> <Stat icon="energy" color="#FFD166" value="0.35" format="percent" /> <Stat icon="time" color="#6BC5FF" value="1.6" unit="s" />
```

<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" /> <Stat icon="energy" color="#FFD166" value="0.35" format="percent" /> <Stat icon="time" color="#6BC5FF" value="1.6" unit="s" />

### `<Item>` Item Sprites
Renders real Minecraft items. Attributes: `id`, `count`, `slot="true"` (slot frame), `scale`, `components` (item data components such as damage and enchantments), `tooltip="item"` (hover for item tooltip and JEI `R`/`U`).
- In item tooltip documents, `<Item self="true" />` automatically renders **whichever item the cursor is hovering** (with glint and durability) without hardcoding an `id`.

```xml
<Item id="minecraft:blast_furnace" slot="true" scale="1.2" tooltip="item" /> <Item id="minecraft:diamond_sword" components='[damage=420,enchantments={levels:{"minecraft:sharpness":5}}]' slot="true" tooltip="item" />
```

<Item id="minecraft:blast_furnace" slot="true" scale="1.2" tooltip="item" /> <Item id="minecraft:diamond_sword" components='[damage=420,enchantments={levels:{"minecraft:sharpness":5}}]' slot="true" tooltip="item" />

### `<Tooltip>` and `<Link>` · Compare Hover and Click

Hover over the first two examples to compare a vanilla item tooltip and a rich popover. Click the last example to open QuickStart; press **Backspace** or **Mouse Back** to return.

<Tooltip item="minecraft:enchanted_golden_apple"><Span underline="true">Item tooltip</Span></Tooltip>

<Tooltip>
<Trigger><Span underline="true">Machine stats</Span></Trigger>
<Content>
<Stat icon="energy" value="24000" unit="FE/t" />
</Content>
</Tooltip>

<Link to="markup:quickstart">Open QuickStart</Link>

```xml
<Tooltip item="minecraft:enchanted_golden_apple"><Span underline="true">Item tooltip</Span></Tooltip>

<Tooltip>
<Trigger><Span underline="true">Machine stats</Span></Trigger>
<Content>
<Stat icon="energy" value="24000" unit="FE/t" />
</Content>
</Tooltip>

<Link to="markup:quickstart">Open QuickStart</Link>
```

`<Tooltip>` also supports the `text` and `recipe` shorthands; Markdown `[Label](docId)` also creates a document link. Inventory tooltips are hover-only, so put interactive links on clickable document pages.

---

## Images and Recipes

### `<Image>` Images (also supports `![Alt](src)`)
- `markup:textures/gui/markup_icon.png`: resource-pack texture (always enabled);
- `local:xxx.png`: `.png`/`.jpg`/`.jpeg` under `config/markup/images/` (`..` blocked);
- `https://...`: opt-in via `allowRemoteImages` + `allowedImageHosts` in `config/markup/client.json`.
- **Sizing**: omitting `height` preserves natural aspect ratio; oversized widths clamp to container width.

```xml
<Image src="markup:textures/gui/markup_icon.png" width="32" />
```

<Image src="markup:textures/gui/markup_icon.png" width="32" />

### `<Recipe>` Native Recipes
Embed a recipe by its **recipe ID**, then hover over its slots to inspect the items. JEI can display additional recipe types, such as machine recipes. Without JEI, previews require the server to sync the recipe through NeoForge. Use `<Fallback>` when a recipe may be unavailable.

```xml
<Recipe id="minecraft:furnace" scale="1.0" />
```

<Recipe id="minecraft:furnace" scale="1.0" />
