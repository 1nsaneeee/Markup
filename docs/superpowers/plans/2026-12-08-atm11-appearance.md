# Markup client appearance and ATM11 display overlay
Approved scope: only the quest description presentation; never mutate quest data, progression, or saves.
1. Add independent defaultTheme/defaultFont selectors to the existing client JSON. Keep the dark host palette as the FTB default, and use Minecraft font unless a player opts in. An explicit valid page theme wins for colors, while the player controls the font.
2. Serve one selected .ttf from config/markup/fonts through a client resource-pack source. Sandbox by basename, reject links and oversized/invalid files; append the Minecraft default font as glyph fallback. Refresh with F3+T.
3. Stage a separate AE2 description-only overlay drawn from the existing English/Chinese task text. Preserve links and do not flatten multi-page quests. Verify config/build, fallback, and UI before scaling to other chapters.
