# 蒸汽时代 · 0.2 Core 纵向闭环

本页直接加载自外部资源包 `assets/mcmc/mcmc/documents/zh_cn/demo.md`，按 `F3+T` 即可热重载。前往 <Link to="mcmc:furnace_guide">熔炉专题页</Link>。

## 1. 静态全局变量与语义 Token / Stat

- 发电输出：<Stat token="mcmc:energy" value="{{ pack.reactor.output }}" />，最高温度：<Stat token="mcmc:heat" value="{{ pack.reactor.maxTemperature }}" />
- 制作熔炉需消耗 <Stat token="mcmc:material" value="{{ pack.furnace.cost }}" /> 圆石；变量驱动物品：<Item id="{{ pack.reactor.material }}" count="{{ pack.reactor.ironCount }}" tooltip="item" />
- <Token id="mcmc:danger">警告：温度超过安全阈值将导致过载。</Token>

## 2. 正交物品与缩放配方（EMI/JEI 风格气泡）

- 纯物品（无框、悬停无默认提示）：<Item id="minecraft:furnace" /> <Item id="minecraft:iron_ingot" count="32" />
- 成品悬停弹 **3×3 合成气泡**：<Tooltip><Trigger><Item id="minecraft:furnace" /></Trigger><Content><Recipe id="minecraft:furnace" scale="0.85" /></Content></Tooltip> ，**熔炉烧炼气泡**：<Tooltip><Trigger><Item id="minecraft:iron_ingot" /></Trigger><Content><Recipe id="minecraft:iron_ingot_from_smelting_raw_iron" scale="0.85" /></Content></Tooltip>
- 文字超链接：查看 <Span tooltip="recipe:minecraft:furnace@0.8">熔炉合成表</Span> 或 <Span tooltip="item:minecraft:diamond_pickaxe">钻石镐属性</Span>。

<Row gap="10">
<Column>
**工作台嵌入 (`scale="0.8"`)**

<Recipe id="minecraft:furnace" scale="0.8" />
</Column>
<Column>
**熔炉嵌入 (`scale="0.8"`)**

<Recipe id="minecraft:iron_ingot_from_smelting_raw_iron" scale="0.8" />
</Column>
</Row>

## 3. Callout、表格、Fallback 与代码块高亮

<Callout type="tip">
在 `<Callout>` 中可自由嵌套 **Markdown**、语义 Token 与行内物品 <Item id="minecraft:coal" count="8" tooltip="item" />。
</Callout>

| 能力 | 数据来源 | 状态 |
| --- | --- | --- |
| 变量 `pack.*` | `data/globals.json` | OK |
| 语义 Token | `tokens/*.json` | OK |
| 主题覆盖 | `themes/industrial.json` | OK |

<FuturePonderScene src="demo:reactor.nbt">
<Fallback>
> Fallback 生效：当前未安装 Ponder，自动降级显示此说明。
</Fallback>
</FuturePonderScene>

<UnregisteredSilentTag foo="bar" />

```sfm
-- 自动向熔炉补充煤炭与粗铁
EVERY 20 TICKS DO
    INPUT minecraft:raw_iron FROM chest
    OUTPUT TO furnace TOP SIDE
END
```

```snbt
{id:"minecraft:furnace", Count:1b, components:{"minecraft:custom_name":'"工业熔炉"'}}
```

```mcfunction
give @p minecraft:diamond 64
```