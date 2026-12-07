[← KubeJS 接口](markup:kubejs) · [配置任务书与手册](markup:hosts)

# 链接、宿主与诊断

## 链接与打开界面

- `onDocLink(docId, targetOrPrefix, handler)` 仅匹配该文档；`onLink(targetOrPrefix, handler)` 全局匹配。以 `:` 结尾的是前缀。顺序为 **单文档精确 → 单文档前缀 → 全局精确 → 全局前缀**，每层采用首条匹配规则。
- 精确回调收到完整目标字符串 (`markup_demo:recipe`)，前缀回调收到去掉前缀的字符串 (`recipe`)。原版背包的物品 Tooltip 只用于悬停展示；把动作链接放在可点击的文档页。
- `open(docId)` 或 `open(docId, { theme, variables })` 打开已注册或已加载的文档；`openMarkdown(title, markdown[, theme])` 打开由脚本传入的 Markdown。

## 宿主绑定

以下调用复用 [KubeJS 第一段脚本](markup:kubejs) 中的 `kjs:hello`，也可以换成现有文档 ID。请安装对应 Mod，并按[宿主绑定指南](markup:hosts)找出实际的任务或页面 ID：

```js
Mcmc.bindFtbQuest('7A3F1B2C9E4D8012', 'kjs:hello', 'markup:dark_host', 280)
Mcmc.bindPatchouli('my_pack:weapons/frost_blade#0', 'kjs:hello', 'markup:vanilla', false)
Mcmc.bindGuideMe('my_pack:weapons/frost_blade.md', 'kjs:hello', 'markup:dark_host')
```

三种方法都支持 `(hostKey, docId)` 简写。完整参数中的 `width` 是 FTB Quests 的首选宽度；Patchouli 的最后一个布尔值控制跨双页。移除用 `unbindFtbQuest`、`unbindPatchouli` 或 `unbindGuideMe`，传入同一个 `hostKey`。

## 查询与诊断

- `listDocuments()`、`listThemes()`、`listIcons()` 返回当前可用 ID 或名称列表，不接收筛选参数。
- `check(docId)` 返回 `found`、`document`、`diagnostics`。找到时还返回 `ok`，只有诊断列表为空才为 `true`。每条诊断包含 `severity`、`code`、`message`、`line`、`column`。
- `inspectTooltip(stack)` 返回 `bound`、`documentFound`；命中时还提供 `item`、`document`、`source`、`theme`、`mode`、`width`、`requireShift`、`shiftHint` 和 `diagnosticsCount`。`bound: true` 且 `documentFound: false` 表示绑定命中，但客户端没有加载该文档。
