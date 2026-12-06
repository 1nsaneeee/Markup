<Item id="minecraft:blast_furnace" /> **熔核高炉核心** — *工业 T2 设备*

---

<StatList>
<Stat token="local:energy" value="{{ pack.reactor.output }}" /> 额定功率
<Stat token="local:heat" value="{{ pack.reactor.maxTemperature }}" /> 安全温限
<Stat token="local:material" value="{{ pack.furnace.cost }}" /> 建造造价
</StatList>

---

**唯一被动 — 熔核增压**
连续烧炼金属矿石时，自动消耗 <Item id="minecraft:coal" count="2" /> 将产出效率翻倍并输出 <Stat token="local:energy" value="32000" />。

<Token id="local:danger">警告：无冷却接入时超温将触发过载。</Token>
