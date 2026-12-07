<Item id="minecraft:blast_furnace" scale="1.15" /> **熔核高炉核心** <Span bg="callout.warning.bg" color="callout.warning.accent"> T2 传奇 </Span>

<Separator color="table.border" />

<StatList>
<Stat icon="energy" color="energy" value="{{ pack.reactor.output }}" unit="FE/t" /> <Span color="text.muted">额定功率</Span>
<Stat icon="heat" color="heat" value="{{ pack.reactor.maxTemperature }}" unit="°C" /> <Span color="text.muted">安全温限</Span>
<Stat icon="material" color="material" value="{{ pack.furnace.cost }}" /> <Span color="text.muted">建造造价</Span>
</StatList>

<Include src="local:skill_block" kind="被动" title="熔核增压" desc="连续烧炼金属矿石时，自动消耗煤炭将输出提升至 32000 FE/t，并使烧炼速度翻倍。" />

<Icon name="danger" color="danger" /> <Span color="danger">无冷却接入时超温将触发过载</Span>
