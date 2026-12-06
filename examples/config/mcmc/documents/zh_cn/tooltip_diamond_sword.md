<Item self="true" scale="1.2" /> **炽穹裁决 · 晶星长刃**

<Span bg="#3A2610" color="#FFB84D"> ✦ 传奇 </Span> <Span bg="#1B2A3D" color="#6BC5FF"> 单手剑 </Span> <Span bg="#2E1B42" color="#D69EFF"> 炽焰 · 破甲 </Span>

<When has="item.enchanted">
<Icon name="star" color="#D69EFF" /> <Span bg="#2E1B42" color="#D69EFF"> 附魔共鸣已激活 </Span> <Span color="text.muted">实时继承当前附魔加成</Span>
</When>

<Separator color="table.border" />

<Box bg="callout.info.bg" border="table.border" accent="#6BC5FF" pad="4">
<ItemModifiers slot="mainhand" template="local:modifier_row" />

<Separator color="table.border" />

<StatList cols="2" gap="6">
<Icon name="heat" color="#FF7A45" /> <Stat value="18" /> <Span color="text.muted">炽焰附伤</Span>
<Icon name="energy" color="#FFD166" /> <Stat value="0.35" format="percent" /> <Span color="text.muted">暴击率</Span>
<Icon name="time" color="#6BC5FF" /> <Stat value="1.6" unit="s" /> <Span color="text.muted">充能</Span>
<Icon name="heart" color="#FF5C77" /> <Stat value="2" unit="HP" /> <Span color="text.muted">汲取</Span>
</StatList>
</Box>

<When has="item.maxDamage">
<Row gap="6">
<Column>
<Icon name="material" color="#9EB2C8" /> <Span color="text.muted">刃身耐久</Span> **{{ item.durability }}**<Span color="text.muted">/{{ item.maxDamage }}</Span>
</Column>
<Column>
<When var="item.damage" gt="0">
<Span bg="#361E1E" color="#FF6B6B"> 磨损 -{{ item.damage }} </Span>
</When>
</Column>
</Row>
</When>

<Box bg="callout.warning.bg" border="table.border" accent="callout.warning.accent" pad="4">
<Span bg="#3A2610" color="#FFB84D"> 唯一被动 </Span> **星蚀连斩**

<Span color="text.muted">连续命中同一目标 3 次引爆</Span> <Icon name="heat" color="#FF7A45" /> <Span color="#FF7A45">**18**</Span> <Span color="text.muted">点炽焰裂伤，并回复</Span> <Icon name="heart" color="#FF5C77" /> <Span color="#FF5C77">**2**</Span> <Span color="text.muted">点生命。</Span>
</Box>

<Box bg="callout.tip.bg" border="table.border" accent="callout.tip.accent" pad="4">
<Span bg="#1D3326" color="#5CE08C"> 右键充能 </Span> **裂穹横扫**

<Span color="text.muted">消耗</Span> <Item id="minecraft:blaze_powder" count="1" scale="0.7" /> <Span color="text.muted">释放扇形剑气，对路径敌人施加</Span> <Icon name="danger" color="danger" /> <Span color="danger">**破甲易伤**</Span><Span color="text.muted">。</Span>
</Box>

<Separator color="table.border" />

<Icon name="star" color="#FFB84D" /> <Span color="text.muted">「于群星坠落之炉中锻造，刃脊仍残留日冕余温。」</Span>
