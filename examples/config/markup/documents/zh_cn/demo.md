# 蒸汽时代 · 声明式文档与交互展示

本页加载自 `assets/markup/markup/documents/zh_cn/demo.md`，按 `F3+T` 热重载。前往 <Link to="local:furnace_guide">熔炉专题页</Link>。

## 1. 装备 / 技能面板实战（Stat 属性列表 + 语义 Token）

<Box bg="callout.info.bg" border="table.border" accent="callout.warning.accent" pad="8">
<Item id="minecraft:blast_furnace" tooltip="item" /> **熔核反应堆核心** — *工业 T2 核心设备*

**基础属性**

<StatList>
<Stat icon="energy" color="energy" value="{{ pack.reactor.output }}" unit="FE/t" /> 额定输出
<Stat icon="heat" color="heat" value="{{ pack.reactor.maxTemperature }}" unit="°C" /> 安全温限
<Stat icon="material" color="material" value="{{ pack.furnace.cost }}" /> 外壳建材（+ <Item id="{{ pack.reactor.material }}" count="{{ pack.reactor.ironCount }}" tooltip="item" />）
</StatList>

**唯一被动 — 熔核过载**
当连续工作超过 `10s` 时，自动消耗 <Item id="minecraft:coal" count="4" tooltip="item" /> 并将输出提升至 <Stat icon="energy" color="energy" value="32000" unit="FE/t" />；若未接冷却水，核心温度突破 <Stat icon="heat" color="heat" value="{{ pack.reactor.maxTemperature }}" unit="°C" /> 后将触发 <Icon name="danger" color="danger" /> <Span color="danger">**过载熔毁**</Span>。

**主动 — 蒸汽冲击**
激活时立刻烧炼队列中的 <Tooltip><Trigger><Item id="minecraft:iron_ingot" /></Trigger><Content><Recipe id="minecraft:iron_ingot_from_smelting_raw_iron" scale="1.0" /></Content></Tooltip>（悬停查看烧炼配方），前置需合成 <Span tooltip="recipe:minecraft:furnace">工业熔炉</Span> 或配备 <Span tooltip="item:minecraft:diamond_pickaxe">钻石镐</Span> 拆装维护。
</Box>

## 2. 嵌入配方与正交物品交互（悬停可按 R / U / A）

- 纯物品（无默认提示）：<Item id="minecraft:furnace" /> <Item id="minecraft:iron_ingot" count="32" />；悬停弹合成气泡：<Tooltip><Trigger><Item id="minecraft:furnace" /></Trigger><Content><Recipe id="minecraft:furnace" scale="1.0" /></Content></Tooltip>

<Row gap="10">
<Column>
**工作台嵌入 (`scale="1.0"`)**

<Recipe id="minecraft:furnace" scale="1.0" />
</Column>
<Column>
**熔炉嵌入 (`scale="1.0"`)**

<Recipe id="minecraft:iron_ingot_from_smelting_raw_iron" scale="1.0" />
</Column>
</Row>

## 3. Callout、表格、Fallback 与代码块高亮

<Callout type="tip">
在 `<Callout>` 中可自由嵌套 **Markdown**、语义 Token 与行内物品 <Item id="minecraft:coal" count="8" tooltip="item" />。
</Callout>

| 能力 | 数据来源 | 状态 |
| --- | --- | --- |
| 变量 `pack.*` | `data/globals.json` | OK |
| 主题色板 | `themes/*.json` | OK |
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
