# Markup (`markup`)

Minecraft 原生、可扩展、数据驱动的声明式文档引擎。

- 运行目标：Minecraft 26.1.2 / NeoForge `26.1.2.130` / Java 25（ATM11 `0.16.0-beta`）
- Markup `1.1.0` 提供两个独立构建。请按游戏版本选择 `markup-1.1.0-26.1.2.jar` 或 `markup-1.1.0-1.21.1.jar`。
- 开源协议：MIT

## 整合包作者文档

- **第一次写文档**：游戏内运行 `/markup quickstart`，跟着做一份攻略和一张物品提示卡。[简体中文](src/main/resources/assets/markup/markup/documents/zh_cn/quickstart.md) · [English](src/main/resources/assets/markup/markup/documents/en_us/quickstart.md)
- **试用组件**：运行 `/markup open markup:components`，体验可点击、可悬停或随主题变化的示例，并复制源码。[简体中文](src/main/resources/assets/markup/markup/documents/zh_cn/components.md) · [English](src/main/resources/assets/markup/markup/documents/en_us/components.md) · [完整标签与属性清单](examples/schema/components.json)
- **绑定任务书**：运行 `/markup open markup:hosts`，查看 FTB Quests 配置，或试用 [ATM11 的 AE2 任务示例](examples/atm11)。
- **接入 KubeGroovy**：运行 `/markup kubegroovy`，从使用 `$Mcmc` 的第一段客户端脚本开始。[简体中文](src/main/resources/assets/markup/markup/documents/zh_cn/kubegroovy.md) · [English](src/main/resources/assets/markup/markup/documents/en_us/kubegroovy.md) · [示例脚本](examples/kubegroovy/client_scripts/markup_demo.groovy)
- **接入 KubeJS**：运行 `/markup kubejs`，脚本里使用全局 `Mcmc` 对象。[简体中文](src/main/resources/assets/markup/markup/documents/zh_cn/kubejs.md) · [English](src/main/resources/assets/markup/markup/documents/en_us/kubejs.md) · [示例脚本](examples/kubejs/client_scripts)

更多可复制的示例：[本地配置](examples/config/markup)。EMI 暂时还没有 Minecraft 26.1.x 构建，EMI 适配继续留在 1.21.1 版；Patchouli、GuideME、KubeJS 与 KubeGroovy 均已适配 26.1.2。

在实例的 `config/markup/client.json` 中可以独立设置配色和字体。改完按 **F3+T**，保留原有的其他配置项。

- `defaultTheme`：例如 `markup:vanilla` 或 `markup:dark_host`。文档显式指定的主题优先；不设置则沿用场景默认主题。
- `defaultFont`：默认 `minecraft:default`，跟随游戏与玩家资源包。可选 `markup:editor`（内置等宽）或 `theme`（采用当前主题的字体）。
- 自带字体：把 `.ttf` 放进 `config/markup/fonts/`，设置 `"defaultFont": "local:你的字体.ttf"`。不读系统字体。文件缺失、无效或缺少字形时用 Minecraft 字体。
- `"showQuickstartHint": false` 可关闭进世界提示。

从 1.21.1 迁移时可复用 `config/markup/`、Markdown、KubeJS `.js` 脚本和已有物品标记。KubeGroovy 需要把 `.js` 改写为 `.groovy`，脚本绑定从 `Mcmc` 改为 `$Mcmc`。

## 查找、组合与检查文档

- `/markup browse` 打开独立目录。搜索标题、文档 ID 或正文，用方向键和 Enter 打开章节，Esc 返回并保留查询。目录按已加载资源建立，修改文件后按 **F3+T** 更新索引。
- 独立阅读器支持 `[本页](#基础机器)` 和 `[跨页](local:guide#ore-processing)`。顶层 Markdown 标题转小写，去标点，空白改为 `-`，重名依次追加 `-1`、`-2`。按 Backspace 返回。也可以直接运行 `/markup open local:guide#ore-processing`。
- [组合模板与样式](src/main/resources/assets/markup/markup/documents/zh_cn/components/reuse.md) 介绍 `Slot`、`Fill`、`class`、`ForEach` 和 `Else`。[布局示例](src/main/resources/assets/markup/markup/documents/zh_cn/components/layout.md) 演示对齐、换行和弹性列。
- 发布前按 **F3+T**，再运行 `/markup check-all`。检查当前语言能加载的文档、模板结构和引用、文档链接、标题锚点、物品、配方及已启用的任务书、手册和提示卡绑定。聊天最多列 12 条，完整结果见 `logs/latest.log`。
- 单人世界按内置服务器的完整配方表检查。多人服务器只同步部分配方，未同步的 ID 标为 `UNVERIFIED_RECIPE`，不会误报为缺失。
- 检查使用当前资源快照和无物品的默认上下文。条件分支按实际展开结果检查。带 `INFO` 的动态引用还需在对应物品、任务或世界中核实。宿主绑定检查文档和主题目标，不读取服务器存档。未能加载的配置文件请查资源重载日志。

[产品路线](docs/PRODUCT-PLAN-1.1-1.5.md) · [实施计划](docs/IMPLEMENTATION-PLAN-1.1-1.5.md)

## 开发命令

### 1. 构建与单元测试（纯 Core）

```powershell
.\gradlew.bat build --no-daemon
```

### 2. 启动客户端（纯 Core，无任何第三方 Mod）

```powershell
.\gradlew.bat runClient --no-daemon
```

进入世界后执行 `/markup probe` 打开独立探针，或用 `/markup open <文档ID>` 阅读已加载的文档。若要预览内置示例源码，把 [示例目录](examples/config/markup) 放到客户端 `config/markup/`，按 `F3+T` 后使用 `/markup preview`。示例绑定只在安装示例配置后生效。

### 实时预览

在 [config/markup/client.json](examples/config/markup/client.json) 中加入 `"livePreview": true`，按一次 **F3+T** 读取配置。默认关闭。之后用外部编辑器保存 `config/markup/documents/` 下的 Markdown 或 `config/markup/templates/` 下的引用模板，当前打开的 FTB Quests 任务、Patchouli 手册、GuideME 页面与嵌入块、物品悬停卡和独立阅读页会原位更新。无需切页或重新悬停。

写坏标签或缺少必需模板时，当前页面保留上次成功的画面。可用的 `<Fallback>` 仍按文档声明显示。用 `/markup open local:hello` 或 `/markup tooltip` 打开独立页查看文件、行列与引用链。点顶部提示展开，滚轮或 Page Up / Page Down 翻看详情。即使自动更新关闭，独立页也可按 **F5** 单次刷新。

独立物品预览沿用打开时的物品数据，实际悬停卡使用当前物品。只读取客户端本地文件，不回写任务或同步到服务器。修改开关、主题、变量、预设、绑定或资源包后仍需按 **F3+T**。

探针可验证：
- 中英文混排与自动换行
- 原生 `ItemStack` 渲染与 Hover Tooltip
- 内置 `commonmark-java` (GFM Tables / Strikethrough) 解析
- 不依赖 JEI 的工作台 / 熔炉配方预览（需要服务器通过 NeoForge 同步配方；未同步时使用文档的 `<Fallback>` 或显示不可用）

### 3. 启动客户端（可选联动：FTB Quests / JEI / Patchouli / GuideME / KubeJS / KubeGroovy）

```powershell
# 使用 ATM11 所带的 FTB Quests、JEI 与 KubeGroovy 版本
.\gradlew.bat runClient -PwithAll=true

# 单独开启某个联动（KubeJS 与 KubeGroovy 互斥：KubeGroovy 由 KubeJS 分叉而来，自身声明与 KubeJS 不兼容，同一实例只能二选一）
.\gradlew.bat runClient -PwithPatchouli=true -PwithGuideMe=true -PwithKubeJS=true
```

- **JEI 可选联动**：安装 JEI 后，`<Recipe>` 自动切换为 JEI 原生渲染（支持所有 Mod 自定义机器配方），悬停文档内任意 `<Item>` 或配方槽位支持按 **`R`（配方）/ `U`（用途）/ `A` 或 `Shift+左键`（快捷书签）**（尊重 JEI 改键）。
- **Patchouli 可选宿主**：`markup:document` 自定义页型、`config/markup/bindings/patchouli.json` 零侵入覆盖、`#!markup` 文本标头与 `span="both"` 跨双页；内置演示书用 `/markup patchouli` 打开。
- **GuideME 可选宿主**：`<McmcDoc>` / `<McmcDocument>` 组件级嵌入、`config/markup/bindings/guideme.json` 整页接管、`guideme:` 双向跳转；内置演示指南用 `/markup guideme` 打开。
- **FTB Quests 可选宿主**（均支持 `config/markup/documents/*.md` 直读与资源包，按 `F3+T` 热重载）：
  - **可视化选择器（推荐）**：编辑模式下点开任务，点击右上角 `📖` 按钮直接搜索并绑定文档（可选主题/宽度、复制 Quest ID 或解绑）。绑定会把外部文档头放在原正文前，保留内联头、空行和格式。解除任务级绑定后恢复原文或配置映射。配置文件中的映射需在原文件中移除。
  - **零侵入映射表**：在 `config/markup/bindings/ftbquests.json` 按 Quest ID 批量绑定，不改动 FTB 存档。
  - **手写头部**：任务描述首行写 `#!markup`（内联）或 `#!markup resource=local:guide theme=markup:industrial width=380`。

> 本地代理配置：编辑项目根目录的 `local.properties`（已加入 `.gitignore`，模板见 `local.properties.example`），开启 `proxy.enabled=true` 并填写 `proxy.host` / `proxy.port` 后，直接运行 `.\gradlew.bat runClient` 等命令即自动生效。

## 编写文档和物品提示框

- `/markup check local:guide`：列出文档的诊断、行列与错误代码。
- `/markup tooltip draft sword`：手持物品时创建 `config/markup/documents/sword.md`，并在聊天栏给出绑定条目。草稿不会覆盖已有文件或自动启用绑定。
- `/markup tooltip`：手持已绑定物品时查看生效规则的来源，输出诊断，并以当前物品的数据和绑定主题打开文档预览。

在 `config/markup/bindings/tooltips.json` 中写入例如：

```json
{
  "items": {
    "minecraft:diamond_sword": { "resource": "local:sword", "mode": "append", "requireShift": true },
    "minecraft:blast_furnace": { "enabled": false }
  }
}
```

`append` 是默认模式。`replace` 会在有效卡片准备好后替换已收集的原条目；找不到文档、卡片无可见内容或尺寸过大时保留原版。裸文档 ID 使用绑定的命名空间（本地配置默认 `local`）。资源包绑定使用 `assets/<namespace>/markup/bindings/tooltips.json`；本地配置优先，可以通过 `enabled: false` 禁用单个绑定。不同资源 ID 的包内绑定若匹配同一物品，按资源 ID 排序后取最后一个。

物品提示框可引用 `item.id`、`item.count`，有耐久的物品还支持 `item.damage`、`item.maxDamage`、`item.durability`（剩余耐久）。普通攻略不默认绑定一个物品。`<Stat>` 支持 `label` 字面标签、`labelKey` 翻译键，以及 `format="number"`、`integer`、`percent`；未指定格式时沿用原样显示。

可复用片段放到 `config/markup/templates/` 或 `assets/<namespace>/markup/templates/`。例如 `config/markup/templates/charge.md`：

```xml
<Template params="name:text, charge:number" default-charge="0">
**{{ param.name }}**：<Stat value="{{ param.charge }}" format="percent" />
</Template>
```

在文档中单独一行写 `<Include src="local:charge" name="充电进度" charge="0.75" />`。支持 `text`、`int`、`number`、`bool` 参数，以及把 `pack.*`、`item.*` 或上层 `param.*` 传给参数。`<Include>` 支持 `<Fallback>`；缺资源、类型错误或循环时使用备用内容。片段和绑定均随 `F3+T` 更新。

## 包结构约定

根包名：`io.github._1nsaneeee.mcmc`（因 GitHub ID `1nsaneeee` 以数字开头，按 Java 标识符规范使用 `_1nsaneeee`）。

- `document/`：Markdown / 标签解析与 AST/IR
- `render/`：原生渲染与客户端配方探针
- `screen/`：独立阅读界面
- `client/`：客户端专属入口与命令注册（服务端隔离）
- `integration/`：条件 Mixin 插件与可选联动探测
  - `integration/ftbquests/`：FTB Quests 可选宿主适配（仅 `compileOnly`，无 FTB 时不加载）
