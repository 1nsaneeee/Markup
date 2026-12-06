<Item id="minecraft:blast_furnace" /> **Molten Blast Core** — *Industrial T2*

---

- Output: <Stat token="mcmc:energy" value="{{ pack.reactor.output }}" />
- Max Temp: <Stat token="mcmc:heat" value="{{ pack.reactor.maxTemperature }}" />
- Hull Cost: <Stat token="mcmc:material" value="{{ pack.furnace.cost }}" />

---

**Unique Passive — Core Overdrive**
Continuous smelting consumes <Item id="minecraft:coal" count="2" /> to boost output to <Stat token="mcmc:energy" value="32000" />.

<Token id="mcmc:danger">Warning: overheating without coolant causes meltdown.</Token>
