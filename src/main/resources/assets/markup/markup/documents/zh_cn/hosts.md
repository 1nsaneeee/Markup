[← 快速上手](markup:quickstart) · [KubeGroovy 指南](markup:kubegroovy)

# 绑定任务书与手册

以下示例复用[快速上手](markup:quickstart)里的 `local:hello`，也可以换成你已有的文档 ID。先用 `/markup open local:hello` 确认文档能打开，再选择已安装的宿主。JSON 左侧的键指向宿主里**已有的任务或页面**，右侧是要显示的 Markup 文档。

## FTB Quests：绑定一条任务

进入任务编辑模式，打开目标任务，点右上角的**书本按钮**，搜索并选中 `local:hello`，再点 **绑定到任务**。重新打开任务，描述区域就会显示「熔炉入门」。

手动编辑也可以：把这一行写在目标任务**描述首行**：

```text
#!markup resource=local:hello
```

如果想把绑定放在配置里，从同一个选择器点 **复制 ID**，在 `config/markup/bindings/ftbquests.json` 中把示例键换成复制到的任务 ID：

```json
{
  "quests": {
    "7A3F1B2C9E4D8012": "local:hello"
  }
}
```

使用 JSON 时，已有的 `#!markup` 首行会优先于配置。保存后按 **F3+T**，重新打开任务验证。

## Patchouli：绑定一个条目的指定页（仅 1.21.1）

新建 `config/markup/bindings/patchouli.json`。键的格式是 `条目ID#页索引`。例如，在命名空间为 `my_pack` 的书里，`entries/machines/furnace.json` 对应条目 `my_pack:machines/furnace`，`#0` 是第一页，`#1` 是第二页。

```json
{
  "pages": {
    "my_pack:machines/furnace#0": "local:hello"
  }
}
```

把示例键换成你的条目与页码索引，保存后按 **F3+T**，再打开书里的这一页。**成功标志：** 这一页显示「熔炉入门」，同条目的其他页仍按原样显示。

## GuideME：绑定整页（仅 1.21.1）

新建 `config/markup/bindings/guideme.json`。键是 GuideME 的页面 ID：资源命名空间加上**相对于该手册页面根目录**的文件路径。例如 `my_pack` 命名空间下，手册里的 `machines/furnace.md` 写成 `my_pack:machines/furnace.md`。

```json
{
  "pages": {
    "my_pack:machines/furnace.md": "local:hello"
  }
}
```

把示例键换成你的页面 ID，保存后按 **F3+T**，再点开这个页面。**成功标志：** 手册该页的正文被替换为「熔炉入门」。

如果只想在 GuideME 原生正文里插入一个 Markup 区块，在该原生页面里单独写一行 `<McmcDoc src="local:hello" />`，无需整页绑定。

> 若绑定文件已经存在，把新条目合入原有的 `quests` 或 `pages` 对象，不必替换整个文件。

## 如果页面仍显示原文

先确认 `/markup open local:hello` 能打开，再检查任务 ID、Patchouli 页索引或 GuideME 页面路径。改完配置后按 **F3+T**，并重新打开对应页面。
