[← KubeJS 接口](markup:kubejs) · [诊断与查询](markup:kubejs/interaction)

# 物品 Tooltip 与实例打标

## 按实例：只给标记过的剑加卡片

保存为 `kubejs/client_scripts/markup_frost_blade.js`：

```js
Mcmc.registerDocument('kjs:frost_blade', [
  '<Item self="true" /> **霜刃**',
  '',
  '<Stat icon="star" value="{{ custom.tier }}" />'
].join('\n'))

Mcmc.addItemVariables(stack => ({
  'custom.tier': stack.isEnchanted() ? '已觉醒' : '未觉醒'
}))

Mcmc.bindInstance('frost_blade', {
  resource: 'kjs:frost_blade',
  mode: 'append',
  requireShift: true
})
```

按 **F3+T**。在有 `/give` 权限的世界运行下方命令，悬停在得到的剑上并按 **Shift**；普通钻石剑不受这条规则影响。

```mcfunction
/give @s minecraft:diamond_sword[minecraft:custom_data={mcmc_id:"frost_blade"}]
```

## 换一种匹配

保留上面的 `registerDocument` 和 `addItemVariables`，只把 `bindInstance(...)` 换成下面任意一条。保存后按 **F3+T**，再悬停检查。

**精确物品 ID**：任意钻石剑都能命中；试一把没有 `mcmc_id` 的普通钻石剑。

```js
Mcmc.bindItem('minecraft:diamond_sword', 'kjs:frost_blade')
```

**物品标签**：试一把铁剑，再试一把铁斧；只有铁剑命中此规则。

```js
Mcmc.bindTag('#minecraft:swords', 'kjs:frost_blade')
```

**动态条件**：悬停任意附魔物品，会追加卡片；未附魔物品不命中。

```js
Mcmc.bindWhen(stack => stack.isEnchanted(), { resource: 'kjs:frost_blade', mode: 'append' })
```

## 参数与优先级

- **参数**：`bindItem`、`bindTag`、`bindInstance` 均接受 `(key, docId)`、`(key, docId, mode, width)` 或 `(key, options)`；`bindWhen` 接受 `(predicate, options)` 或 `(predicate, docId, mode, width)`。
- **选项**：`resource`（也接受 `document`、`doc`）、`mode`、`theme`（默认 `markup:dark_host`）、`width`（默认 `216`，限制在 `120`–`360`）、`requireShift`（默认 `false`，也接受 `shift`）、`shiftHint`。
- **模式**：`append` 追加到原版提示框，`replace` 整体替换，`replace_attributes` 只替换原版属性段。省略 `mode` 时，`bindTag` 默认 `replace_attributes`；其余三种默认 `replace`。JSON 绑定默认 `append`。
- **优先级**：物品直接挂载的文档 → `bindWhen`（首个匹配）→ 实例 ID → 精确物品 ID → 物品标签。同一层级先看运行时规则，再看 JSON。
- **移除**：`unbindItem(itemId)`、`unbindTag(tagId)`、`unbindInstance(instanceId)`；`bindWhen` 通过返回的句柄撤销。

## 在发放物品时写入标记

以下方法都修改传入的 `ItemStack` 并返回同一个对象。`tagInstance` 写入 `custom_data.mcmc_id`，供 `bindInstance` 或 JSON 的 `id:frost_blade` 匹配；多个物品栈可以共享这个标记。`attachDocument` 直接写入文档 ID 和提示框设置，客户端仍需加载该文档。

```js
// stack 是你将要发放的 ItemStack
Mcmc.tagInstance(stack, 'frost_blade')
// 或直接挂载，不需要另建绑定：
// Mcmc.attachDocument(stack, { resource: 'kjs:frost_blade', mode: 'append' })
```

清除用 `untagInstance(stack)` 或 `detachDocument(stack)`；后者保留 `mcmc_id`。`attachDocument` 也接受 `(stack, docId, mode, width)`。
