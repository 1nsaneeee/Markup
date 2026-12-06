<Template params="item:text, title:text, tier:text, output:int, temp:int" default-tier="工业 T2">
<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="7">
<Item id="{{ param.item }}" tooltip="item" /> **{{ param.title }}** — *{{ param.tier }}*

<Separator color="table.border" />

<StatList>
<Stat icon="energy" color="energy" value="{{ param.output }}" unit="FE/t" /> 额定功率
<Stat icon="heat" color="heat" value="{{ param.temp }}" unit="°C" /> 安全温限
</StatList>
</Box>
</Template>
