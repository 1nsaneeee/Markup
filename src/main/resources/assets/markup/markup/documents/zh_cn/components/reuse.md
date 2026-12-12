[← 组件目录](markup:components) · [用 KubeJS 注册组件资源](markup:kubejs/resources)

# 主题、变量与复用

这些演示使用内置资源。复制到 `config/markup/` 后按 **F3+T**；本地主题和模板用 `local:` ID 引用，例如 `local:example_card`。图标仍用名字，全局变量则根据当前文档的命名空间读取。

## 自定义点阵图标（`config/markup/icons/example_mana.json`）
这里用 9×9 点阵；最多 16 行，每行最多 16 字符。`.` 为透明、`#` 为主色、`+` 为高光，也可用 `Mcmc.registerIcon(name, rows)` 注册。

```json
{
  "name": "example_mana",
  "rows": [
    "....#....", "...###...", "..##+##..",
    ".##++###.", ".##+####.", ".#######.",
    "..#####..", "...###...", "........."
  ]
}
```

## 自定义标签预设（`config/markup/tokens/example_mana.json`）
把自定义标签映射到一个基础组件并设置默认属性。这里的标签体写法来自 `<Stat>`；在使用处传 `unit` 可以覆盖默认单位。

<Icon name="example_mana" color="#6BC5FF" /> <ExampleMana>45</ExampleMana> · <ExampleMana unit="点">12</ExampleMana>

```json
{
  "tag": "ExampleMana",
  "base": "Stat",
  "defaults": { "icon": "example_mana", "color": "#6BC5FF", "bold": "true", "unit": "MP" }
}
```

使用写法：

```xml
<Icon name="example_mana" color="#6BC5FF" /> <ExampleMana>45</ExampleMana> · <ExampleMana unit="点">12</ExampleMana>
```

## 自定义主题（`config/markup/themes/example_amber.json`）
用 `extends` 继承 `markup:dark_host` 或 `markup:vanilla` 并覆写色板、间距。点页面底部的 **Theme** 切到 `markup:example_amber`，观察下方提示框的强调色。

<Callout type="info">
**主题预览** · 同一提示框会随主题改变配色。
</Callout>

```json
{
  "extends": "markup:dark_host",
  "colors": {
    "heading": "#FFB84D",
    "link": "#FFD166",
    "callout.info.accent": "#FFB84D",
    "callout.tip.accent": "#6BC5FF"
  },
  "spacing": { "paragraph": 4, "section": 8 }
}
```

## 全局变量与 `<When>` 条件渲染（`config/markup/data/globals.json`）
变量来自全局数据 `pack.*`、物品上下文 `item.*`、模板参数 `param.*` 或 KubeJS 动态注入的 `custom.*`。`has` 判断值是否为真；用 `var` 配合 `gt`、`lt` 比较数值，或用 `eq` 匹配文本。以下 JSON 对本地 `local:` 文档生效；本页使用同内容的内置数据。

```json
{
  "example": { "power": 24000, "tier": "T3 Example Core" }
}
```

<When var="pack.example.power" gt="10000">
<Callout type="info">
**{{ pack.example.tier }}** · 输出 {{ pack.example.power }} FE/t
</Callout>
</When>

```xml
<When var="pack.example.power" gt="10000">
<Callout type="info">
**{{ pack.example.tier }}** · 输出 {{ pack.example.power }} FE/t
</Callout>
</When>
```

## 参数化模板复用（`config/markup/templates/example_card.md` + `<Include>`）
模板文件内用 `<Template params="title:text, desc:text">` 声明参数（在模板内用 `{{ param.title }}` 取值）。下方两张卡使用同一个模板，只替换了参数。

<Include src="markup:example_card" title="熔炉 · 待机" desc="等待原料。" />

<Include src="markup:example_card" title="熔炉 · 工作中" desc="正在烧炼铁矿。" />

```markdown
<Template params="title:text, desc:text">
<Box bg="callout.info.bg" accent="callout.info.accent" border="table.border" pad="5">
**{{ param.title }}**
<Span color="text.muted">{{ param.desc }}</Span>
</Box>
</Template>
```

文档里用 `<Include>` 传参。支持 `text`、`int`、`number`、`bool`；可用 `default-参数名` 指定默认值，或在 `<Include>` 内放 `<Fallback>` 处理缺失模板等情况。

```xml
<Include src="markup:example_card" title="熔炉 · 待机" desc="等待原料。" />

<Include src="markup:example_card" title="熔炉 · 工作中" desc="正在烧炼铁矿。" />
```

## 插槽与样式

模板 `markup:example_panel` 包含具名插槽和默认正文。`Fill` 只放在 `Include` 的直接子级。未传入时，`<Slot>备用正文</Slot>` 使用模板里的内容。传入的正文沿用调用方的参数和命名空间。`Fallback` 仍用于模板展开失败。

`class` 引用相同基础组件的预设名。多个名称以空格分隔，右边覆盖左边，标签上显式写出的属性优先。

```xml
<Template>
<Box bg="callout.info.bg" accent="callout.info.accent" pad="5">
<Slot name="heading" />
<Slot />
</Box>
</Template>
```

<Include src="markup:example_panel">
  <Fill name="heading">**Mana**</Fill>
  <Stat class="markup:ExampleMana" value="24" unit="MP" />
</Include>

```xml
<Include src="markup:example_panel">
  <Fill name="heading">**Mana**</Fill>
  <Stat class="markup:ExampleMana" value="24" unit="MP" />
</Include>
```

## 按数据生成正文

内置数据 `pack.example.costs` 是 `[12, 24, 48]`。普通值用 `cost.value`，对象用 `cost.字段名`，`cost.index` 从 0 开始。物品上下文支持 `source="item.modifiers"`，可读 `name`、`amount`、`attributeId`、`slot`、`operation`。每次最多 64 行，整篇最多 256 次迭代。空列表可用 `Fallback`。

<ForEach source="pack.example.costs" as="cost">
  <When var="cost.value" gt="20">
    **{{ cost.value }} MP**
    <Else>{{ cost.value }} MP</Else>
  </When>
</ForEach>

```xml
<ForEach source="pack.example.costs" as="cost">
  <When var="cost.value" gt="20">
    **{{ cost.value }} MP**
    <Else>{{ cost.value }} MP</Else>
  </When>
</ForEach>
```

## 分发文档

把 `hello.md` 放进资源包 `assets/my_pack/markup/documents/`，文档 ID 就是 `my_pack:hello`。文档和模板按当前语言 → `en_us/` → 无语言目录查找；同 ID 的运行时资源优先。

---

[← 组件目录](markup:components)
