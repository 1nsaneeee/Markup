<Template params="label:text, value:text, positive:text">
<When var="param.positive" eq="true">
<Icon name="star" color="#5CE08C" /> <Span color="#5CE08C">**{{ param.value }}**</Span> <Span color="text.muted">{{ param.label }}</Span>
</When>
<When var="param.positive" eq="false">
<Icon name="danger" color="#FF6B6B" /> <Span color="#FF6B6B">**{{ param.value }}**</Span> <Span color="text.muted">{{ param.label }}</Span>
</When>
</Template>
