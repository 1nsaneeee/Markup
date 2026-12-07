[← KubeJS 接口](markup:kubejs) · [声明式主题与模板](markup:components/reuse)

# 文档、样式与变量

把以下示例存为 `kubejs/client_scripts/markup_styles.js`，然后按 **F3+T**。裸文档、模板和主题 ID 默认使用 `local:`；文档和模板 ID 可省略 `.md`。

```js
Mcmc.setGlobal('kjs', 'event.rate', 2.5)
Mcmc.registerPreset('Mana', 'Stat', { icon: 'fluid', unit: 'MP' })
Mcmc.registerIcon('pack_rune', ['..#..', '.#+#.', '..#..'])
Mcmc.registerTheme('kjs:amber', {
  extends: 'markup:dark_host',
  colors: { heading: '#FFB84D' }
})
Mcmc.registerTemplate('kjs:badge', [
  '<Template params="label:text">',
  '<Span bg="#3A2610" color="#FFB84D">{{ param.label }}</Span>',
  '</Template>'
].join('\n'))
Mcmc.registerDocument('kjs:styles', [
  '# 样式演示',
  '',
  '<Icon name="pack_rune" color="#FFB84D" /> <Mana>45</Mana>',
  '',
  '<Include src="kjs:badge" label="活动中" />',
  '',
  '掉率：**{{ pack.event.rate }}x**'
].join('\n'))
```

打开 `/markup open kjs:styles` 后，用页面底部的 **Theme** 切到 `kjs:amber`。`setGlobal` 的值只供对应命名空间的文档读取；`addItemVariables(stack => ({ ... }))` 为当前物品提示框提供变量，建议使用 `custom.*` 键。

## 接口速查

- `registerDocument(id, markdown)` / `unregisterDocument(id)`；`registerTemplate(id, markdown)` / `unregisterTemplate(id)`。
- `registerPreset(tag, base, defaults)` / `unregisterPreset(tag)`。
- `registerIcon(name, rows)` / `unregisterIcon(name)` / `listIcons()`。点阵最多 16 行、每行最多 16 字符。
- `registerTheme(id, spec)` 或 `registerThemeJson(id, json)` / `unregisterTheme(id)`；用 `listThemes()` 查询可用 ID。
- `setGlobal(namespace, key, value)` / `removeGlobal(namespace, key)`。
