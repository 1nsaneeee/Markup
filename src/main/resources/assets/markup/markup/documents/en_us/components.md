<Row gap="10">
<Image src="markup:textures/gui/markup_icon.png" width="44" height="44" />
<Column gap="2">
# Markup Component Gallery

Choose a topic to try the live examples, then use **Copy** on a code block to take the source.

[← QuickStart](markup:quickstart) · [KubeGroovy guide](markup:kubegroovy)
</Column>
</Row>

## Browse Components

- [Inline, Media, and Interaction](markup:components/inline) · Style text, display items and recipes, and try tooltips and links.
- [Cards and Layout](markup:components/layout) · Compare callout variants, arrange columns, and build compact stat lists.
- [Themes, Variables, and Reuse](markup:components/reuse) · Try custom icons, presets, themes, conditionals, and templates.

## Authoring Conventions

| Rule | Behavior |
| --- | --- |
| Prose | Use Markdown for headings, paragraphs, lists, and tables. Separate paragraphs with a blank line. |
| Layout | Inline tags run with text; block tags start on a new line. Use `<Row>`, `<Column>`, or `<Grid>` for layout and `<StatList>` for compact stat lines. |
| Escaping | Quote attribute values. To show a tag literally, use inline code or escape it with a backslash (\<Item />). |
| Colors | `color`, `bg`, `border`, and `accent` accept theme tokens (such as `energy` or `table.border`) or `#RRGGBB`. |
