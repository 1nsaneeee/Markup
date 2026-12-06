<Template params="label:text, value:text, positive:text">
<When var="param.positive" eq="true">
<Span color="callout.info.accent">**{{ param.value }}**</Span> <Span color="text.muted">{{ param.label }}</Span>
</When>
<When var="param.positive" eq="false">
<Span color="callout.danger.accent">**{{ param.value }}**</Span> <Span color="text.muted">{{ param.label }}</Span>
</When>
</Template>
