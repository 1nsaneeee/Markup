# MCMC 综合验收样板（S1 / S2 / S3）

本页用于一站式验收 **模板复用、语法加固、无圆点 StatList、EMI/JEI 配方及双剑实例 Tooltip**。返回 <Link to="local:demo">基础总览页</Link>。

## 1. `<Include>` 参数化模板复用（攻略与 Tooltip 共用）

<Include src="local:machine_card" item="minecraft:blast_furnace" title="熔核反应堆核心" tier="工业 T2 传奇" output="{{ pack.reactor.output }}" temp="{{ pack.reactor.maxTemperature }}" />

<Include src="local:skill_block" kind="唯一被动" title="熔核过载" desc="连续工作 10 秒后输出跃升；与武器 Tooltip 共用同一份 local:skill_block 模板，无需新增 Java 标签。" />

## 2. 语法加固验收（嵌套样式 + 转义标签）

- 粗体包裹行内图标：**强化后的 <Item id="minecraft:furnace" tooltip="item" /> 工业熔炉**
- 链接包裹粗体与图标：[**点击前往 <Item id="minecraft:iron_ingot" /> 熔炉专题页**](local:furnace_guide)
- 转义标签原样显示：\<Item id="minecraft:diamond_sword" /> 与 \<Include src="local:skill_block" /> 不会被误解析为组件。

## 3. 双剑实例 Tooltip 黄金验收命令

在聊天栏依次执行下方两条命令，获得两把同 ID（`minecraft:diamond_sword`）但耐久、附魔与属性修饰符完全不同的剑，打开背包按住 **Shift** 分别悬停对比：

```mcfunction
give @p minecraft:diamond_sword[minecraft:custom_name='"新铸钻石剑"']
```

```mcfunction
give @p minecraft:diamond_sword[minecraft:custom_name='"残损锋利魔剑"',minecraft:damage=900,minecraft:enchantments={levels:{"minecraft:sharpness":5}},minecraft:attribute_modifiers=[{type:"minecraft:generic.attack_damage",id:"mcmc:demo_bonus",amount:12.0,operation:"add_value",slot:"mainhand"},{type:"minecraft:generic.attack_speed",id:"mcmc:demo_speed",amount:-2.0,operation:"add_value",slot:"mainhand"}]]
```

> 预期结果：两把剑共用 `#minecraft:swords` -> `local:tooltip_sword` 模板；各自显示自己的真实图标（含附魔光效与耐久条）、各自实时剩余耐久、各自实际主手修饰值，且附魔与其他 Mod 附加说明完整保留。
