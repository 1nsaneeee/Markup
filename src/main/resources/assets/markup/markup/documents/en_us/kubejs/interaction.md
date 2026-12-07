[← KubeJS API](markup:kubejs) · [Configure Quest and Book Bindings](markup:hosts)

# Links, Hosts, and Diagnostics

## Links and Opening Screens

- `onDocLink(docId, targetOrPrefix, handler)` is scoped to a document; `onLink(targetOrPrefix, handler)` is global. A pattern ending in `:` matches a prefix. Dispatch order is **document exact → document prefix → global exact → global prefix**, with the first matching rule winning within each group.
- Exact callbacks receive the full target string (`markup_demo:recipe`); prefix callbacks receive the remainder (`recipe`). Inventory tooltips are hover-only. Put action links on a clickable document page.
- `open(docId)` or `open(docId, { theme, variables })` opens a registered or loaded document. `openMarkdown(title, markdown[, theme])` opens Markdown supplied by the script.

## Host Bindings

These calls reuse `kjs:hello` from the [first KubeJS script](markup:kubejs). You can substitute an existing document ID. Install the relevant host mod and use the [host binding guide](markup:hosts) to find the actual quest or page ID:

```js
Mcmc.bindFtbQuest('7A3F1B2C9E4D8012', 'kjs:hello', 'markup:dark_host', 280)
Mcmc.bindPatchouli('my_pack:weapons/frost_blade#0', 'kjs:hello', 'markup:vanilla', false)
Mcmc.bindGuideMe('my_pack:weapons/frost_blade.md', 'kjs:hello', 'markup:dark_host')
```

All three support the short form `(hostKey, docId)`. The FTB Quests width is a preference; the last Patchouli argument enables a two-page spread when `true`. To remove a binding, pass the same `hostKey` to `unbindFtbQuest`, `unbindPatchouli`, or `unbindGuideMe`.

## Queries and Diagnostics

- `listDocuments()`, `listThemes()`, and `listIcons()` return the available IDs or names, without a filter argument.
- `check(docId)` returns `found`, `document`, and `diagnostics`. When found, it also returns `ok`, which is `true` only when the diagnostics list is empty. Each diagnostic contains `severity`, `code`, `message`, `line`, and `column`.
- `inspectTooltip(stack)` returns `bound` and `documentFound`. A match also returns `item`, `document`, `source`, `theme`, `mode`, `width`, `requireShift`, `shiftHint`, and `diagnosticsCount`. If `bound` is `true` but `documentFound` is `false`, a binding matched but the client could not load its document.
