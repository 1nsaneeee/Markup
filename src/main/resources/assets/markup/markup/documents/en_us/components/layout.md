[← Component gallery](markup:components) · [Themes, Variables, and Reuse](markup:components/reuse)

# Cards and Layout

## `<Box>` Styled Card
General container supporting `bg`, `border`, `accent` (left bar), `pad`, and fixed `width`.

```xml
<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="5">
**Card Title** — supports `bg`, `border`, `accent`, `pad`, and `width`.
</Box>
```

<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="5">
**Card Title** — supports `bg`, `border`, `accent`, `pad`, and `width`.
</Box>

## `<Callout>` · Compare Variants

Use `type` to set the severity: `info` (default), `tip`, `warning`, or `danger`. Put headings in the body. Try the **Theme** button at the bottom of the page to see the palettes change.

<Callout type="tip">
**Tip:** Right-click the machine to check its status.
</Callout>

<Callout type="warning">
**Warning:** Empty the machine before breaking it.
</Callout>

```xml
<Callout type="tip">
**Tip:** Right-click the machine to check its status.
</Callout>

<Callout type="warning">
**Warning:** Empty the machine before breaking it.
</Callout>
```

## `<Row>` and `<Column>` Flex Layout
`<Row gap="6">` lays out children horizontally; `<Column gap="4">` stacks vertically.
- **Width distribution**: children with `width` take fixed pixels; others split remaining width equally.
- **Narrow fallback**: in narrow tooltips, multi-column rows **automatically stack vertically** to avoid crushed text.

```xml
<Row gap="6">
<Box bg="callout.info.bg" accent="callout.info.accent" pad="4">
**Left Flex Column**
</Box>
<Box bg="callout.warning.bg" accent="callout.warning.accent" pad="4">
**Right Flex Column**
</Box>
</Row>
```

<Row gap="6">
<Box bg="callout.info.bg" accent="callout.info.accent" pad="4">
**Left Flex Column**
</Box>
<Box bg="callout.warning.bg" accent="callout.warning.accent" pad="4">
**Right Flex Column**
</Box>
</Row>

### Alignment and wrapping

Use `align` for vertical alignment and `justify` for extra horizontal space. Both accept `start`, `center` and `end`. `justify` also accepts `space-between`. `wrap="true"` wraps at column minimums. Fixed `width` wins. Other columns share space by `grow` within `minWidth` and `maxWidth`.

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

## `<Grid>` and `<StatList>` Multi-Column Layouts
`<Grid cols="2" gap="6">` arranges child blocks in equal columns; `<StatList cols="2" gap="6">` reads one stat per line and displays it without list bullets.

<Grid cols="2" gap="6">
<Box bg="callout.info.bg" pad="4">**Input** · Ingredient and fuel</Box>
<Box bg="callout.tip.bg" pad="4">**Output** · Smelted item</Box>
</Grid>

<StatList cols="2" gap="6">
<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" />
<Stat icon="heat" color="heat" bold="true" value="1800" unit="K" />
</StatList>

```xml
<Grid cols="2" gap="6">
<Box bg="callout.info.bg" pad="4">**Input** · Ingredient and fuel</Box>
<Box bg="callout.tip.bg" pad="4">**Output** · Smelted item</Box>
</Grid>

<StatList cols="2" gap="6">
<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" />
<Stat icon="heat" color="heat" bold="true" value="1800" unit="K" />
</StatList>
```

## `<Separator>` Dividers
Attributes: `direction` (`horizontal` / `vertical`), `label` (sized to exact text width with equal left/right rules), `color`, `thickness`, `length`.

```xml
<Separator label="Section Label" color="table.border" />
```

<Separator label="Section Label" color="table.border" />
