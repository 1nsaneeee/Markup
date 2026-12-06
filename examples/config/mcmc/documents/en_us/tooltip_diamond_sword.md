<Item self="true" scale="1.2" /> **Solaris Riftblade**

<Span bg="#3A2610" color="#FFB84D"> ✦ Legendary </Span> <Span bg="#1B2A3D" color="#6BC5FF"> Sword </Span> <Span bg="#2E1B42" color="#D69EFF"> Solar · Pierce </Span>

<When has="item.enchanted">
<Icon name="star" color="#D69EFF" /> <Span bg="#2E1B42" color="#D69EFF"> Arcane Resonance </Span> <Span color="text.muted">Live enchantment scaling active</Span>
</When>

<Separator color="table.border" />

<Box bg="callout.info.bg" border="table.border" accent="#6BC5FF" pad="4">
<ItemModifiers slot="mainhand" template="local:modifier_row" />

<Separator color="table.border" />

<StatList cols="2" gap="6">
<Icon name="heat" color="#FF7A45" /> <Stat value="18" /> <Span color="text.muted">Solar DMG</Span>
<Icon name="energy" color="#FFD166" /> <Stat value="0.35" format="percent" /> <Span color="text.muted">Crit</Span>
<Icon name="time" color="#6BC5FF" /> <Stat value="1.6" unit="s" /> <Span color="text.muted">Charge</Span>
<Icon name="heart" color="#FF5C77" /> <Stat value="2" unit="HP" /> <Span color="text.muted">Leech</Span>
</StatList>
</Box>

<When has="item.maxDamage">
<Row gap="6">
<Column>
<Icon name="material" color="#9EB2C8" /> <Span color="text.muted">Durability</Span> **{{ item.durability }}**<Span color="text.muted">/{{ item.maxDamage }}</Span>
</Column>
<Column>
<When var="item.damage" gt="0">
<Span bg="#361E1E" color="#FF6B6B"> Worn -{{ item.damage }} </Span>
</When>
</Column>
</Row>
</When>

<Box bg="callout.warning.bg" border="table.border" accent="callout.warning.accent" pad="4">
<Span bg="#3A2610" color="#FFB84D"> Passive </Span> **Eclipse Combo**

<Span color="text.muted">Every 3rd hit triggers</Span> <Icon name="heat" color="#FF7A45" /> <Span color="#FF7A45">**18**</Span> <Span color="text.muted">Solar DMG and restores</Span> <Icon name="heart" color="#FF5C77" /> <Span color="#FF5C77">**2**</Span> <Span color="text.muted">HP.</Span>
</Box>

<Box bg="callout.tip.bg" border="table.border" accent="callout.tip.accent" pad="4">
<Span bg="#1D3326" color="#5CE08C"> Active </Span> **Rift Cleave**

<Span color="text.muted">Consumes</Span> <Item id="minecraft:blaze_powder" count="1" scale="0.7" /> <Span color="text.muted">to unleash a crescent wave applying</Span> <Icon name="danger" color="danger" /> <Span color="danger">**Armor Break**</Span><Span color="text.muted">.</Span>
</Box>

<Separator color="table.border" />

<Icon name="star" color="#FFB84D" /> <Span color="text.muted">"Forged in a fallen star's crucible, still humming with coronal heat."</Span>
