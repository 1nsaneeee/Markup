# ATM11: Charger and Inscriber demo

Target: All the Mods 11 `0.16.0-beta` (Minecraft 26.1.2). This example binds a Markup page to quest `68B0B3DAF1145191` in the Applied Energistics 2 chapter.

1. Add the Markup build for Minecraft 26.1.2 to the ATM11 instance's `mods/` directory.
2. Copy `config/markup/documents/ae2_charging.md` into the same path in your ATM11 instance.
3. If the instance has no `config/markup/bindings/ftbquests.json`, copy the example file. If it already exists, add the example's quest entry to the existing `quests` object.
4. Press **F3+T** and reopen **First Things First** in the Applied Energistics 2 chapter. It should show the AE2 charging recipe. The same document can be opened directly via `/markup open local:ae2_charging`.

The demo touches only Markup's client configuration. Remove the example quest binding to restore the original display.
