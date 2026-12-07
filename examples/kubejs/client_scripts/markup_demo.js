// Example KubeJS client script (place under kubejs/client_scripts/markup_demo.js)
// Test item in-game:
//   /give @p minecraft:diamond_sword[minecraft:custom_data={mcmc_id:"frost_blade"}]
// Test interactive document in-game:
//   /markup open kjs:welcome_guide

// 1. Register a custom Theme dynamically (supports colors & spacing overrides)
Mcmc.registerTheme('kjs:frost_theme', {
  extends: 'markup:dark_host',
  colors: {
    'heading': '#7AD7FF',
    'callout.info.accent': '#7AD7FF'
  }
})

// 2. Register the presets used below; no separate example resource pack is needed
Mcmc.registerPreset('Mana', 'Stat', {
  icon: 'fluid',
  color: '#6BC5FF',
  bold: 'true',
  unit: 'MP'
})
Mcmc.registerPreset('FrostBadge', 'Span', {
  bg: '#16293D',
  color: 'heading'
})
Mcmc.registerPreset('FrostCard', 'Box', {
  bg: 'callout.info.bg',
  accent: 'callout.info.accent',
  border: 'table.border',
  pad: 4
})

// 3. Register a dynamic Item Tooltip card (hover-only; no clickable links inside tooltips)
Mcmc.registerDocument('kjs:frost_blade', `
<Item self="true" scale="1.2" /> **霜星秘刃**

<FrostBadge> ✦ 秘境特武 </FrostBadge>

<Separator color="table.border" />

<StatList cols="2">
<Mana>45</Mana> <Span color="text.muted">法力消耗</Span>
<Stat icon="star" color="#FFD166" bold="true" value="{{ custom.tier }}" /> <Span color="text.muted">强化阶位</Span>
</StatList>

<FrostCard>
<Span color="text.muted">当前活动掉率倍率：</Span>**{{ pack.event.rate }}x**
</FrostCard>
`)

// 4. Bind to a single item instance with full options (theme / width / requireShift / shiftHint)
Mcmc.bindInstance('frost_blade', {
  resource: 'kjs:frost_blade',
  mode: 'replace',
  theme: 'kjs:frost_theme',
  width: 236,
  requireShift: false
})

// 5. Inject per-item dynamic variables (custom.*) and namespace globals (pack.*)
Mcmc.setGlobal('kjs', 'event.rate', 2.5)
Mcmc.addItemVariables(stack => ({
  'custom.tier': stack.isEnchanted() ? 'T3 觉醒' : 'T1 基础'
}))

// 6. Interactive document page with a per-document custom link callback
Mcmc.registerDocument('kjs:welcome_guide', `
# KubeJS 动态手册示例

<FrostCard>
点击 [触发演示事件](kjs:ping) 测试单文档精确链接回调。
</FrostCard>
`)

Mcmc.onDocLink('kjs:welcome_guide', 'kjs:ping', target => {
  console.info('[Markup KJS] Clicked ping inside welcome_guide: ' + target)
})
