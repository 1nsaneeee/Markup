# Markup (`markup`)

Minecraft 原生、可扩展、数据驱动的声明式文档引擎。

- 运行目标：Minecraft 26.1.2 / NeoForge `26.1.2.130` / Java 25（ATM11 `0.16.0-beta`）
- Minecraft 1.21.1 用户可继续使用 [Markup 1.0.0](https://github.com/1nsaneeee/Markup/releases/tag/v1.0.0)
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
  - **可视化选择器（推荐）**：编辑模式下点开任务，点击右上角 `📖` 按钮直接搜索并绑定文档（可选主题/宽度、一键复制 Quest ID 或解绑）。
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
