<Item id="minecraft:blast_furnace" /> **Molten Blast Core** — *Industrial T2*

---

<StatList>
<Stat icon="energy" color="energy" value="{{ pack.reactor.output }}" unit="FE/t" /> Output
<Stat icon="heat" color="heat" value="{{ pack.reactor.maxTemperature }}" unit="°C" /> Max Temp
<Stat icon="material" color="material" value="{{ pack.furnace.cost }}" /> Hull Cost
</StatList>

---

**Unique Passive — Core Overdrive**
Continuous smelting consumes <Item id="minecraft:coal" count="2" /> to boost output to <Stat icon="energy" color="energy" value="32000" unit="FE/t" />.

<Icon name="danger" color="danger" /> <Span color="danger">Warning: overheating without coolant causes meltdown.</Span>
