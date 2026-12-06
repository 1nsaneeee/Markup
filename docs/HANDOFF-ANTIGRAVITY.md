# MCMC 交接 · Antigravity

> 以下是 `468e22c` 的审计交接，描述的是当时的状态。此后已开始实施 Tooltip 回退、真实物品数据、模板和渲染边界修复；当前用法以 [README](../README.md#编写文档和物品提示框) 为准。

## 产品目标

MCMC（MinecraftMarkCapability）要成为**玩家可编写的游戏文字呈现层**。玩家可以用 Markdown 和受控的类 XML 标签写攻略、任务说明、Tooltip、属性卡和技能说明，再绑定到特定的游戏显示位置。这些内容应该能复用术语、主题、数据和片段。

按显示位置接管：物品名、按钮、短标题优先保留原生文字结构和交互；支持测量的位置可以用富行内内容；书页、任务正文和独立阅读界面可以用完整文档。不要从全局拦截字体绘制入手。显示层可以读取真实游戏数据、也允许作者写自己的说明；改变实际属性或技能行为是另一件事。

## 接手基线

- 审计基线：`468e22c`；Minecraft 1.21.1 / NeoForge / Java 21。先检查当前 `HEAD` 和工作树，避免重复已完成的修改。
- `0fd67e9` 已新增 `<StatList>` / `<Stats>`，复用 `Flex` / `Grid`；早期 `compileMarkdownBlocks` 编译问题已修复。
- `468e22c` 已把示例绑定移到 [`examples/config/mcmc/bindings/tooltips.json`](../examples/config/mcmc/bindings/tooltips.json)。已检查发行 JAR：附带示例文档，不含自动生效的 Tooltip 绑定。示例中的高炉产出、钻石剑技能只是演示文案。
- 基线已执行 `.\gradlew.bat build --no-daemon --offline`，30 项测试全过。未启动图形客户端，未验证实际联动界面或帧时。本次交接只新增此文档。
- 保留小型 IR、独立阅读入口，以及 FTB Quests / Patchouli / GuideME 等可选宿主；JEI / EMI 可以继续增强同一个 `<Recipe>`。核心参见 [立项文档](IDEA-v1.0.md) 和 [兼容路线图](COMPATIBILITY-ROADMAP.md)。

## 建议先做：让物品 Tooltip 可靠接管

**现状：** [`ItemTooltipTakeoverHandler`](../src/main/java/io/github/_1nsaneeee/mcmc/render/tooltip/ItemTooltipTakeoverHandler.java#L34) 根据物品 ID 找绑定。`replace` 在 `loadDocument` 返回对象后直接清空已收集的条目，空文档或全部标签被忽略的文档也会触发。Shift 提示在目标文档加载前添加。另一个已确认的问题是：[`ItemTooltipBindings`](../src/main/java/io/github/_1nsaneeee/mcmc/resource/ItemTooltipBindings.java#L101) 保存了 `namespace`，接管时却只传裸 `resourceId`，而 [`loadDocument`](../src/main/java/io/github/_1nsaneeee/mcmc/resource/McmcResourceManager.java#L392) 对裸 ID 默认使用 `mcmc`。布局现在由 [`McmcClientTooltipComponent`](../src/main/java/io/github/_1nsaneeee/mcmc/render/tooltip/McmcClientTooltipComponent.java#L30) 构建，接管决策不掌握布局结果。

**第一批改动建议：**

1. 保持 `append` 默认、`replace` 显式启用和原有 JSON 写法。先解析目标、按宿主约束准备卡片，再改动事件条目。缺资源、零可见内容或准备失败时原样保留条目；没有可用卡片就不提示 Shift。局部错误只要仍有可见内容，继续按现有容错规则处理。对既有的 `replace` 整卡行为保留兼容；后续能识别原版属性行或其他 Mod 的条目时，再提供独立的局部替换模式。
2. 补齐资源引用：显式 `namespace:path` 照常使用；裸引用按绑定命名空间解析。确认 `config/mcmc` 的 `local`、资源包自定义命名空间和已有 `mcmc:` 引用都正确。
3. 先做可重复的回归验证：无绑定、缺失/空白/全未知标签、有效的 `append` 和 `replace`、Shift 按下与未按下，以及同一位置已有其他组件。纯逻辑尽量脱离图形客户端测；启动游戏后再检查物品栏、原生 Tooltip 和一个可选宿主。没有实际跑的组合标记为未验证。

**第一批验收：** 有效绑定能显示，失效绑定不会吞掉原名、属性或其他原有条目；无绑定安装保持原来的显示。重新打包后示例绑定仍不自动触发。先把这一条链路做完，不需要同时重构所有宿主。

## 后续顺序

1. **真实属性 + 作者工作流。** 让 Tooltip 把当前真实物品栈提供给文档，从耐久等容易验证的只读字段开始。作者填写的数值仍可用于攻略和技能说明；显示时区分字面标签与翻译键，按类型格式化数字和单位。验收：两把同 ID、不同耐久的物品共用模板却显示各自的值。提供一个能选择物品、创建绑定草稿、预览并定位错误的入口；先有模板和校验，完整编辑器可后置。
2. **先稳语法，再做复用。** [`DocumentParser`](../src/main/java/io/github/_1nsaneeee/mcmc/document/parser/DocumentParser.java#L493) 会把含行内标签的 Markdown 拼回字符串再切分，已复现包住 `<Item>` 的粗体/链接失效、转义标签被当成真实组件、命名空间标签的块级/行内行为不一致。新 `StatList` 的两列生效，但内容第 6、7 行的诊断都指向容器第 3 行。先保留结构和原始位置，随后实现受控 `<Include>`、类型参数和展开限制；验收同一张机器卡可出现在攻略与 Tooltip，无需新写 Java 标签。
3. **统一资源和能力边界。** 同 ID 修改主题目前会被 [`DocumentView.setTheme`](../src/main/java/io/github/_1nsaneeee/mcmc/render/DocumentView.java#L72) 忽略。资源和主题应按快照版本更新；实例数据和布局缓存要区分生命周期。`External` 目前只认识配方，缺配方时作者的 `<Fallback>` 已在编译阶段丢失；由能力解析阶段决定备用内容，测量与绘制复用同一个已解析对象。文档气泡每帧重排、长卡溢出和 Unicode 字符拆分等也应在常驻 HUD 前解决。
4. **按宿主逐步扩展显示位置。** 物品名、固定文案和任务标题先按稳定 ID / 翻译键覆盖；统一规则需要能解释某条绑定来自哪个包、为什么胜出、如何单独禁用。之后才扩 Action Bar、HUD、Boss Bar、计分板；每处声明尺寸、频率、支持组件和失败回退。聊天、告示牌与署名另外定义来源和接管规则，普通用户文本不会自动被当成 MCMC 文档。
