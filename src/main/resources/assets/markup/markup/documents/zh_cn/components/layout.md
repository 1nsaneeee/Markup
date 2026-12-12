[← 组件目录](markup:components) · [主题、变量与复用](markup:components/reuse)

# 卡片与布局

## `<Box>` 样式卡片
通用容器，可包任意 Markdown 或子标签。属性：`bg`（背景）、`border`（边框）、`accent`（左侧高亮竖条）、`pad`（内边距）、`width`（固定宽）。

```xml
<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="5">
**卡片标题** — 支持 `bg`、`border`、`accent`、`pad` 与固定 `width`。
</Box>
```

<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="5">
**卡片标题** — 支持 `bg`、`border`、`accent`、`pad` 与固定 `width`。
</Box>

## `<Callout>` · 对比语义变体

用 `type` 表达提示的严重程度：默认 `info`，可选 `tip`、`warning`、`danger`。标题可写在正文里。切换页面底部的 **Theme**，观察颜色跟随主题变化。

<Callout type="tip">
**提示**：右键机器可查看工作状态。
</Callout>

<Callout type="warning">
**警告**：拆除机器前，先取出里面的物品。
</Callout>

```xml
<Callout type="tip">
**提示**：右键机器可查看工作状态。
</Callout>

<Callout type="warning">
**警告**：拆除机器前，先取出里面的物品。
</Callout>
```

## `<Row>` 与 `<Column>` 弹性布局
`<Row gap="6">` 横向排布子块，`<Column gap="4">` 纵向堆叠。
- **宽度分配原理**：设了 `width` 的子项占固定宽，未设的子项均分剩余宽度；
- **窄容器保护**：在较窄的物品 Tooltip 中，若每列剩余宽度过小，`<Row>` 会**自动回退为竖向堆叠**，防止文字挤成一竖条。

```xml
<Row gap="6">
<Box bg="callout.info.bg" accent="callout.info.accent" pad="4">
**左侧等分列**
</Box>
<Box bg="callout.warning.bg" accent="callout.warning.accent" pad="4">
**右侧等分列**
</Box>
</Row>
```

<Row gap="6">
<Box bg="callout.info.bg" accent="callout.info.accent" pad="4">
**左侧等分列**
</Box>
<Box bg="callout.warning.bg" accent="callout.warning.accent" pad="4">
**右侧等分列**
</Box>
</Row>

### 对齐与换行

`Row` 的 `align` 控制垂直对齐，可用 `start`、`center`、`end`。`justify` 控制水平剩余空间，另支持 `space-between`。`wrap="true"` 按列的最小宽度折行。固定 `width` 优先，其他列用 `grow` 分配剩余宽度，受 `minWidth` 和 `maxWidth` 约束。

<Row gap="6" align="center" justify="space-between" wrap="true">
  <Column minWidth="80" grow="2" maxWidth="160">Iron</Column>
  <Column minWidth="60" grow="1">64 FE</Column>
</Row>

```xml
<Row gap="6" align="center" justify="space-between" wrap="true">
  <Column minWidth="80" grow="2" maxWidth="160">Iron</Column>
  <Column minWidth="60" grow="1">64 FE</Column>
</Row>
```

## `<Grid>` 网格与 `<StatList>` 数值列表
`<Grid cols="2" gap="6">` 按固定列数等宽排布子块；`<StatList cols="2" gap="6">` 适合把多条属性按行/多列整齐列出。

<Grid cols="2" gap="6">
<Box bg="callout.info.bg" pad="4">**输入** · 原料与燃料</Box>
<Box bg="callout.tip.bg" pad="4">**输出** · 烧炼产物</Box>
</Grid>

<StatList cols="2" gap="6">
<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" />
<Stat icon="heat" color="heat" bold="true" value="1800" unit="K" />
</StatList>

```xml
<Grid cols="2" gap="6">
<Box bg="callout.info.bg" pad="4">**输入** · 原料与燃料</Box>
<Box bg="callout.tip.bg" pad="4">**输出** · 烧炼产物</Box>
</Grid>

<StatList cols="2" gap="6">
<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" />
<Stat icon="heat" color="heat" bold="true" value="1800" unit="K" />
</StatList>
```

## `<Separator>` 分割线
属性：`direction`（`horizontal` / `vertical`）、`label`（按文字实际宽居中，左右横线自动均分剩余宽）、`color`、`thickness`、`length`（竖线高度）。

```xml
<Separator label="分割线标签" color="table.border" />
```

<Separator label="分割线标签" color="table.border" />
