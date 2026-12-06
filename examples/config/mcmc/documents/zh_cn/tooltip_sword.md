<Item self="true" /> **{{ item.name }}**

<StatList>
<Stat label="剩余耐久" showLabel="true" value="{{ item.durability }}" /> / {{ item.maxDamage }}
</StatList>

**主手装备修饰值**

<ItemModifiers slot="mainhand" />

<Include src="local:skill_block" kind="唯一被动" title="锋芒共鸣" desc="由外部模板 local:skill_block 渲染，其他 Mod 附加说明与附魔均原样保留。" />
