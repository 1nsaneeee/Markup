<Separator color="table.border" />

<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="4">
<Row gap="6">
<Column>
<Item self="true" scale="1.15" /> <Span bg="callout.info.bg" color="callout.info.accent"> 主手 </Span>
</Column>
<Column>
<When has="item.maxDamage">
<Span color="text.muted">耐久</Span> **{{ item.durability }}**<Span color="text.muted">/{{ item.maxDamage }}</Span>
</When>
<When var="item.damage" gt="0">
<Span color="callout.warning.accent">已损耗 {{ item.damage }}</Span>
</When>
</Column>
</Row>

<Separator color="table.border" />

<ItemModifiers slot="mainhand" template="local:modifier_row" />
</Box>

<Include src="local:skill_block" kind="被动" title="锋芒共鸣" desc="由外部模板渲染，不同耐久、附魔与主手属性实时随武器实例变化，其他 Mod 说明完整保留。" />
