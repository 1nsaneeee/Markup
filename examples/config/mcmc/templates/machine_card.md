<Template params="item:text, title:text, tier:text, output:int, temp:int" default-tier="工业 T2">
<Box bg="callout.info.bg" border="table.border" accent="callout.warning.accent" pad="8">
<Item id="{{ param.item }}" tooltip="item" /> **{{ param.title }}** — *{{ param.tier }}*

<StatList cols="2">
<Stat token="local:energy" value="{{ param.output }}" /> 额定功率
<Stat token="local:heat" value="{{ param.temp }}" /> 安全温限
</StatList>
</Box>
</Template>
