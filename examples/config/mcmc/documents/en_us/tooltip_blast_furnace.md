<Item id="minecraft:blast_furnace" /> **Molten Blast Core** — *Industrial T2*

---

<StatList>
<Stat token="local:energy" value="{{ pack.reactor.output }}" /> Output
<Stat token="local:heat" value="{{ pack.reactor.maxTemperature }}" /> Max Temp
<Stat token="local:material" value="{{ pack.furnace.cost }}" /> Hull Cost
</StatList>

---

**Unique Passive — Core Overdrive**
Continuous smelting consumes <Item id="minecraft:coal" count="2" /> to boost output to <Stat token="local:energy" value="32000" />.

<Token id="local:danger">Warning: overheating without coolant causes meltdown.</Token>
