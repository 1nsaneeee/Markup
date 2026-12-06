---

<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="5">
<Item self="true" /> **主手实战面板** · 耐久 <Stat value="{{ item.durability }}" /> / {{ item.maxDamage }}

<ItemModifiers slot="mainhand" />
</Box>

<Include src="local:skill_block" kind="唯一被动" title="锋芒共鸣" desc="由外部模板 local:skill_block 渲染；不同耐久、附魔与主手属性实时随武器实例变化，其他 Mod 说明完整保留。" />
