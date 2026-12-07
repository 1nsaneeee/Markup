# MCMC 编写与作用域规范（Markdown vs 标签组件）

本文档定义 `MinecraftMarkCapability (mcmc)` 中 **Markdown** 与 **受控 XML 标签组件** 的明确职责边界，防止两者互相侵占导致排版错乱、语义漂移或维护失控。

---

## 1. 核心总原则

> **Markdown 负责“阅读流”，标签负责“结构、数据、交互与游戏对象”。**
> 进入强结构 UI 容器后，Markdown 的块级隐式规则退场，仅保留轻量行内样式。

---

## 2. 作用域划分

### 2.1 Markdown 作用域（阅读流层）

仅用于自然语言文章与长文说明（如独立阅读页、FTB Quests 任务正文、Patchouli / GuideME 攻略）：

- **允许使用的块级语法**：
  - 标题：`#` ~ `###`
  - 自然语言段落与引用：`>`
  - 自然语言条目列表：`- ` / `1. `（仅用于说明文字，**禁止**用于装备属性栏）
  - 数据表格：`| col | col |`
  - 围栏代码块：`` ```sfm `` / `` ```snbt `` / `` ```json `` / `` ```mcfunction ``
- **允许使用的行内语法（全局通用，包括标签容器内）**：
  - `**粗体**`、`*斜体*`、`~~删除线~~`、`` `行内代码` ``、`[文字](目标ID)`
- **明确禁区**：
  - **禁止**用 `- ` 列表凑装备属性条或技能面板（应使用 `<StatList>` / `<ItemModifiers>`）。
  - **禁止**用 `---` 替代卡片内的彩色/带标题/竖向分割线（应使用 `<Separator />`）。
  - **禁止**依赖 Markdown 单换行软折叠或空格缩进控制面板布局。

### 2.2 标签组件作用域（结构、数据与交互层）

标签组件按职责分为四类，均降级到最小原子 IR（`Flow / Box / Flex / Grid / External`）：

| 类别 | 组件 | 职责 | 边界约束 |
| :--- | :--- | :--- | :--- |
| **布局与装饰** | `<Box>`、`<Row>`、`<Column>`、`<Grid>`、`<StatList>`、`<Separator>` | 卡片边框、多栏排布、紧凑属性行、横/竖/带标题分割线 | 不替代普通文章段落；不引入业务专属大标签（如 `<WeaponCard>`） |
| **游戏对象** | `<Item>`、`<Recipe>`、`<Icon>`、`<Image>` | 渲染真实物品（图鉴 `id` 或上下文实例 `self="true"`）、配方与图标 | 默认纯视觉载体，不隐式绑定 Tooltip 或点击行为 |
| **语义与数据** | `<Stat>`、`<Icon>`、`<ItemModifiers>` | 统一数值格式化、图标与主题色引用、只读游戏属性修饰符展开 | 底层只保证取值准确；数值叫什么、怎么展示由作者组合原语或模板决定 |
| **交互与复用** | `<Tooltip>`、`<Link>`、`<Span>`、`<Include>` / `<Template>`、`<Fallback>` | 悬停气泡、页面跳转、参数化模板复用与缺失降级 | 严格非图灵完备；模板参数须显式声明类型并受深度/循环限制 |

---

## 3. 容器内解析规则（防止互相侵占）

1. **文章型容器（默认）**：文档顶层、`<Box>`、`<Callout>`、`<Column>`
   - 支持 Markdown 块级语法与全部标签组件混排。
   - **书写建议**：卡片内的技能标题与正文之间使用**空行分段**，避免被 Markdown 软换行合并成同一行。
2. **紧凑数据型容器**：`<StatList>` / `<Stats>`
   - **关闭 Markdown 列表圆点与段落大间距**；每行非空内容独立编译为紧凑属性行（自动忽略误写的行首 `- ` / `* `），仅解析行内样式与行内标签。
3. **模板与复用单元**：`<Template params="..."> ... </Template>`
   - 推荐以标签组织外层面板结构（`<Box>` / `<Separator>` / `<StatList>` / `<ItemModifiers>`），仅在说明文案处使用轻量行内 Markdown（`**粗体**`、`*斜体*`、`` `代码` ``）。
   - 同一份模板应能直接通过 `<Include src="..." />` 复用于攻略文档与物品 Tooltip，无需区分两套写法。

---

## 4. 正反例对照

### 反例（职责越界：用 Markdown 硬凑装备卡）

```markdown
- 额定功率：<Stat icon="energy" color="energy" value="24000" unit="FE/t" />
- 安全温限：<Stat icon="heat" color="heat" value="900" unit="°C" />
---
**唯一被动 — 熔核增压**
连续烧炼金属矿石时产出翻倍。
```
> 问题：`- ` 会画出戏的文档圆点；`---` 无法配色；标题与下一行正文因 Markdown 软换行粘在同一行。

### 正例（边界清晰：标签管结构，Markdown 只管行内文案）

```markdown
<Box bg="callout.info.bg" border="table.border" accent="callout.info.accent" pad="6">
<Item self="true" /> **主手实战面板** · 耐久 <Stat value="{{ item.durability }}" /> / {{ item.maxDamage }}

<Separator color="table.border" />

<StatList>
<Stat icon="energy" color="energy" value="24000" unit="FE/t" /> 额定功率
<Stat icon="heat" color="heat" value="900" unit="°C" /> 安全温限
</StatList>
</Box>

<Include src="local:skill_block" kind="唯一被动" title="熔核增压" desc="连续烧炼金属矿石时产出翻倍。" />
```

---

## 5. 组件清单同步

所有内置标签与属性的权威机读清单维护在 [`examples/schema/components.json`](../examples/schema/components.json)，并由单元测试 `ComponentManifestTest` 强制校验与 `BuiltinComponents` 注册表同步。新增任何默认标签前，须先确认是否可通过 `<Template>` + `<Include>` 解决；确需新增时必须同步更新清单。
