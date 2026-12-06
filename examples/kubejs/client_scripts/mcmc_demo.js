// Example KubeJS client script (place under kubejs/client_scripts/mcmc_demo.js)

// 1. Register a custom tag preset dynamically
Mcmc.registerPreset('Mana', 'Stat', {
  icon: 'fluid',
  color: '#6BC5FF',
  bold: 'true',
  unit: 'MP'
})

// 2. Register a dynamic Markdown document for a custom item instance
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

// 3. Bind to a single item instance (custom_data={mcmc_id:"frost_blade"})
Mcmc.bindInstance('frost_blade', 'kjs:frost_blade', 'replace', 236)

// 4. Inject per-item dynamic variables
Mcmc.addItemVariables(stack => ({
  'custom.tier': stack.isEnchanted() ? 'T3 觉醒' : 'T1 基础'
}))

// 5. Handle custom kjs: links clicked inside any MCMC document
Mcmc.onLink('kjs:', target => {
  console.info('[MCMC KJS] Clicked custom link: ' + target)
})
