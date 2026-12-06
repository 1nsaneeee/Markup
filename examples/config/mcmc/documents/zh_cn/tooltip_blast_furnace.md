<Item id="minecraft:blast_furnace" /> **熔核高炉核心** — *工业 T2 传奇设备*

---

<StatList>
<Stat token="local:energy" value="{{ pack.reactor.output }}" /> 额定功率
<Stat token="local:heat" value="{{ pack.reactor.maxTemperature }}" /> 安全温限
<Stat token="local:material" value="{{ pack.furnace.cost }}" /> 建造造价
</StatList>

<Include src="local:skill_block" kind="唯一被动" title="熔核增压" desc="连续烧炼金属矿石时，自动消耗煤炭将输出提升至 32000 FE/t，并使烧炼速度翻倍。" />

<Token id="local:danger">警告：无冷却接入时超温将触发过载。</Token>
