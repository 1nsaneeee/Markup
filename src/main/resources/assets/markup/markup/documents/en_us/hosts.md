[← QuickStart](markup:quickstart) · [KubeGroovy guide](markup:kubegroovy)

# Quest and Book Bindings

These examples reuse `local:hello` from [QuickStart](markup:quickstart). You can substitute your own document ID. Confirm `/markup open local:hello` works, then choose an installed host mod. The JSON key on the left identifies an **existing quest or page** in that host. The value on the right is the Markup document to display.

## FTB Quests: Bind a Quest

Enter quest editing mode and open the target quest. Click the **book button** in the upper right, select `local:hello`, and click **绑定到任务** (Bind to Quest). Reopen the quest: its description area should now show “Your First Furnace.”

To do it by hand, put this on the **first line of the quest description**:

```text
#!markup resource=local:hello
```

To keep the binding in config instead, use **复制 ID** (Copy ID) in the same picker. Replace the sample key in `config/markup/bindings/ftbquests.json` with the copied quest ID:

```json
{
  "quests": {
    "7A3F1B2C9E4D8012": "local:hello"
  }
}
```

An existing `#!markup` header takes precedence over this JSON. Save the config, press **F3+T**, and reopen the quest to check it.

## Patchouli: Bind a Specific Page of an Entry (1.21.1 only)

Create `config/markup/bindings/patchouli.json`. The key is `entryId#pageIndex`. For example, `entries/machines/furnace.json` in a book under the `my_pack` namespace has the entry ID `my_pack:machines/furnace`. `#0` is the first page and `#1` is the second.

```json
{
  "pages": {
    "my_pack:machines/furnace#0": "local:hello"
  }
}
```

Replace the sample key with your entry and page index. Save, press **F3+T**, and open that page of the book. **What you should see:** That page shows “Your First Furnace,” and the other pages in the entry stay as they were.

## GuideME: Bind a Whole Page (1.21.1 only)

Create `config/markup/bindings/guideme.json`. Use the GuideME page ID: the resource namespace plus the file path **relative to the guide's page folder**. For example, `machines/furnace.md` in that folder under the `my_pack` namespace is `my_pack:machines/furnace.md`.

```json
{
  "pages": {
    "my_pack:machines/furnace.md": "local:hello"
  }
}
```

Replace the sample key with your page ID. Save, press **F3+T**, and open the corresponding page. **What you should see:** The page body now shows “Your First Furnace.”

To insert an Markup block into an otherwise native GuideME page, put `<McmcDoc src="local:hello" />` on its own line in that page. A whole-page binding is not needed.

> If a bindings file already exists, add the new entry to its `quests` or `pages` object rather than replacing the file.

## If the Page Still Shows Its Original Content

Confirm `/markup open local:hello` works, then check the quest ID, Patchouli page index, or GuideME page path. After editing the config, press **F3+T** and reopen the page.
