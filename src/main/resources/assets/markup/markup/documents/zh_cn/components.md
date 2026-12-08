<Row gap="10">
<Image src="markup:textures/gui/markup_icon.png" width="44" height="44" />
<Column gap="2">
# Markup 组件演示

按用途打开演示。每页都有实时预览，点代码块右上角的 **Copy** 可复制写法。

[← 快速上手](markup:quickstart) · [KubeGroovy 指南](markup:kubegroovy)
</Column>
</Row>

## 选一组组件

- [行内组件、图片与交互](markup:components/inline) · 给文字上色，显示物品和配方，试用悬停提示与跳转。
- [卡片与布局](markup:components/layout) · 比较提示框变体，排两列内容和紧凑属性。
- [主题、变量与复用](markup:components/reuse) · 试用自定义图标、标签预设、主题、条件渲染和模板。

## 书写约定

| 规则 | 说明 |
| --- | --- |
| 正文 | 用 Markdown 写标题、段落、列表和表格；用空行分段。 |
| 排版 | 行内标签可跟正文同排；块级标签另起一行。用 `<Row>`、`<Column>`、`<Grid>` 布局，用 `<StatList>` 排紧凑属性行。 |
| 转义 | 属性值加引号；正文要显示标签源码时用行内代码或反斜杠转义（如 \<Item />）。 |
| 色值 | `color`、`bg`、`border`、`accent` 可用主题色名（如 `energy`、`table.border`）或 `#RRGGBB`。 |
