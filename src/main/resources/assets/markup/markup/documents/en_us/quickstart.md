<Row gap="10">
<Image src="markup:textures/gui/markup_icon.png" width="44" height="44" />
<Column gap="2">
# Markup QuickStart

Write a guide, then add an item tooltip card.

Click **Theme** at the bottom and select `markup:dark_host` for the bundled reading font.

[Component gallery](markup:components) · [Quest bindings](markup:hosts) · [KubeGroovy guide](markup:kubegroovy)
</Column>
</Row>

Run `/markup browse` to search by title, ID or text. Press Enter to open a section and Esc to return. Before shipping, press F3+T and run `/markup check-all` to check documents, templates and bindings in the active language.

## 1. Open Your First Document

<Box bg="callout.info.bg" border="table.border" pad="6">
## Your First Furnace

<Item id="minecraft:furnace" slot="true" tooltip="item" /> Hover to inspect the item.
</Box>

Save as `config/markup/documents/hello.md` (UTF-8):

```markdown
# Your First Furnace

<Item id="minecraft:furnace" slot="true" tooltip="item" /> Hover to inspect the item.
```

Press **F3+T** in-game, then run:

```mcfunction
/markup open local:hello
```

`local:` means local config. Use the path relative to `documents/`, without `.md`.

Set `"livePreview": true` in `config/markup/client.json` and press **F3+T** once. Saving a local document or template updates the open quest, book, tooltip or reader. In the reader, press **F5** for a single refresh or select a notice for error details.

## 2. Add a Furnace Tooltip Card

<Box bg="callout.info.bg" border="table.border" pad="6">
<Icon name="heat" color="heat" /> **Smelting tip** · Add an ingredient and fuel.
</Box>

Save as `config/markup/documents/furnace_tip.md`:

```markdown
<Icon name="heat" color="heat" /> **Smelting tip** · Add an ingredient and fuel.
```

Save as `config/markup/bindings/tooltips.json`. If it exists, merge the entry into `items`:

```json
{
  "items": {
    "minecraft:furnace": { "resource": "local:furnace_tip", "mode": "append" }
  }
}
```

Press **F3+T** and hover over a furnace in your inventory. The smelting tip should appear below the vanilla name.

## Where to Go Next

- [Component gallery](markup:components): try a preview and copy its source.
- [Host bindings](markup:hosts): put the guide in a quest or book.
- [KubeGroovy](markup:kubegroovy): bind specific items, variables, and click actions.

## Troubleshooting

| Symptom | What to Check |
| --- | --- |
| `local:hello` is missing | Run `/markup list local:` to see the actual ID. Check the active instance and the `.md` extension, then press F3+T. |
| The page reports a diagnostic | Use `/markup check local:hello` for its code and position. Check item context such as `item.*` in a tooltip instead. |
| The inventory tooltip has no card | Hold the item and run `/markup tooltip`. Check the binding key, document ID, and `requireShift` setting. |

Hold an item and run `/markup tooltip draft <name>` to create a draft and print a binding. The command leaves existing files alone and does not enable the binding.
