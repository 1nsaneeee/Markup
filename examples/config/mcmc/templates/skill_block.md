<Template params="kind:text, title:text, desc:text">
<Box bg="callout.info.bg" border="table.border" accent="callout.warning.accent" pad="4">
<Span bg="callout.warning.bg" color="callout.warning.accent"> {{ param.kind }} </Span> **{{ param.title }}**

<Span color="text.muted">{{ param.desc }}</Span>
</Box>
</Template>
