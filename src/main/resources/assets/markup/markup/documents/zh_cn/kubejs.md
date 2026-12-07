[← 快速上手](markup:quickstart) · [组件演示](markup:components)

# Markup KubeJS 接口

Minecraft 1.21.1 · KubeJS `2101.7.2-build.314`。安装 KubeJS 后，Markup 提供全局对象 `Mcmc`。

- [物品 Tooltip 与实例打标](markup:kubejs/tooltips) · 按物品、标签、实例或条件绑定卡片。
- [文档、样式与变量](markup:kubejs/resources) · 注册主题、模板、图标、预设与全局数据。
- [链接、宿主与诊断](markup:kubejs/interaction) · 处理点击、打开界面、绑定任务或页面以及查询状态。

## 第一段脚本：点一下，切换到配方页

<Callout type="info">
**预期效果**：打开「熔炉手册」，点击「查看配方」，便会打开带原版配方的第二页；客户端脚本日志会记录 `recipe`。
</Callout>

把以下整段存为 `kubejs/client_scripts/markup_hello.js`：

```js
Mcmc.registerDocument('kjs:hello', [
  '# 熔炉手册',
  '',
  '[查看配方](markup_demo:recipe)'
].join('\n'))

Mcmc.registerDocument('kjs:hello_recipe', [
  '# 熔炉配方',
  '',
  '<Recipe id="minecraft:furnace" />',
  '',
  '[返回手册](kjs:hello)'
].join('\n'))

Mcmc.onDocLink('kjs:hello', 'markup_demo:', action => {
  console.info('[Markup demo] ' + action)
  if (action === 'recipe') Mcmc.open('kjs:hello_recipe')
})
```

回到世界按 **F3+T**，然后运行：

```mcfunction
/markup open kjs:hello
```

如果页面未找到，先运行 `/markup list kjs:`。列表里没有 `kjs:hello` 时，检查客户端脚本目录和日志；文档已加载但渲染不对时，用 `/markup check kjs:hello` 查看诊断。

## 运行位置与重载

- **`kubejs/client_scripts/`**：可使用完整 `Mcmc` 接口。客户端脚本重载前，Markup 会清理 KubeJS 自己通过注册接口添加的条目；脚本重新执行后再添加。`clearAll()` 可显式清理这些注册项，作用于全部 KubeJS 客户端脚本。
- **`kubejs/server_scripts/`、`kubejs/startup_scripts/`**：只提供 `tagInstance`、`untagInstance`、`attachDocument`、`detachDocument`。服务端脚本重载不会清理客户端注册。
- **撤销句柄**：`register*`、`bind*`、`onLink`、`onDocLink`、`setGlobal` 和 `addItemVariables` 返回 `Runnable`，可用 `handle.run()` 撤销。旧句柄不会删除后来覆盖同一键的注册；重复调用没有额外效果。按键移除可用对应的 `unbind*`、`unregister*` 或 `removeGlobal`。
