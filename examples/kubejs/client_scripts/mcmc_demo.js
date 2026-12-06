// Example KubeJS client script (place under kubejs/client_scripts/mcmc_demo.js)

// 1. Register a custom Theme dynamically (supports colors & spacing overrides)
Mcmc.registerTheme('kjs:frost_theme', {
  extends: 'mcmc:dark_host',
  colors: {
    'heading': '#7AD7FF',
    'callout.info.accent': '#7AD7FF'
  }
})

// 2. Register a custom tag preset dynamically
Mcmc.registerPreset('Mana', 'Stat', {
  icon: 'fluid',
  color: '#6BC5FF',
  bold: 'true',
  unit: 'MP'
})

// 3. Register a dynamic Markdown document for a custom item instance
Mcmc.registerDocument('kjs:frost_blade', `
<Item self="true" scale="1.2" /> **霜星秘刃**

<Legendary bg="#16293D" color="#7AD7FF"> ✦ 秘境特武 </Legendary>

<Separator color="table.border" />

<StatList cols="2">
<Mana>45</Mana> <Span color="text.muted">法力消耗</Span>
<Stat icon="star" color="#FFD166" bold="true" value="{{ custom.tier }}" /> <Span color="text.muted">强化阶位</Span>
</StatList>

<SkillCard bg="callout.info.bg" accent="#7AD7FF">
点击 [触发演示事件](kjs:ping) 测试自定义链接回调。
</SkillCard>
`)

// 4. Bind to a single item instance with full options (theme / width / requireShift / shiftHint)
Mcmc.bindInstance('frost_blade', {
  resource: 'kjs:frost_blade',
  mode: 'replace',
  theme: 'kjs:frost_theme',
  width: 236,
  requireShift: false
})

// 5. Inject per-item dynamic variables
Mcmc.addItemVariables(stack => ({
  'custom.tier': stack.isEnchanted() ? 'T3 觉醒' : 'T1 基础'
}))

// 6. Bind a callback ONLY to a specific link inside a specific document (or use Mcmc.onLink for global)
Mcmc.onDocLink('kjs:frost_blade', 'kjs:ping', target => {
  console.info('[MCMC KJS] Clicked ping inside frost_blade: ' + target)
})
Mcmc.onLink('kjs:', target => {
  console.info('[MCMC KJS] Fallback global custom link: ' + target)
})
