<Row gap="10">
<Image src="mcmc:textures/gui/mcmc_icon.png" width="44" height="44" />
<Column gap="2">
# MCMC QuickStart

Write a guide, then add an item tooltip card.

Click **Theme** at the bottom and select `mcmc:dark_host` for the bundled reading font.

[Component gallery](mcmc:components) · [Quest and book bindings](mcmc:hosts) · [KubeJS API](mcmc:kubejs)
</Column>
</Row>

## 1. Open Your First Document

<Box bg="callout.info.bg" border="table.border" pad="6">
## Your First Furnace

<Item id="minecraft:furnace" slot="true" tooltip="item" /> Hover to inspect the item.
</Box>

Save as `config/mcmc/documents/hello.md` (UTF-8):

```markdown
# Your First Furnace

<Item id="minecraft:furnace" slot="true" tooltip="item" /> Hover to inspect the item.
```

Press **F3+T** in-game, then run:

```mcfunction
/mcmc open local:hello
```

`local:` means local config. Use the path relative to `documents/`, without `.md`.

## 2. Add a Furnace Tooltip Card

<Box bg="callout.info.bg" border="table.border" pad="6">
<Icon name="heat" color="heat" /> **Smelting tip** · Add an ingredient and fuel.
</Box>

Save as `config/mcmc/documents/furnace_tip.md`:

```markdown
<Icon name="heat" color="heat" /> **Smelting tip** · Add an ingredient and fuel.
```

Save as `config/mcmc/bindings/tooltips.json`. If it exists, merge the entry into `items`:

```json
{
  "items": {
    "minecraft:furnace": { "resource": "local:furnace_tip", "mode": "append" }
  }
}
```

Press **F3+T** and hover over a furnace in your inventory. The smelting tip should appear below the vanilla name.

## Where to Go Next

- [Component gallery](mcmc:components): try a preview and copy its source.
- [Host bindings](mcmc:hosts): put the guide in a quest or book.
- [KubeJS](mcmc:kubejs): bind specific items, variables, and click actions.

## Troubleshooting

| Symptom | What to Check |
| --- | --- |
| `local:hello` is missing | Run `/mcmc list local:` to see the actual ID. Check the active instance and the `.md` extension, then press F3+T. |
| The page reports a diagnostic | Use `/mcmc check local:hello` for its code and position. Check item context such as `item.*` in a tooltip instead. |
| The inventory tooltip has no card | Hold the item and run `/mcmc tooltip`. Check the binding key, document ID, and `requireShift` setting. |

Hold an item and run `/mcmc tooltip draft <name>` to create a draft and print a binding. The command leaves existing files alone and does not enable the binding.
