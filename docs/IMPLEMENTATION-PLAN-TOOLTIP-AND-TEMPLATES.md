# MCMC 实施计划：物品实例 Tooltip、属性数据化与模板复用

- **适用仓库**：`E:\Project\manyIdeas\mcmc`（分支 `main`，基准提交 `280fafb`）
- **运行基线**：Minecraft `1.21.1` / NeoForge `21.1.268` / Java `21` / Gradle `9.2.1`
- **参考前文**：[IDEA-v1.0.md](IDEA-v1.0.md)、[COMPATIBILITY-ROADMAP.md](COMPATIBILITY-ROADMAP.md)、[HANDOFF-ANTIGRAVITY.md](HANDOFF-ANTIGRAVITY.md)
- **执行定位**：本文档面向编码执行 Agent。请严格按 **Stage 1 → Stage 2 → Stage 3** 顺序逐阶段实施与验收，**每完成一个 Stage 必须通过离线编译与单测再推进下一阶段**。

---

## 0. 全局不可违背约束

1. **纯 Core 零可选依赖**：`src/main/java` 中非 `integration/*` 与 `mixin/*` 目录严禁引用任何第三方 Mod 类（FTB Quests / JEI / EMI / Patchouli / GuideME / Ponder）。
2. **正式 JAR 零演示污染**：`src/main/resources/` 仅保留 `mcmc.mixins.json` 与 `assets/mcmc/lang/*.json`。任何示例文档、演示绑定、演示模板必须放在 `examples/config/mcmc/`（外部挂载），禁止放回 `src/main/resources/`。
3. **原子 IR 保持最小**：布局原语仍保持 `Flow / Box / Flex / Grid / External / Empty`，叶原语保持 `TextSpan / Item / Graphic / External`。禁止为特定游戏业务（如 `<WeaponCard>`、`<AttackStat>`）新增硬编码 IR 节点或 Java 专属标签。
4. **最小改动半径**：每个 Stage 只改动完成该阶段目标所需的文件；不要顺手重构无关模块；不要执行 `git push` 或修改 `local.properties`。
5. **标准离线验证命令**：
   - 全可选 Mod 组合：`.\gradlew.bat compileJava test --no-daemon --offline -PwithAll`
   - 纯 Core 组合：`.\gradlew.bat compileJava test --no-daemon --offline`

---

## Stage 1 · 物品 Tooltip 可靠接管（地基修复）

### 1.1 目标
解决 [HANDOFF-ANTIGRAVITY.md](HANDOFF-ANTIGRAVITY.md) 指出的 4 个真实隐患，确保任何失效/空/缺资源的 Tooltip 绑定**绝不吞掉原版物品名、附魔或其他 Mod 说明**，也不输出无效的 Shift 提示。

### 1.2 允许改动范围
- `src/main/java/io/github/_1nsaneeee/mcmc/resource/McmcResourceManager.java`
- `src/main/java/io/github/_1nsaneeee/mcmc/render/tooltip/McmcTooltipData.java`
- `src/main/java/io/github/_1nsaneeee/mcmc/render/tooltip/McmcClientTooltipComponent.java`
- `src/main/java/io/github/_1nsaneeee/mcmc/render/tooltip/ItemTooltipTakeoverHandler.java`
- 新增纯逻辑决策类（如 `src/main/java/io/github/_1nsaneeee/mcmc/render/tooltip/ItemTooltipTakeoverPlanner.java`）
- 新增单元测试 `src/test/java/io/github/_1nsaneeee/mcmc/render/tooltip/ItemTooltipTakeoverPlannerTest.java`

### 1.3 技术设计
1. **补齐裸资源 ID 命名空间解析**：
   - 在 `McmcResourceManager` 中新增重载 `public Optional<Document> loadDocument(String documentId, String defaultNamespace)`；原有 `loadDocument(String documentId)` 委托给 `loadDocument(documentId, "mcmc")`。
   - 若 `documentId` 含 `:`（显式 `ns:path`），按显式命名空间解析；若为裸 `path`（如 `"tooltip_sword"`），使用传入的 `defaultNamespace`（非空时，否则回退 `"mcmc"`）。
   - `ItemTooltipTakeoverHandler` 调用 `loadDocument(binding.resourceId(), binding.namespace())`。
2. **先准备并校验可见内容，再决定是否改动 Tooltip**：
   - 将 `RenderTree` 布局与缓存提升为可复用工具方法（由 `ItemTooltipTakeoverHandler` 预先获取并传给 `McmcTooltipData`，`McmcClientTooltipComponent` 直接复用已解析的 `RenderTree`，避免重复计算）。
   - 定义可见性判定：`tree != null && !tree.ops().isEmpty() && tree.totalHeight() > 0`。
   - 决策顺序（抽入纯 Java `ItemTooltipTakeoverPlanner`，不依赖 MC 运行时即可单测）：
     1. 无匹配绑定 → `PASS_THROUGH`（原样保留）。
     2. 加载文档失败、文档为空、全未知标签导致无可见 `DrawOp`、或布局异常 → `PASS_THROUGH`（原样保留，绝不清空原条目，也不显示 Shift 提示）。
     3. 确认存在有效可见卡片后：
        - 若 `binding.requireShift() && !shiftDown` → `APPEND_SHIFT_HINT`（仅追加提示行，保留原条目）。
        - 若 `binding.mode() == REPLACE` → `REPLACE_WITH_CARD`。
        - 若 `binding.mode() == APPEND` → `APPEND_CARD`。
3. **兼容既有配置**：保留 `tooltips.json` 现有字段（`defaults`、`items`、`mode: "append"|"replace"`、`width`、`requireShift`、`shiftHint`）完全兼容。

### 1.4 验收标准
- 新增纯 JUnit 测试覆盖：
  1. 无绑定 → 透传；
  2. 缺失文档 / 空白文档 / 全未注册标签文档 → 透传且不吞原条目、不显示 Shift 提示；
  3. 裸 `resource` ID 正确按绑定 `namespace`（含 `local` 与自定义命名空间）解析，显式 `ns:path` 不受覆盖；
  4. 有效文档的 `append`、`replace`、Shift 按下与未按下、以及与列表中已有其他组件共存。
- 纯 Core 与 `-PwithAll` 离线编译和全部单元测试通过。

---

## Stage 2 · 真实物品实例、只读属性条目、Tag 绑定与属性段局部替换

### 2.1 目标与核心验收场景
跑通以下端到端验收场景，**且不新增任何业务专用原子（如 `<WeaponCard>`）**：
> **两把同 ID（如 `minecraft:diamond_sword`）、不同耐久、不同附魔、不同主手属性修饰符的剑，共用同一份局外编写的模板；悬停时各自正确显示自己的图标（含附魔光效与耐久条）、实际耐久、实际主手属性修饰值，且其他 Mod 附加的说明行完整保留。**

### 2.2 已核实的 MC 1.21.1 / NeoForge `21.1.268` 真实 API
- 跳过原版属性段（**零中英文文案匹配**）：
  - `net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent`
    - `ItemStack getStack()`
    - `void setSkipAll(boolean)`
    - `void skipId(ResourceLocation)`
- 枚举真实属性修饰符：
  - `ItemStack.forEachModifier(EquipmentSlotGroup slotGroup, BiConsumer<Holder<Attribute>, AttributeModifier> action)`
  - `ItemStack.getDamageValue()` / `ItemStack.getMaxDamage()` / `ItemStack.getCount()` / `ItemStack.getHoverName()`
- 物品标签匹配：
  - `TagKey<Item> tagKey = TagKey.create(Registries.ITEM, ResourceLocation.parse(tagId));`
  - `stack.is(tagKey)`

### 2.3 允许改动范围
- 上下文与变量：
  - `src/main/java/io/github/_1nsaneeee/mcmc/data/VariableStore.java`（或新增只读运行时上下文 `RuntimeVariableContext`，不破坏静态 `pack.*` 严格命名空间隔离）
  - 新增 `src/main/java/io/github/_1nsaneeee/mcmc/data/ItemContextData.java`（纯数据模型：封装 `id`, `name`, `count`, `damage`, `maxDamage`, `durability`, `durabilityPercent` 及只读 `List<ModifierEntry>`）
- 真实物品实例渲染：
  - `src/main/java/io/github/_1nsaneeee/mcmc/document/ir/InlineNode.java`（为 `InlineNode.Item` 增加布尔标记或使用约定标识如 `self` 表示渲染上下文物品实例）
  - `src/main/java/io/github/_1nsaneeee/mcmc/document/parser/BuiltinComponents.java`（支持 `<Item self="true" />` 或 `<Item id="@self" />`）
  - `src/main/java/io/github/_1nsaneeee/mcmc/document/layout/RenderTree.java` & `DocumentLayoutEngine.java`
  - `src/main/java/io/github/_1nsaneeee/mcmc/render/DocumentView.java` & `McmcClientTooltipComponent.java`（渲染期透传当前 `ItemStack` 实例，遇到 `self` 时直接调用 `graphics.renderItem(contextStack, ...)` 与 `renderItemDecorations(...)`，保留附魔光效、耐久条与真实外观）
- 只读属性修饰符数据展开：
  - 在 `BuiltinComponents` 注册受控块级数据展开组件（例如 `<ItemModifiers slot="mainhand" />` 或受控 `<ForEach source="item.modifiers" slot="mainhand">`），将 `ItemContextData.modifiers()` 展开为紧凑的原子 `Flex` / `Flow` 行（直接复用 `<StatList>` 风格的排版，无圆点）。
  - 每条 `ModifierEntry` 明确携带：`attributeId`、`displayKey`（区分翻译键与字面量）、`slotGroup`、`amount`、`operation`（`ADD_VALUE` / `ADD_MULTIPLIED_BASE` / `ADD_MULTIPLIED_TOTAL`）、`isModifierValue = true`（严格标注为装备修饰值，不与玩家最终计算值混淆）。
- Tag 绑定与属性段局部替换：
  - `src/main/java/io/github/_1nsaneeee/mcmc/resource/ItemTooltipBindings.java`：
    - `items` 下支持 `"#namespace:tag_path"`（如 `"#minecraft:swords"`）；解析优先级：**精确物品 ID > 物品 Tag**（同级按确定顺序，禁止未定义随机顺序）。
    - `Mode` 新增 `REPLACE_ATTRIBUTES`（JSON 值 `"replace_attributes"`）。
  - `src/main/java/io/github/_1nsaneeee/mcmc/render/tooltip/ItemTooltipTakeoverHandler.java` & `McmcClient.java`：
    - 注册监听 `GatherSkippedAttributeTooltipsEvent`：仅当命中 `REPLACE_ATTRIBUTES` 且经 Stage 1 规划器确认**存在有效可见卡片**（且满足 Shift 条件）时，调用 `event.setSkipAll(true)` 跳过原版属性段。
    - 在 `RenderTooltipEvent.GatherComponents` 中将 MCMC 属性卡片追加进 `event.getTooltipElements()`，**绝不清空其他 Mod 附加的说明条目，也绝不靠字符串匹配中英文文案删行**。
- 外部示例更新：
  - 在 `examples/config/mcmc/` 中补充一份 `#minecraft:swords` 共用模板示例（使用 `<Item self="true" />`、`{{ item.durability }}/{{ item.maxDamage }}` 与主手修饰符列表），不放进 `src/main/resources/`。

### 2.4 缓存与生命周期要求
- 含动态物品上下文（`item.*` 或修饰符）的文档不得误用无实例区分的静态缓存键：
  - 区分**模板源码缓存**（按 `reloadGeneration + lang + docId`）与**实例渲染缓存**（按轻量指纹 `reloadGeneration + itemId + damage + count + modifiersHash + width + themeId`，使用有界 LRU/上限如 128 条，防止内存泄漏）。

### 2.5 验收标准
- 单元测试覆盖：
  1. 两把同 ID、不同 `damage` 与不同 `ModifierEntry` 的 `ItemContextData` 共用同一份模板编译后，各自输出对应的耐久与修饰符数值；
  2. `ItemTooltipBindings` 精确 ID 覆盖 `#tag` 的优先级测试；
  3. `REPLACE_ATTRIBUTES` 在有效/失效/未按 Shift 三种状态下对 `shouldSkipVanillaAttributes` 的判定测试。
- 实机验收（标注若未启动图形客户端则记为“待实机验证”）：两把不同耐久/附魔/属性的钻石剑悬停各自显示正确图标、耐久、主手修饰值，且其他 Mod 说明保留。

---

## Stage 3 · 语法加固、`<Include>` 模板复用与同步组件清单

### 3.1 目标
按 [HANDOFF-ANTIGRAVITY.md](HANDOFF-ANTIGRAVITY.md) 与产品共识，先修复 `DocumentParser` 已知语法边界缺陷，再落地受控 `<Include>` 参数化模板复用与机器可读组件清单，让作者能用同一套模板在攻略、任务与 Tooltip 间复用。

### 3.2 允许改动范围
- `src/main/java/io/github/_1nsaneeee/mcmc/document/parser/DocumentParser.java`
- `src/main/java/io/github/_1nsaneeee/mcmc/document/parser/ControlledTagParser.java`
- `src/main/java/io/github/_1nsaneeee/mcmc/document/parser/BuiltinComponents.java`
- `src/main/java/io/github/_1nsaneeee/mcmc/render/DocumentView.java`（修复 `setTheme` 同 ID 热重载忽略问题 + 气泡布局缓存）
- `src/main/java/io/github/_1nsaneeee/mcmc/api/ComponentRegistry.java`（补充元数据描述以导出清单）
- `src/test/java/io/github/_1nsaneeee/mcmc/document/parser/`（回归单测）
- `docs/COMPONENT-SCHEMA.md` 或 `examples/schema/components.json`（与实现同步的清单）

### 3.3 技术设计
1. **语法与诊断加固**：
   - 修复 `DocumentParser` 中含行内标签被粗体 `**...**` 或链接包裹时样式丢失的问题；
   - 修复转义标签（如 `\<Item ... />`）被误解析为真实组件的问题；
   - 修复 `<StatList>` 内部多行诊断的 `baseLine` 偏移，确保第 N 行的错误指向源文件真实行号而非容器首行；
   - 修复 `DocumentView.setTheme(DocumentTheme)`：当同 ID 主题在 `F3+T` 热重载后内容改变时（对比主题内容或 `reloadGeneration`），正确失效 `cachedTree`。
2. **受控 `<Include>` 模板复用**：
   - 语法：`<Include src="local:partials/stat_row" label="攻击力" value="7" />`（裸路径同样尊重当前文档命名空间）。
   - 安全与确定性限制：最大嵌套深度（如 `4`）、循环引用检测（报 `Diagnostic` 并降级，不栈溢出）、仅支持声明式参数替换（不引入脚本/表达式求值）。
   - 验证：同一份机器/属性卡片段可同时在普通攻略文档与物品 Tooltip 中通过 `<Include>` 复用，无需新增 Java 标签。
3. **同步组件与预设清单**：
   - 在 `ComponentRegistry` 为已注册标签与属性维护简明元数据（名称、作用域 block/inline/property、支持属性与类型、默认值），并提供单测校验清单与代码注册表同步，供 VS Code / Agent 使用。

### 3.4 验收标准
- 新增 JUnit 回归测试覆盖：
  1. `**<Item id="minecraft:furnace" /> 粗体文字**` 与转义标签 `\<Item id="minecraft:furnace" />`；
  2. `<StatList>` 内第 2/3 行错误诊断指向精确行号；
  3. `<Include>` 参数展开、跨文档复用、循环引用与超深嵌套诊断保护；
  4. 同 ID 主题热重载后 `DocumentView` 正确失效缓存。
- 全量离线编译与单元测试（纯 Core 与 `-PwithAll`）全部通过。

---

## 交付与汇报格式要求（给执行 Agent）

每完成一个 Stage 后，请向指挥者汇报：
1. 实际修改与新增的文件清单（含关键类/方法）；
2. 实际执行的验证命令与结果（区分已通过的单测与尚未运行的图形客户端验证）；
3. 是否存在未决风险、偏差或需要调整下一阶段设计的新发现；
4. **不要擅自 `git push`**；仅在用户或指挥者确认后提交本 Stage 的 Conventional Commit。
