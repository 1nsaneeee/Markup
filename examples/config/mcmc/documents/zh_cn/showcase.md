# MCMC 精品装备与模板图鉴（S1 – S3 全景验收）

本页全部通过外部目录 `config/mcmc/` 挂载，按 `F3+T` 即可热重载。前往 <Link to="local:demo">基础功能总览</Link> 或 <Link to="local:furnace_guide">熔炉专题页</Link>。

## 1. `<Include>` 跨场景模板复用（攻略卡 = 物品 Tooltip 同一份源模板）

<Row gap="8">
<Column>
<Include src="local:machine_card" item="minecraft:blast_furnace" title="熔核反应堆核心" tier="工业 T2 传奇" output="{{ pack.reactor.output }}" temp="{{ pack.reactor.maxTemperature }}" />
</Column>
<Column>
<Include src="local:machine_card" item="minecraft:furnace" title="基础蒸汽熔炉" tier="工业 T1 起步" output="4000" temp="450" />
</Column>
</Row>

<Include src="local:skill_block" kind="唯一被动" title="熔核过载" desc="连续工作 10 秒后输出跃升至 32000 FE/t；本卡片与高炉、钻石剑 Tooltip 共用同一份 local:skill_block 模板。" />

## 2. 合成路线与行内富文本（嵌套粗体 + 转义保护）

<Row gap="10">
<Column>
**核心前置合成**

<Recipe id="minecraft:furnace" scale="1.0" />
</Column>
<Column>
**语法加固验证**

- 粗体嵌套图标：**强化版 <Item id="minecraft:blast_furnace" tooltip="item" /> 熔核高炉**
- 附魔/耐久组件直绘：<Item id="minecraft:diamond_sword" components='[damage=900,enchantments={levels:{"minecraft:sharpness":5}}]' tooltip="item" />（带附魔光效与耐久条，悬停可看完整附魔属性）
- 链接嵌套图标：[**前往 <Item id="minecraft:iron_ingot" /> 熔炉专题页**](local:furnace_guide)
- 转义标签原样显示：\<Item id="minecraft:diamond_sword" /> 与 \<Include src="local:skill_block" />
</Column>
</Row>

## 3. 双剑实例 Tooltip 黄金验收（一键 Copy 进聊天栏）

分别执行两条命令获取两把同 ID（`minecraft:diamond_sword`）但外观、耐久与主手修饰值不同的剑，打开背包按住 **Shift** 悬停对比：

```mcfunction
give @p minecraft:diamond_sword[minecraft:custom_name='"新铸钻石剑"']
```

```mcfunction
give @p minecraft:diamond_sword[minecraft:custom_name='"残损锋利魔剑"',minecraft:damage=900,minecraft:enchantments={levels:{"minecraft:sharpness":5}},minecraft:attribute_modifiers=[{type:"minecraft:generic.attack_damage",id:"mcmc:demo_bonus",amount:12.0,operation:"add_value",slot:"mainhand"},{type:"minecraft:generic.attack_speed",id:"mcmc:demo_speed",amount:-2.0,operation:"add_value",slot:"mainhand"}]]
```
