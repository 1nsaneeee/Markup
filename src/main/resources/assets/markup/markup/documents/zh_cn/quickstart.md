<Row gap="10">
<Image src="markup:textures/gui/markup_icon.png" width="44" height="44" />
<Column gap="2">
# Markup 快速上手

写一页攻略，再给物品加提示卡。

阅读时可在底部点 **主题**，切到 `markup:dark_host` 使用内置字体。

[组件演示](markup:components) · [任务书绑定](markup:hosts) · [KubeGroovy 指南](markup:kubegroovy)
</Column>
</Row>

用 `/markup browse` 搜标题、ID 或正文。选中章节按 Enter 直达，按 Esc 返回目录。发布前按 F3+T，再用 `/markup check-all` 检查当前语言的文档、模板和绑定。

## 1. 打开自己的第一份文档

<Box bg="callout.info.bg" border="table.border" pad="6">
## 熔炉入门

<Item id="minecraft:furnace" slot="true" tooltip="item" /> 悬停图标查看物品说明。
</Box>

保存为 `config/markup/documents/hello.md`（UTF-8）：

```markdown
# 熔炉入门

<Item id="minecraft:furnace" slot="true" tooltip="item" /> 悬停图标查看物品说明。
```

在游戏里按 **F3+T**，然后运行：

```mcfunction
/markup open local:hello
```

`local:` 表示本地配置，后面写相对于 `documents/` 的路径，不带 `.md`。

在 `config/markup/client.json` 中设置 `"livePreview": true`，按一次 **F3+T**。之后保存本地正文或模板，当前任务、手册、物品提示和独立页会自动更新。独立页可按 **F5** 单次刷新，点顶部提示查看错误位置。

## 2. 给熔炉加一张提示卡

<Box bg="callout.info.bg" border="table.border" pad="6">
<Icon name="heat" color="heat" /> **烧炼提示** · 放入原料和燃料。
</Box>

保存为 `config/markup/documents/furnace_tip.md`：

```markdown
<Icon name="heat" color="heat" /> **烧炼提示** · 放入原料和燃料。
```

保存为 `config/markup/bindings/tooltips.json`。若文件已存在，把条目合入 `items`：

```json
{
  "items": {
    "minecraft:furnace": { "resource": "local:furnace_tip", "mode": "append" }
  }
}
```

按 **F3+T**，在背包里悬停熔炉。原版名称下方应多一行烧炼提示。

## 接着做什么

- [组件演示](markup:components)：看效果、复制源码。
- [宿主绑定](markup:hosts)：把攻略放进任务书或手册。
- [KubeGroovy](markup:kubegroovy)：绑定指定物品、变量和点击动作。

## 排错速查

| 现象 | 检查 |
| --- | --- |
| 找不到 `local:hello` | 用 `/markup list local:` 查实际 ID；确认文件位于当前实例、后缀是 `.md`，并已按 F3+T。 |
| 页面出现诊断 | 用 `/markup check local:hello` 查看诊断代码和行列。`item.*` 等物品上下文应在 Tooltip 内检查。 |
| 悬停没有卡片 | 手持目标物品运行 `/markup tooltip`；核对绑定键、文档 ID 和 `requireShift` 设置。 |

手持物品运行 `/markup tooltip draft <name>` 可以生成草稿和绑定条目。命令不会覆盖文件或自动绑定。
