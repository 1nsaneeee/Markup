# MCMC KubeJS 接口文档（MC 1.21.1 / KubeJS 2101）

安装 KubeJS 后，MCMC 自动注册全局对象 **`Mcmc`**（无需手动 `Java.loadClass`）。

- **`client_scripts/`**：暴露完整客户端 API（Tooltip 绑定、标签预设、主题、文档、链接回调、打开界面、诊断查询）。客户端脚本重载时，**仅清理 KJS 自身注册的条目**，不会影响 Java Mod 注册；服务端脚本重载也不会清掉客户端注册。
- **`server_scripts/` / `startup_scripts/`**：仅暴露安全的 `ItemStack` 打标子集（`tagInstance` / `untagInstance` / `attachDocument` / `detachDocument`），方便在战利品表、合成事件或任务奖励里给单把物品写入标记。

---

## 1. 物品 Tooltip 绑定

所有注册方法均返回一个 **身份安全的撤销函数 `undo()`**（只撤销自己创建的那条记录，不会误删后续覆盖；重复调用无副作用）。

```js
// 1) 按单实例 ID 绑定（匹配 custom_data.mcmc_id，不影响普通同类物品）
const undoBlade = Mcmc.bindInstance('frost_blade', {
  resource: 'kjs:frost_blade',   // 也接受 document / doc
  mode: 'replace',               // replace | append | replace_attributes（默认 replace）
  theme: 'kjs:frost_theme',      // 默认 mcmc:dark_host
  width: 236,                    // 120 ~ 360，默认 216
  requireShift: false,           // 默认 false
  shiftHint: '按住 Shift 查看'    // 可选
})

// 简写重载
Mcmc.bindInstance('frost_blade', 'kjs:frost_blade')
Mcmc.bindInstance('frost_blade', 'kjs:frost_blade', 'replace', 236)
Mcmc.unbindInstance('frost_blade')

// 2) 按精确物品 ID 绑定
Mcmc.bindItem('minecraft:blast_furnace', 'local:tooltip_blast_furnace', 'replace', 228)
Mcmc.bindItem('minecraft:stick', { resource: 'kjs:stick_tip', mode: 'append', requireShift: true })
Mcmc.unbindItem('minecraft:stick')

// 3) 按物品标签绑定（默认 mode 为 replace_attributes，保留原版名称与附魔）
Mcmc.bindTag('#minecraft:swords', 'local:tooltip_sword')
Mcmc.bindTag('#minecraft:swords', { resource: 'local:tooltip_sword', width: 224 })
Mcmc.unbindTag('#minecraft:swords')

// 4) 按任意 JS 条件动态匹配（单条异常自动隔离，不会拖垮 Tooltip）
const undoMagic = Mcmc.bindWhen(
  stack => stack.isEnchanted() && stack.damageValue > 0,
  { resource: 'kjs:worn_magic', mode: 'append', width: 220 }
)

// 撤销单条规则
undoBlade()
undoMagic()
```

---

## 2. 单实例物品打标（服务端 & 客户端通用）

可在 `server_scripts` 发奖励/改战利品时直接给 `ItemStack` 打标：

```js
// 写入 custom_data.mcmc_id（配合 bindInstance 或 tooltips.json 的 id:frost_blade）
Mcmc.tagInstance(stack, 'frost_blade')
Mcmc.untagInstance(stack)

// 直接把文档挂到这把物品上（免写任何绑定规则，优先级最高）
Mcmc.attachDocument(stack, {
  resource: 'kjs:frost_blade',
  mode: 'replace',
  theme: 'kjs:frost_theme',
  width: 236,
  requireShift: false,
  shiftHint: '按住 Shift 展开'
})
Mcmc.attachDocument(stack, 'kjs:frost_blade', 'replace', 236)
Mcmc.detachDocument(stack)
```

---

## 3. 动态变量注入

```js
// 1) 按 ItemStack 实时注入 custom.* 变量（模板里写 {{ custom.tier }}）
const undoVars = Mcmc.addItemVariables(stack => ({
  'custom.tier': stack.isEnchanted() ? 'T3 觉醒' : 'T1 基础',
  'custom.stars': stack.isEnchanted() ? 5 : 1
}))

// 2) 注入命名空间全局变量（模板里写 {{ pack.event.rate }}）
Mcmc.setGlobal('kjs', 'event.rate', 2.5)
Mcmc.removeGlobal('kjs', 'event.rate')
```

---

## 4. 自定义标签预设与自定义主题

```js
// 注册自定义标签预设（之后任意文档都能直接写 <Mana>45</Mana> 或 <FrostCard>...</FrostCard>）
Mcmc.registerPreset('Mana', 'Stat', {
  icon: 'fluid',
  color: '#6BC5FF',
  bold: 'true',
  unit: 'MP'
})
Mcmc.registerPreset('FrostCard', 'Box', {
  bg: 'callout.info.bg',
  accent: 'callout.info.accent',
  border: 'table.border',
  pad: 4
})
Mcmc.unregisterPreset('Mana')

// 动态注册主题（覆盖内置色板、callout.*、syntax.* 与间距，实时出现在主题切换器中）
Mcmc.registerTheme('kjs:frost_theme', {
  extends: 'mcmc:dark_host',
  colors: {
    'heading': '#7AD7FF',
    'callout.info.accent': '#7AD7FF'
  },
  spacing: { paragraph: 4, section: 8 }
})
Mcmc.registerThemeJson('kjs:raw_theme', '{"extends":"mcmc:vanilla"}')
Mcmc.unregisterTheme('kjs:frost_theme')
```

---

## 5. 动态文档、模板与宿主绑定

```js
// 动态注册文档与 <Template>（ID 自动统一去 .md 后缀，裸 ID 默认归入 local:）
Mcmc.registerDocument('kjs:welcome_guide', `
# KubeJS 动态手册

<Image src="local:mcmc_icon.png" width="96" />

<FrostCard>
当前倍率：**{{ pack.event.rate }}x**，点击 [触发事件](kjs:ping) 测试交互。
</FrostCard>
`)
Mcmc.unregisterDocument('kjs:welcome_guide')

Mcmc.registerTemplate('kjs:tag_pill', `
<Template params="label:text">
<Span bg="#16293D" color="#7AD7FF"> {{ param.label }} </Span>
</Template>
`)
Mcmc.unregisterTemplate('kjs:tag_pill')

// 动态绑定 FTB Quests / Patchouli / GuideME（修改后已打开的宿主页自动刷新）
Mcmc.bindFtbQuest('1A2B3C4D5E6F0001', 'kjs:welcome_guide', 'kjs:frost_theme', 280)
Mcmc.unbindFtbQuest('1A2B3C4D5E6F0001')

Mcmc.bindPatchouli('patchouli:entry_id#0', 'kjs:welcome_guide', 'mcmc:vanilla', false)
Mcmc.unbindPatchouli('patchouli:entry_id#0')

Mcmc.bindGuideMe('ae2:index.md', 'kjs:welcome_guide', 'kjs:frost_theme')
Mcmc.unbindGuideMe('ae2:index.md')
```

---

## 6. 链接交互与打开文档屏

```js
// 1) 单文档单链接精确回调（仅在 kjs:welcome_guide 内点击 kjs:ping 时触发；空白 docId 会被拒绝）
Mcmc.onDocLink('kjs:welcome_guide', 'kjs:ping', target => {
  console.info('触发精准回调: ' + target)
})

// 2) 单文档前缀回调（以 ":" 结尾即前缀匹配）
Mcmc.onDocLink('kjs:welcome_guide', 'action:', payload => {
  console.info('动作参数: ' + payload)
})

// 3) 全局精确或全局前缀回调（优先级低于单文档规则）
Mcmc.onLink('kjs:', payload => {
  console.info('全局兜底: ' + payload)
})

// 4) 从脚本直接打开文档屏（支持指定主题与上下文变量）
Mcmc.open('kjs:welcome_guide')
Mcmc.open('kjs:welcome_guide', {
  theme: 'kjs:frost_theme',
  variables: { 'custom.tier': 'T3 觉醒' }
})
Mcmc.openMarkdown('活动公告', '# 限时双倍掉率\n点击关闭。', 'kjs:frost_theme')
```

> 原生 MC 物品 Tooltip 仅支持悬停展示、不接收鼠标点击；交互链接请放在独立文档屏、FTB Quests、Patchouli 或 GuideME 页面中。

---

## 7. 查询与诊断

```js
Mcmc.listDocuments()          // 返回所有可用文档 ID（磁盘 + 资源包 + 运行时）
Mcmc.listThemes()             // 返回所有可用主题 ID（内置 + 资源包 + 运行时）

Mcmc.check('kjs:frost_blade')
// => { found: true, document: "kjs:frost_blade", ok: true, diagnostics: [{ severity, code, message, line, column }] }

Mcmc.inspectTooltip(stack)
// => { bound: true, documentFound: true, diagnosticsCount: 0, item, document, theme, mode, width, requireShift, shiftHint, source }

Mcmc.clearAll()               // 仅清理当前 KubeJS 自己注册的条目
```

完整可运行示例脚本见 [examples/kubejs/client_scripts/mcmc_demo.js](../examples/kubejs/client_scripts/mcmc_demo.js)。
