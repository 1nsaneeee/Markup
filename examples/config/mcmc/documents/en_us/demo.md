# Steam Age · 0.2 Core Vertical Loop

Loaded from `assets/mcmc/mcmc/documents/en_us/demo.md`. Press `F3+T` to hot-reload. Go to <Link to="local:furnace_guide">Furnace Guide -></Link>.

## 1. Static Globals & Semantic Tokens

- Output: <Stat token="local:energy" value="{{ pack.reactor.output }}" />, Max Temp: <Stat token="local:heat" value="{{ pack.reactor.maxTemperature }}" />
- Furnace cost: <Stat token="local:material" value="{{ pack.furnace.cost }}" /> cobblestone; variable item: <Item id="{{ pack.reactor.material }}" count="{{ pack.reactor.ironCount }}" tooltip="item" />
- <Token id="local:danger">Warning: Do not exceed safe temperature thresholds.</Token>

## 2. Orthogonal Items & Scaled Recipes

- Pure items (no frame, no implicit tooltip): <Item id="minecraft:furnace" /> <Item id="minecraft:iron_ingot" count="32" />
- Hover recipe bubble: <Tooltip><Trigger><Item id="minecraft:furnace" /></Trigger><Content><Recipe id="minecraft:furnace" scale="0.85" /></Content></Tooltip> & <Span tooltip="recipe:minecraft:iron_ingot_from_smelting_raw_iron@0.85">Smelting Recipe</Span>

<Recipe id="minecraft:furnace" scale="0.85" />
