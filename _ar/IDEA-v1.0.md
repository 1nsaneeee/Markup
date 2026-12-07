# MinecraftMarkCapability (MC) · Project IDEA v1.0

> 状态：立项定稿 / MVP 范围冻结。文档版本 v1.0，不代表 Mod 已达到 1.0 或已经实现。本文整合此前 IDEA 与后续讨论，冲突处以本稿为准。
> 已确认：正式名称、对外品牌、内部技术标识、独立 Core、可选联动、作者无感依赖、容错契约、DUI/Token 优先、静态全局变量与主题、局外编辑优先。
> 实施基线：按本文 MVP 表执行；后续能力保留在路线图，不构成首个可用版本的交付条件。具体接口、文件格式、组件属性和版本选型仍需工程验证。
> 暂定开发环境：Minecraft 1.21.1 / NeoForge / Java 21 / Gradle / IntelliJ IDEA。

## 0. 立项摘要与范围冻结

**一句话定位：** Minecraft 原生、可扩展、数据驱动的声明式文档引擎。MC 为游戏内文档提供 Markdown、语义化组件、原生游戏对象及统一视觉表达；FTB Quests 是首个可选宿主，而不是本体。

> Markdown 定义内容，XML 风格标签定义组件，Token 定义语义，Variable 提供数据，Theme 决定表现。

首个可用版本的成功标准：作者在外部编辑器编写任务文档及共享数据与主题，保存并通过资源重载后，在独立阅读界面或 FTB Quests 中看到正确排版、统一风格、真实物品及基础配方交互；未安装任何第三方 Mod 时 Core 仍能正常工作。

**范围控制：** 不再新增 MVP 功能。优先完成垂直链路与稳定性，而非追求组件数量。JEI 收藏、Ponder 虚拟世界、GuideME 互操作、复杂模板、实时状态绑定、专业编辑器等是保留的后续方向，不得成为 MVP 的隐式依赖。若基础功能确需新机制，应先说明其必要性；不要擅自扩展为通用 GUI 框架、浏览器或脚本平台。

## 1. 产品定位与已确认原则

| 用途 | 最终命名 |
|---|---|
| 完整项目名 | `MinecraftMarkCapability` |
| 对外发布名 / 游戏内显示名 | **MC** |
| 工程标识 / Mod ID | `mcmc` |
| 内置资源命名空间 | `mcmc:` |
| 建议仓库与构建产物 | `mcmc`（或 `MCMC`）；`mcmc-<version>.jar` |
| 配置与内置资源目录 | `config/mcmc/`；`assets/mcmc/` |

名称中的 Mark 是有意保留的品牌概念，同时呼应 Markdown 与广义标记式表达；Capability 强调标签背后的实际游戏能力。MC 是玩家看到的名称，`mcmc` 仅是避免与 Minecraft 混淆的技术标识。原代号 MCMarkup 不再用于新工程。仓库名与 Java 包名属实现细节，尚未实际创建或确定发布占用情况。

MinecraftMarkCapability 是 Minecraft 原生的可扩展声明式文档引擎。Markdown 描述内容结构，XML 风格标签描述游戏原生组件，渲染器负责布局、绘制和交互。不是浏览器、任务系统或配方查询系统。可服务任务书、百科、指南、剧情日志、服务器帮助等宿主。

- 单 Mod 可独立使用，不强制依赖 FTB Quests、JEI、Ponder 或 GuideME；Java 解析库可以随本体打包。
- 第三方 Mod 是可选能力提供者，安装后自动注册组件或增强现有组件。
- 作者只使用标签，不显式声明依赖，不提供 `IfModLoaded` 等底层判断语法。
- 不可用标签有 Fallback 时渲染替代内容，否则忽略整个组件且不占布局空间。局部失败不影响文档。
- 使用真实 ItemStack、游戏字体、资源包纹理及原生模型，而非静态截图替代游戏对象。
- 大力支持 DUI（本项目指 Declarative UI，声明式 UI）和语义 Token 化表达。内容、语义、数据和视觉主题分离；鼓励作者统一定义语义、重复使用，不必逐句手写颜色和样式。
- 以局外文件编辑为主要专业创作工作流；游戏内编辑器优先承担预览、诊断和轻量修改，不以复刻完整 IDE 为目标。
- 支持整合包级全局变量与统一主题。变量绑定是受控数据引用，不执行任意脚本、命令、任意 Java/JavaScript 表达式；保持声明式、可移植、可扩展。

## 2. 作者体验与语法草案（完整愿景）

```md
# 蒸汽时代

制作 <Item id="create:mechanical_press" />，开始机械化生产。

<Callout type="tip">
使用水车提供初始动力。
</Callout>

<Recipe id="minecraft:crafting_table" />

<MaterialList>
    <Item id="minecraft:iron_ingot" count="32" />
    <Item id="create:shaft" count="16" />
</MaterialList>

<Scene height="240" interactive="true">
    <Structure src="modpack:machines/reactor.nbt" />
    <Camera yaw="45" pitch="30" />
    <Fallback>
        <Image src="modpack:machines/reactor.png" />
    </Fallback>
</Scene>
```

上例中的 MaterialList、Scene、Structure、Camera 属后续能力，并非 MVP 必须实现。标签大小写、属性名称、资源 ID 和示例语法均为拟议 API，统一采用 PascalCase 作为当前草案风格。Markdown 内允许行内与块级组件；支持嵌套及标签内部 Markdown。不是把整个 Markdown 当 XML 解析，也不允许任意 HTML。未知标签的子树须保留到能力解析阶段，以便发现 Fallback。

## 3. DUI 优先：语义 Token、变量、主题与局外编辑

### 3.1 产品思想与参考范式

本节确认的方向：鼓励高度 Token 化的文档表达，支持全局变量和统一主题，优先服务外部编辑器。具体文件格式、标签名称、绑定语法、作用域和覆盖规则均为拟议实现，并非已经冻结的公共 API。

参考英雄联盟的技能和装备 Tooltip：用语义标签及数值占位符组织文本，而非每次手动指定颜色。Riot 官方 Data Dragon 文档明确举例了 `scaleAP` 标签与双花括号数值占位符。这能证明其公开文本格式具有数据驱动与语义标记特征，但不据此推断客户端内部 UI 架构或完整主题系统。

MinecraftMarkCapability 不需要模仿 LoL 的具体视觉风格，而应借鉴其稳定的视觉词汇：某种数值、属性、术语、状态或交互在整个整合包中始终具有一致的意义和表现。

### 3.2 五层分离

| 层 | 职责 | 示例 |
|---|---|---|
| Document | 正文与组件组合 | Markdown、Item、Recipe、Scene |
| Semantic Token | 表达游戏含义 | energy、stress、danger、tier |
| Data / Variable | 提供数值与结构化数据 | `pack.reactor.output` |
| Theme | 统一颜色、图标、字体、间距与组件外观 | industrial、arcane、default |
| Renderer | 实际布局、原生绘制和交互 | Font、ItemStack、Tooltip |

区分语义 Token 与设计 Token：`energy` 是语义，`color.energy`、`icon.energy` 是可复用视觉值。术语解释、名称和单位属于语义定义及语言资源，不应由纯视觉主题改变游戏含义。一个 Token 可以渲染为图标、数值、单位、颜色和悬浮解释的组合，而非只有颜色。

### 3.3 拟议文件组织（示例命名空间 `examplepack`）

```text
assets/examplepack/mcmc/
  documents/
    zh_cn/reactor.md
    en_us/reactor.md
  data/
    globals.json
  tokens/
    energy.json
    heat.json
  themes/
    industrial.json
    arcane.json
  templates/
    machine-spec.md
  icons/
    energy.png
    heat.png
```

以上是逻辑资源结构；实际纹理、语言资源、主题选择与资源加载路径须符合目标 MC 版本的 ResourceLocation / ResourceManager 约定。例如图标可位于 `assets/examplepack/textures/mcmc/`，本地化可使用资源包语言 JSON。跨命名空间引用使用资源 ID；同一命名空间按资源包优先级覆盖，不做不可预测的全局文件合并。

### 3.4 变量：数据和文本解耦

`globals.json`（示例数据，不代表任何真实 Mod 机器属性）：

```json
{
  "reactor": {
    "output": 24000,
    "maxTemperature": 900,
    "ironCount": 32,
    "material": "minecraft:iron_ingot"
  }
}
```

正文引用：

```md
# 基础反应堆

<Stat token="examplepack:energy" value="{{ pack.reactor.output }}" />
<Stat token="examplepack:heat" value="{{ pack.reactor.maxTemperature }}" />

需要 <Item id="{{ pack.reactor.material }}"
           count="{{ pack.reactor.ironCount }}" />。

<Token id="examplepack:danger">警告：温度不得超过安全阈值。</Token>
```

`Stat` 负责数值、单位和图标组合，`Token` 负责行内语义表达，`Item` 继续调用真实物品渲染与交互。这些标签名只是示例，允许未来提供更加简洁的 Token 别名。变量解析应产生类型化值，而不是把变量文本拼接回 Markdown/XML 再解析。例如 count 需要非负合法整数，item id 需要合法资源 ID。文本值默认作为文字显示，不能注入新标签、命令或任意交互行为。

建议作用域：

- `pack.*`：当前文档所属整合包命名空间的全局常量；多个文档共享。
- `doc.*`：当前文档私有数据，可通过受控 front matter 或旁路数据文件声明。
- `param.*`：模板参数，作用域只限模板实例。
- `runtime.*`：Core 或已加载联动注册的只读、经过授权的实时数据源，例如玩家任务进度。后续阶段实现；不允许任意反射、任意游戏对象访问或脚本执行。

同名变量由显式作用域消除歧义，不隐式跨整合包查找。未定义变量或类型不匹配时，产生带行列位置的诊断；普通文本可显示中性占位（例如 `?`），影响组件有效性的属性则采用该组件 Fallback 或忽略。语法无效的标签继续遵循通用降级契约。数据值与实际游戏数值不天然同步；需要实时数据时应显式使用有契约的只读数据源，不把手写常量宣称为游戏状态。

### 3.5 语义 Token 与主题

语义定义 `tokens/energy.json`（拟议 schema）：

```json
{
  "kind": "stat",
  "label": "mcmc.examplepack.energy",
  "unit": "FE/t",
  "tooltip": "mcmc.examplepack.energy.tooltip",
  "style": "energy"
}
```

主题 `themes/industrial.json`（拟议 schema）：

```json
{
  "extends": "mcmc:default",
  "colors": {
    "energy": "#E9B65C",
    "heat": "#E87962",
    "danger": "#E16A66"
  },
  "styles": {
    "energy": {"color": "energy", "icon": "examplepack:energy", "bold": true},
    "heat": {"color": "heat", "icon": "examplepack:heat"},
    "danger": {"color": "danger", "bold": true}
  },
  "spacing": {"paragraph": 6, "section": 12},
  "components": {
    "Callout": {"radius": 3, "padding": 6},
    "Recipe": {"slotStyle": "industrial"}
  }
}
```

样式字段受白名单及类型校验，不等于任意 CSS；颜色别名、图标 ID 等由相应注册表解析。MVP 支持默认主题与整合包自定义主题的基本覆盖；多级自定义主题继承及复杂局部覆盖留待后续。若实现继承，需检测继承循环，并对属性合并规则作明确说明。建议默认主题 -> 整合包主题 -> 组件局部受控覆盖；可增加宿主默认主题，优先级须固定。缺失主题样式使用默认可读样式；这与缺少组件标签的 Fallback/忽略机制不同。

所有语义 Token 应可局部出现在 Markdown 文本、表格单元格、Tooltip 等位置。图标、文字、单位和提示保持可理解，不仅依靠颜色区分含义。未知的语义 ID（已知 Token 标签但未定义内容）可以退回到其可读正文；未知组件标签仍遵循 Fallback/忽略规则。鼓励数据驱动注册自定义 Token；作者不需要为 `energy`、`heat` 等新术语编写 Java Mod。避免用语义别名抢占内建组件名称，推荐资源 ID 或命名空间。

同一文档可使用工业、魔法、原版等主题，替换视觉词汇而不需要批量修改正文；物品贴图仍由真实资源包和游戏渲染器提供，不应被主题替换成错误的物品标识。主题还可以扩展到标题、表格、配方槽位、场景边框与 Tooltip 外观，但必须考虑宿主宽度与原生交互兼容性。

### 3.6 模板、复用与局外作者工具

在稳定 Token/变量系统后，支持受控模板组件及参数，复用科技机器说明、任务警告、合成说明等片段。例如（拟议）：

```xml
<Include src="examplepack:machine-spec"
         machine="examplepack:reactor" />
```

模板仅接受声明的参数和可访问资源，不提供任意代码执行；检测 Include 循环、限制展开深度和节点数量。第一版不需要循环、条件逻辑或图灵完备表达式。对真实列表和机器数据可由专用组件直接渲染，之后再评估是否需要受限的数据迭代。

外部 Markdown + JSON 文件是专业工作流中的权威来源；整合包作者可以用 VS Code / IntelliJ IDEA、Git、AI 和批处理工具维护文档。推荐优先提供 JSON Schema、组件/Token/变量的补全元数据、资源重载与错误定位；独立预览与 CLI lint 可后续实现，桌面预览不得冒充真实 Minecraft 模型渲染。游戏内编辑器主要用于文档预览、调试、跳转到源文件、简单修改；不要强制在游戏内编辑全局主题与复杂模板，也不做未经用户确认的双向覆盖。

变量、Token 和主题需要一开始进入 IR、资源管理、布局与缓存设计，但 MVP 只实现必要能力：整合包级静态全局变量、行内 Token / Stat、默认/自定义主题、外部资源读取和诊断。实时绑定、复杂模板、主题高级覆盖和编辑器插件后续逐步补齐。

## 4. Core：独立功能范围

| 组件 | 能力 | 建议阶段 |
|---|---|---|
| Markdown | 标题、段落、粗斜体、删除线、列表、引用、代码、分割线、表格 | MVP |
| Item | ItemStack 图标、数量、原版 Tooltip、注册表 ID、可选 Data Components | MVP |
| Tooltip | 自定义悬浮信息及原版物品提示 | MVP |
| Token / Stat | 语义文本、图标、数值、单位与术语解释 | MVP |
| Variables / Theme | 整合包级静态数据、统一样式、外部资源读取及重载 | MVP |
| Include | 受控模板与参数化片段复用 | 后续 |
| Recipe | 原版工作台有序/无序合成与熔炉基础展示；其他类型通过渲染适配器扩展 | MVP（基础） |
| Image | 本地资源包图片 | MVP |
| Page / Link | 独立阅读界面、文档内部跳转 | MVP |
| Callout | 提示、警告、注意事项；使用基础主题 | MVP（基础） |
| Row / Column / Grid | 基础横向、纵向、网格布局；复杂响应式规则不在 MVP | MVP（基础） |
| MaterialList | 材料与数量展示 | 后续 |
| ModelViewer / Entity | 单物品、方块或实体原生模型旋转预览 | 后续 |
| Tabs / Accordion | 标签页、折叠内容 | 后续 |

Item 支持所有已安装 Mod 注册的物品。Recipe 通过目标版本客户端可访问的配方数据与独立 RecipeRendererRegistry 展示，不依赖 JEI；自定义机器配方没有适配器时降级，不假设能自动绘制。服务端配方同步能力须按 MC 版本验证。独立文档可通过测试入口或阅读界面打开，不要求安装任何宿主 Mod。

## 5. 可选联动与渐进增强（仅 FTB 基础宿主属于 MVP）

| 联动 | 功能 |
|---|---|
| FTB Quests | MVP：接管已启用的任务描述与外部文档引用；后续：Quest 跳转、QuestProgress、任务状态及奖励绑定、轻量编辑 |
| JEI | 物品点击收藏、R 配方、U 用途、批量材料收藏、配方联动 |
| Ponder | 虚拟世界、多方块场景、结构导入、旋转缩放、鼠标拾取、动画和装配 |
| GuideME | 指南跳转、文档互操作、可选布局或场景能力复用（接口待验证） |

同一 Item 标签在纯 Core 中显示图标与 Tooltip；安装 JEI 后自动增强，不需要 JEIItem 标签。默认左键收藏（可配置），避免与拖拽或链接冲突；R/U 在鼠标悬停且输入焦点允许时触发。使用 JEI 公开 API，优先参考 FTB Quests 已有联动。此前讨论提及 JEI 1.21.1 的 19.53.0 Bookmark API，实际依赖版本及接口须重新核对。批量收藏应去重；收藏数量不等于采购清单数量，不能假设 JEI 支持数量累加。无 JEI 时不显示收藏按钮或相关提示。

## 6. 标签解析、注册及降级契约

启动时 Core 与已加载的集成模块向 ComponentRegistry / RendererRegistry / IntegrationRegistry 注册能力。第三方 Mod 可通过公开 API 注册自己的标签、配方渲染器和交互增强器；命名冲突应有确定性规则，建议扩展标签使用命名空间。

| 情况 | 行为 |
|---|---|
| 标签及数据有效 | 正常渲染 |
| 联动存在 | 自动增强 |
| 未注册、缺失物品或能力不可用，有 Fallback | 渲染 Fallback |
| 未注册或不可用，无 Fallback | 忽略整个节点，不占空间 |
| 属性错误或组件异常 | 局部降级并记录诊断 |

普通玩家不显示技术报错；开发者模式和编辑器提供源码行列、错误原因及日志。结构性语法错误应尽可能恢复后续内容；Fallback 也必须通过相同的安全与递归限制。正常组件不渲染 Fallback。依赖检测仅存在于 Java 实现与 Mod 元数据中。

## 7. 文档引擎架构

```text
Markdown + XML-style tags
  -> Parser (AST, source ranges)
  -> Document IR (block / inline / unresolved tags / variable references)
  -> Data resolver (typed values, scope, localization)
  -> Component Registry + semantic tokens + capability resolution / fallback
  -> Theme resolver (semantic style -> visual design tokens)
  -> Layout Engine (measure -> arrange)
  -> Render Tree
  -> GuiGraphics / Font / ItemStack / native models
  -> Hit testing / input routing / tooltip / actions
```

Core 建议优先验证 commonmark-java + GFM 扩展与受控标签解析器；也可研究 GuideME 源码，但不得引入强制 GuideME 运行依赖。不要用正则解析任意嵌套标签。布局负责自动换行、标题缩放、行内基线、列表缩进、表格列宽、滚动裁剪与 GUI scale。组件通过统一测量、布局、绘制和输入协议接入；主题通过语义 Token 与设计 Token 解析，不引入完整 CSS。变量、语义及主题均保留来源信息；数据/样式解析失败不得使整份文档崩溃。

概念接口（不是现有 API）：

```java
interface TagFactory {
    DocumentNode create(TagNode node, CompileContext context);
}
interface DocumentRenderer {
    RenderTree layout(Document document, int width, RenderContext context);
    void draw(RenderTree tree, RenderContext context);
}
```

## 8. Ponder 三维场景设计（后续路线，非 MVP）

### 8.1 虚拟世界而非真实维度

借鉴 PonderLevel / SchematicLevel：客户端内存中的独立虚拟 Level，保存 BlockState、BlockEntity、必要实体和光照数据。无需注册服务器维度、传送玩家、生成区块或保存世界。默认不运行完整机器逻辑，仅执行明确声明的状态变化与动画。

渲染流程：结构资源 -> 虚拟世界 -> 原生方块/方块实体渲染 -> 独立视口 -> 文档布局。视口支持正交相机、拖动旋转、缩放、平移、重置、全屏（建议）、鼠标射线拾取。鼠标选中方块后展示真实 ItemStack Tooltip；JEI 存在时可收藏或查配方。滚轮在视口与文档之间的事件优先级需要明确。

```xml
<Scene width="100%" height="240">
    <World>
        <Block id="minecraft:stone" x="0" y="0" z="0" />
        <Block id="create:shaft" x="0" y="1" z="0" state="axis=x" />
        <Structure src="modpack:machines/reactor.nbt" />
    </World>
    <Camera yaw="45" pitch="30" projection="orthographic" />
    <Controls rotate="true" zoom="true" pan="true" inspect="true" />
</Scene>
```

支持作者在创造模式搭建机器后导出结构 NBT，避免手写坐标。可研究自动材料统计，但 BlockState 到实际建造材料的映射、双方块、流体和机器特殊组件需要适配，不能简单等同于方块数量。

### 8.2 装配与动画（后续）

```xml
<Assembly src="modpack:machines/reactor.nbt">
    <Step layer="0" title="铺设底座" />
    <Step layer="1" title="安装内部组件" />
    <Step layer="2" title="安装端口" />
    <Step layer="3" title="封闭反应堆" />
</Assembly>
```

```xml
<Timeline loop="true">
    <Show layer="0" at="0s" />
    <Show layer="1" at="2s" />
    <Highlight pos="1,2,0" at="4s" />
    <Caption at="4s">在这里安装能源输入端口。</Caption>
</Timeline>
```

支持分层、剖视、隐藏外壳、热点 Annotation、播放暂停、重置与逐步装配。复杂物品搭配可通过 ModelViewer 组合多个模型及变换；实际装备穿戴效果需要实体渲染适配。动画与机器真实运行分离。

### 8.3 复用路线与许可

Ponder 官方仓库此前讨论核对为 MIT；允许 Fork、修改及复用，但分发时保留版权和许可证，第三方依赖及素材另行检查。优先作为可选 Mod 直接调用其能力；若公开接口不足，评估提取虚拟世界、相机、渲染、射线拾取等核心代码，或维护 Fork。任何提取方案不得破坏 Core 独立运行及可选联动约束；若另行内置场景引擎，需重新确认产品范围。

参考入口：PonderLevel、SchematicLevel、PonderScene.renderScene、SceneTransform、rayTraceScene、PonderInstruction、WorldSectionElement。具体签名、可见性和依赖链须按锁定提交验证。Fork 与原版共存时处理 Mod ID、Java 包名、Mixin、资源命名空间和依赖冲突。

普通模型、Block Entity Renderer、动态材质、动画和真实机器 tick 是不同能力层级；不能承诺所有 Mod 机器开箱即用。需要测试深度缓冲、透明材质、光照、渲染状态恢复、视口裁剪和资源释放。不可见场景暂停更新，限制结构大小与同时活跃视口数。

## 9. FTB Quests 宿主集成（MVP 可选宿主）

保留任务树、判定、奖励、团队、权限、可见性、原版任务和存档。仅接管描述文档的加载、解析、排版、展示及后续编辑。

此前源码调研定位 FTB Quests 1.21.1/dev 的 Quest.getRawDescription() 与 ViewQuestPanel.addDescriptionText(Component subtitle)。前者取得当前语言的原始描述列表，后者构建描述 Widget；不同版本签名可能变化。不要从已解析 Component 反向恢复 Markdown。

初版可采用文档 opt-in 标记 `#!mcmc`（仅选择文档格式，不是依赖声明），保留原文空行和缩进；未启用任务走原流程。成功构建 DocumentWidget 后才替换原描述逻辑，失败保留原显示。宿主继续负责任务按钮、奖励和可见性。初期单页 Markdown；原生分页和富文本 JSON 的混合处理需明确。

外部资源可用 `#!mcmc resource=modpack:quests/steam.md`（拟议）。资源包随整合包分发，支持语言回退、资源重载。MVP 可由游戏资源重载或显式刷新触发，不要求监听外部文件实时变化。服务器动态同步需独立受权限控制的协议；不假设自动同步任意文件。保留原编辑存储链路，后续提供轻量源码编辑、实时预览及错误定位。优先支持外部文件编辑、资源引用、补全元数据和热重载；外部文件作为权威来源时避免双向覆盖。

## 10. 工程组织

初版建议一个 Gradle 工程、一个 JAR，内部解耦；稳定后再考虑拆分发布。所有第三方适配均为可选，Core 禁止直接引用适配器私有类型。以下为最终产品的逻辑目录，不要求预先实现所有后续模块。

```text
mcmc/
  api/              # ComponentRegistry, RendererRegistry, IntegrationRegistry
  document/         # AST, IR, parser, layout, source, diagnostics
  data/             # typed values, variable scopes, data providers
  semantic/         # token definitions, localization, stat formatting
  theme/            # design tokens, styles, inheritance
  template/         # optional includes and parameter resolution
  render/           # text, item, recipe, model, clipping
  interaction/      # hit testing, tooltip, input, action routing
  screen/           # DocumentScreen, EditorScreen
  integration/
    ftbquests/      # host adapter, conditional mixins
    jei/            # bookmarks, recipe actions
    ponder/         # virtual scene backend
    guideme/        # optional interoperability
```

NeoForge optional 依赖元数据并不能自动防止 Java 类加载失败。隔离第三方类型引用、静态初始化、事件注册和条件 Mixin；仅在对应 Mod 存在且版本兼容时加载适配器。客户端代码不得在 dedicated server 上加载。构建时可使用 compileOnly 与开发运行配置，最终按实际依赖发布方式核对。

## 11. 冻结后的 MVP、开发路线与验收

### 11.1 MVP 交付清单（冻结）

| 领域 | 首个可用版本必须交付 | 明确延后 |
|---|---|---|
| 文档 | Markdown 基础及表格、XML 风格标签、行内/块级、嵌套、独立阅读界面、内部链接 | 通用 GUI DSL、脚本执行 |
| 原生能力 | ItemStack、Tooltip、基础工作台及熔炉配方、资源图片 | 复杂机器配方、实体与三维模型旋转 |
| 基础布局 | Row、Column、Grid、Callout；固定规则与基础主题 | Tabs、Accordion、高级自适应布局 |
| DUI | 自定义语义 Token / Stat、图标、数值、单位、受控样式 | 高级交互 Token、复杂样式规则 |
| 数据 | pack 作用域静态全局变量、类型检查 | 其他作用域、动态绑定、复杂表达式、模板 |
| 主题 | 默认主题及整合包主题、基础颜色/图标/间距/样式覆盖 | 高级继承、复杂选择器与编辑器 |
| 作者工作流 | 外部文件、资源重载、语言与基础错误定位 | 文件监听式自动热重载、专业游戏内编辑器、VS Code 插件 |
| 扩展 | 基础组件注册契约、内部能力隔离、Fallback/忽略 | 稳定的第三方 API 承诺、完整插件生态 |
| 宿主 | FTB Quests 可选描述渲染与资源引用 | 任务进度、任务状态、奖励及编辑深度绑定 |
| 其他 Mod 联动 | 缺失第三方 Mod 时正常运行 | JEI、Ponder、GuideME 的实际集成功能 |

本文其他章节出现的后续示例是产品愿景，不得反向扩大这张交付清单。配方数据仅限客户端实际可访问、可安全展示的数据；若版本限制导致基础配方无法显示，先验证最小同步或本地读取方案，而非引入强制 JEI 依赖。

### 11.2 开发顺序

| 阶段 | 目标与阶段退出条件 |
|---|---|
| P0 技术探针 | 锁定 Minecraft/Loader/FTB 测试版本、许可证与构建依赖；runClient 独立 Screen 显示文本和 ItemStack；最小 FTB Widget 嵌入；验证客户端基础配方来源。Ponder/GuideME 探针可延后，不阻塞 Core。 |
| 0.1 文档骨架 | Parser、IR、组件注册、布局、绘制和事件基本通路；中英文、滚动、缩放、Fallback 与诊断。 |
| 0.2 Core 纵向闭环 | 原生组件、基础布局、语义 Token、静态全局变量、主题、外部资源读取与重载；纯 Core 可阅读完整示例文档。 |
| 0.3 MVP 宿主验收 | 可选 FTB 描述替换、外部资源引用、原任务回归、联机和缺失依赖测试；完成下列验收后冻结首个可用版本。 |
| 后续 JEI | 点击收藏、R/U、批量收藏、配方与用途增强；不修改原标签。 |
| 后续 Ponder | 虚拟世界、结构导入、相机、拾取、Tooltip、视口裁剪；再扩展装配动画和复杂模型。 |
| 后续生态 | GuideME 互操作、模板、受控实时绑定、高级组件、局外作者工具、公共 API 稳定化。 |

工程发布版本号仅为建议。IDEA v1.0 是设计文档版本，不是发布版本承诺。

### 11.3 MVP 验收样例

作者在局外维护 `globals.json`、语义定义、主题文件与 Markdown：

```md
# 蒸汽时代

制作 <Item id="minecraft:furnace" />，开启你的工业化进程。

<Callout type="tip">
    先准备足够的燃料。
</Callout>

<Recipe id="minecraft:furnace" />

所需材料：<Stat token="examplepack:material" value="{{ pack.furnace.cost }}" />
```

上例使用原版物品，不依赖 Create；`pack.furnace.cost` 为作者定义的静态数据，例如 8，`examplepack:material` 为作者定义的语义 Token，并不自动推导实际配方。基础合成 ID 与具体语法在锁定版本后验证。FTB 任务只需引用该文档；未安装 FTB 仍可通过 Core 独立阅读入口显示。

验收条件：

- [ ] 纯 Core 环境可运行，不需要安装 FTB Quests、JEI、Ponder、GuideME；所有第三方适配缺失时不触发类加载失败。
- [ ] 文档正确呈现标题、段落、列表、表格、行内物品、提示块与基础配方；物品悬停为真实原生 Tooltip。
- [ ] 修改共享变量并重载后，所有引用它的页面更新；主题切换或修改仅影响视觉表现，不改变游戏语义或数值。
- [ ] 缺失/无效组件有 Fallback 时正确降级，无 Fallback 时整节点不占空间；普通玩家无技术错误弹窗，作者可定位源码错误。
- [ ] FTB Quests 中已启用 MC 文档的任务能正确显示；普通任务、判定、奖励、团队、权限、存档仍保持原行为。渲染失败不破坏原描述。
- [ ] GUI scale、窗口尺寸、中英文换行、表格溢出、滚动裁剪、鼠标悬停和资源重载可用；不每帧重新解析文档。
- [ ] 缺失资源、错误属性、未知标签、变量类型错误与不可信输入都不能使客户端崩溃或改变真实游戏状态。
- [ ] 测试纯 Core、Core + FTB、无本 Mod 的原任务环境、客户端/专用服务器预期部署方式；后续集成增加时再扩充组合矩阵。

**交付原则：** 一份完整可用的任务文档比多个孤立的组件 Demo 更重要。首版到此为止；性能与稳定性问题可以修复，新增功能进入后续路线。

## 12. 性能、安全与质量

- 解析缓存包含内容、语言和资源版本；布局缓存增加宽度、字体、主题、变量依赖版本、GUI scale。主题、Token、变量、资源重载、编辑、窗口及语言变化触发必要的失效，避免每帧解析；实时数据变化只刷新相关节点，尺寸不变时无需整体重新布局。
- 变量采用类型校验，文本不重解析为标签；检测模板和主题继承循环，限制展开。只读实时数据源不得绕过宿主权限。
- 受控标签注册与属性校验；禁用任意脚本、命令、网络 URL 加载、任意文件路径、XML DTD 和外部实体。限制文件体积、节点数量、嵌套深度、NBT 解压及场景尺寸。
- 资源 ID 使用命名空间；禁止路径穿越。服务器内容不能触发未经授权的游戏操作；虚拟世界不能修改真实世界或任务进度。
- 测试中文换行、嵌套标签、未知标签、Fallback、缺失物品、空文档、滚动、窄窗口、GUI scale、资源重载、原版任务、隐藏描述、联机与编辑保存。
- 测试多文档引用同一变量、变量类型错误、缺失值、局部作用域、主题切换、主题继承循环、Token 本地化、颜色之外的区分方式、模板循环（后续）和注入防护。
- 后续场景功能验收：测试普通方块、透明方块、Block Entity、多个视口、关闭释放、鼠标坐标变换及 JEI 联动；对不支持的渲染器优雅降级。

## 13. 参考项目与待验证事项

- FTB Quests: https://github.com/FTBTeam/FTB-Quests （1.21.1/dev，Quest.java / ViewQuestPanel.java）
- Ponder: https://github.com/Creators-of-Create/Ponder （虚拟世界、场景、时间轴、MIT 许可）
- JEI: https://github.com/mezz/JustEnoughItems （公开收藏、配方和用途 API）
- GuideME: https://github.com/AppliedEnergistics/GuideME 与 https://guideme.appliedenergistics.org/authoring/ （Markdown、扩展标签、GameScene、ImportStructure、IsometricCamera）
- Riot Developer Portal / Data Dragon: https://developer.riotgames.com/docs/lol （Interpreting Spell Text：语义标签和变量占位符的公开示例，此前调研线索）
- commonmark-java: https://github.com/commonmark/commonmark-java
- shrimpo's questing additions: https://github.com/krewetus/shrimpos-FTBquests-bonuses

本文继承此前讨论和 v0.4 的源码调研线索；定稿过程未重新联网核查源码、许可、依赖版本，也未编译或启动 Minecraft。以上源码符号、库能力与许可均是待锁定提交复核的工程线索，不是本版的测试结果。发布前须核验 Ponder MIT 许可及版权声明、复用依赖及第三方素材许可、FTB 描述入口与数据同步行为、客户端配方来源、JEI 收藏接口、GuideME/Ponder 视口嵌入能力。Minecraft 1.21.1 / NeoForge / Java 21 是建议基线，并未由实机测试确认。具体语法、组件属性和文件布局是拟议实现，不是既有公共 API。

### 最终决策记录

| 决策 | 状态 |
|---|---|
| 完整名称 MinecraftMarkCapability / 发布名 MC / Mod ID 与资源命名空间 mcmc | 用户确认 |
| Mark 而非 Markup；不把项目定义为 Markdown 植入 | 用户确认 |
| Core 独立；FTB Quests、JEI、Ponder、GuideME 为可选联动 | 用户确认 |
| 作者无须判断依赖；不可用标签自动 Fallback 或忽略 | 用户确认 |
| DUI、语义 Token 化、全局变量、统一主题、局外编辑优先 | 用户确认 |
| 停止新增功能，进入立项与工程验证 | 本轮定稿方向 |
| MVP 含基础 FTB 宿主，其他集成留在后续路线 | 沿用上一轮冻结建议，作为本稿实施基线 |
| Java 21 / NeoForge 1.21.1、具体解析器与标签 schema | 建议，待 P0 验证 |

本稿到此封板。后续实施以第 11 节为范围依据，以第 1、3、6 节为核心约束；任何新增能力先进入后续路线，不默认纳入 MVP。


---

## 附录 A：P0 后补充设计决策（0.1 起生效）

1. **渲染载体与交互/Tooltip 正交解耦**：`<Item />` 默认仅为纯物品渲染（无外框、无默认文字、无默认配方绑定）；悬停提示与点击行为作为独立附加层（`<Tooltip>` 组合容器或显式属性语法糖），可挂在任意载体（文字、物品、行内配方等）上。
2. **配方组件双形态与缩放**：`<Recipe id="..." scale="..." />` 同时支持正文块级/行内嵌入与作为 `<Tooltip>` 悬浮气泡内容，宽高与槽位命中按 `scale` 等比缩放；工作台渲染为 3×3 网格，熔炉渲染为原料 + 火焰 + 产物。
3. **默认视觉与查看器定位**：默认主题采用 Minecraft 原版像素风格；`/mcmc` 定位为轻量调试与作者预览壳，产品重心聚焦可嵌入宿主的内容区引擎。
4. **Jade 可选联动（后续路线图）**：在核心渲染层预留可插拔的 `TooltipSurfaceRenderer` 接口；安装 Jade 后替换/提供 Jade 风格 Tooltip 框纳入后续可选联动路线图（与 JEI / Ponder / GuideME 并列）。
5. **配方渐进增强（方案 A）**：Core 保留轻量原版工作台/熔炉渲染（EMI/JEI 风格紧凑原版立体灰板卡片），并抽象出 `RecipeRenderProvider`；安装 JEI 后自动由高优先级 `JeiRecipeRenderProvider` 接管 `<Recipe>`，支持所有 Mod 自定义机器配方与 JEI 原生样式。
6. **字体策略**：默认沿用原生/玩家资源包字体，严格按样式（含粗体）测宽并保持像素字整数倍渲染；`DocumentTheme` 预留可选 `fontId` 以支持整合包通过资源包指定自定义像素字体。
