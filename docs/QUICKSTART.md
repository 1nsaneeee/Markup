# MCMC 快速上手与语法手册

MCMC（`MinecraftMarkCapability`，MC 1.21.1 / NeoForge）让整合包与 Mod 作者直接用 Markdown 和类 XML 标签编写游戏内界面与物品提示框。

> 建议把标题与图标配图（例如 `Minecraft<Markup/>**Capability**` 风格 Mod 图标）放进 `config/mcmc/images/mcmc_icon.png`，下文图片示例即可直接生效。

---

## 1. 目录结构与热重载

将文件放进游戏目录的 `config/mcmc/`（无需 `pack.mcmeta`），修改后在游戏内按 **`F3 + T`** 热重载：

```text
config/mcmc/
├── client.json                 # 客户端设置（网络图片白名单开关）
├── images/                     # 本地图片（.png / .jpg / .jpeg）
│   └── mcmc_icon.png
├── documents/
│   └── zh_cn/                  # 按语言分目录，找不到时回退 en_us/
│       ├── demo.md
│       └── tooltip_sword.md
├── templates/                  # 可复用 <Template> 片段
│   ├── skill_card.md
│   └── modifier_row.md
├── tokens/                     # 自定义标签预设（别名 + 默认属性）
│   ├── energy.json
│   └── legendary.json
├── themes/                     # 自定义主题配色与间距
│   └── industrial.json
├── data/
│   └── globals.json            # 静态全局变量 {{ pack.* }}
└── bindings/                   # 声明式绑定
    ├── tooltips.json           # 物品 Tooltip
    ├── ftbquests.json          # FTB Quests 任务
    ├── patchouli.json          # Patchouli 手册页
    └── guideme.json            # GuideME 页面
```

资源包写法完全一致，只需放在 `assets/<namespace>/mcmc/` 下；`config/mcmc/` 优先级更高（命名空间为 `local`）。

---

## 2. Markdown 写法

适合正文、章节与基础表格：

```markdown
# 一级标题
## 二级标题

普通正文，支持 **粗体**、*斜体*、~~删除线~~、`行内代码`。

- 无序列表项
1. 有序列表项

> 引用块

[文档内跳转](local:furnace_guide)
![Mod 图标](local:mcmc_icon.png)

| 字段 | 说明 |
| --- | --- |
| 功率 | 24000 FE/t |

```mcfunction
give @p minecraft:diamond_sword[minecraft:custom_data={mcmc_id:"solaris_riftblade"}]
```
```

- 代码块自带语法高亮与右上角 **Copy** 复制按钮。
- 用反斜杠转义标签即可原样显示：`\<Item id="minecraft:diamond" />`。
- 点击链接跳转后，按 **Backspace** 或 **鼠标侧键返回** 可回到上一页。

---

## 3. 内置标签用法

### 物品与配方

```xml
<!-- 基础物品（带格框与缩放） -->
<Item id="minecraft:blast_furnace" slot="true" scale="1.2" tooltip="item" />

<!-- 填入 MC 1.21.1 Data Components（别名 nbt），演示附魔光效与耐久 -->
<Item id="minecraft:diamond_sword"
      components='[damage=420,enchantments={levels:{"minecraft:sharpness":5}}]'
      tooltip="item" />

<!-- 在物品 Tooltip 模板中渲染当前悬停的物品自身 -->
<Item self="true" scale="1.2" />

<!-- 嵌入配方（纯 Core 支持工作台/熔炉；安装 JEI 或 EMI 后自动支持任意 Mod 配方及 R/U/收藏） -->
<Recipe id="minecraft:furnace" scale="1.0" />
```

### 图标、数值、徽章与分割线

```xml
<!-- 内置 9x9 像素图标：energy / heat / danger / material / fluid / stress / time / tip / info / heart / check / star -->
<Icon name="star" color="#FFB84D" />
<!-- 也可以直接缩绘物品图标 -->
<Icon src="item:minecraft:blaze_powder" size="9" />

<!-- 数值格式化：plain / number / integer / percent -->
<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" />
<Stat icon="energy" color="#FFD166" value="0.35" format="percent" />
<Stat icon="time" color="#6BC5FF" value="1.6" unit="s" />

<!-- 行内着色与徽章（Badge） -->
<Span bg="#3A2610" color="#FFB84D"> ✦ 传奇 </Span>
<Span color="text.muted">次要说明文字</Span>

<!-- 水平分割线、带标签分割线、以及 <Row> 内的竖分割线 -->
<Separator color="table.border" />
<Separator label="被动技能" color="table.border" />
<Separator direction="vertical" thickness="1" length="16" color="table.border" />
```

### 布局容器与提示框

```xml
<!-- 卡片容器：可选背景、边框、左侧强调条、内边距、固定宽度 -->
<Box bg="callout.info.bg" border="table.border" accent="#6BC5FF" pad="4">
  卡片内部可自由混排 Markdown 与标签。
</Box>

<!-- 语义提示框：info / tip / warning / danger -->
<Callout type="warning">超温时将触发过载。</Callout>

<!-- 横向分栏：支持固定宽度列 + 自适应列（窄屏自动堆叠） -->
<Row gap="8">
  <Column width="28"><Item id="minecraft:blast_furnace" /></Column>
  <Column>**熔核高炉** — 自适应占据剩余宽度</Column>
</Row>

<!-- 等宽网格 -->
<Grid cols="2" gap="8">
  <Box>左格</Box>
  <Box>右格</Box>
</Grid>

<!-- 紧凑属性列表（无圆点，每行按行内解析） -->
<StatList cols="2" gap="6">
  <Icon name="heat" color="#FF7A45" /> <Stat value="18" /> 炽焰附伤
  <Icon name="heart" color="#FF5C77" /> <Stat value="2" unit="HP" /> 汲取
</StatList>
```

### 图片（本地与网络）

```xml
<!-- 1. 本地图片：直接读取 config/mcmc/images/mcmc_icon.png，省略 height 自动按原图宽高比计算 -->
<Image src="local:mcmc_icon.png" width="128" />

<!-- 2. 资源包贴图 -->
<Image src="minecraft:textures/item/diamond_sword.png" width="32" height="32" />

<!-- 3. 网络图片（默认关闭，需在 config/mcmc/client.json 开启白名单） -->
<Image src="https://raw.githubusercontent.com/user/repo/main/banner.png" width="220" />
```

`config/mcmc/client.json`：

```json
{
  "allowRemoteImages": true,
  "allowedImageHosts": ["raw.githubusercontent.com", "i.imgur.com"],
  "maxImageBytes": 4194304
}
```

- 仅允许 `https://`，自动拦截 `localhost` 与私网/回环 IP；异步下载并缓存至 `config/mcmc/.image_cache/`，不卡主线程。

### 悬浮气泡、链接与降级

```xml
<!-- 任意标签可挂载 tooltip / link 属性 -->
<Span tooltip="text:查看详情" link="local:showcase">点击打开图鉴</Span>

<!-- 富文本悬浮气泡 -->
<Tooltip>
  <Trigger>悬停查看配方</Trigger>
  <Content><Recipe id="minecraft:furnace" scale="0.85" /></Content>
</Tooltip>

<!-- 缺失物品或组件时的优雅降级 -->
<Item id="unknown_mod:missing_item"><Fallback>（未安装对应 Mod）</Fallback></Item>
```

---

## 4. 物品 Tooltip 绑定（全品类 vs 单实例）

在 `config/mcmc/bindings/tooltips.json` 中配置：

```json
{
  "defaults": {
    "theme": "mcmc:dark_host",
    "mode": "append",
    "width": 224,
    "requireShift": false
  },
  "items": {
    "id:solaris_riftblade": {
      "resource": "local:tooltip_diamond_sword",
      "mode": "replace",
      "width": 244
    },
    "minecraft:blast_furnace": {
      "resource": "local:tooltip_blast_furnace",
      "mode": "replace",
      "width": 228
    },
    "#minecraft:swords": {
      "resource": "local:tooltip_sword",
      "mode": "replace_attributes",
      "width": 224
    }
  }
}
```

- **三种模式**：`append`（追加到底部）、`replace`（整张替换）、`replace_attributes`（仅替换原版属性段，保留原版名称、附魔与其他 Mod 说明）。
- **单实例优先级（从高到低）**：
  1. 物品 `custom_data.mcmc_doc` 直接指定文档（免写 JSON）
  2. `tooltips.json` 里的 `id:<mcmc_id>`（匹配 `custom_data.mcmc_id`，不影响同类普通物品）
  3. 精确物品 ID（`minecraft:blast_furnace`）
  4. 物品标签（`#minecraft:swords`）

测试单实例武器：

```mcfunction
/give @p minecraft:diamond_sword[minecraft:custom_data={mcmc_id:"solaris_riftblade"}]
```

### 物品动态上下文、条件与修饰符

```xml
<!-- 实时读取主手攻击伤害/攻速等属性修饰符，并用外部模板控制每行样式 -->
<ItemModifiers slot="mainhand" template="local:modifier_row" />

<!-- 条件块：支持 has / var + eq / gt / lt / not -->
<When has="item.enchanted">
  <Span bg="#2E1B42" color="#D69EFF"> 附魔共鸣已激活 </Span>
</When>

<When var="item.damage" gt="0">
  <Span color="callout.danger.accent">已损耗 {{ item.damage }} / {{ item.maxDamage }}</Span>
</When>
```

可用物品变量：`item.id`、`item.name`、`item.count`、`item.damage`、`item.maxDamage`、`item.durability`、`item.enchanted`、`item.modifiers`。

> *[效果图位：悬停 `solaris_riftblade` 钻石剑 Tooltip 截图]*

---

## 5. 高级用法

### 5.1 自定义标签预设（`tokens/*.json`）

用 JSON 为任意内置组件（`Stat` / `Span` / `Box` 等）配置默认属性，无需写 Java：

`config/mcmc/tokens/energy.json`：

```json
{
  "tag": "Energy",
  "base": "Stat",
  "defaults": { "icon": "energy", "color": "energy", "bold": "true", "unit": "FE/t" }
}
```

`config/mcmc/tokens/skill_card.json`：

```json
{
  "tag": "SkillCard",
  "base": "Box",
  "defaults": { "bg": "callout.warning.bg", "border": "table.border", "accent": "callout.warning.accent", "pad": "4" }
}
```

文档中直接调用，任意字段可按需覆盖或传 `""` 清空：

```xml
<Energy>24000</Energy>
<Energy unit="EU/t" color="#6BC5FF">512</Energy>
<Energy unit="">18</Energy>

<SkillCard accent="#5CE08C">
  自定义强调色，其余背景/边框/内边距沿用默认。
</SkillCard>
```

### 5.2 参数化模板复用（`<Template>` & `<Include>`）

`config/mcmc/templates/skill_block.md`：

```xml
<Template params="kind:text, title:text, desc:text">
<Box bg="callout.info.bg" border="table.border" accent="callout.warning.accent" pad="4">
<Span bg="callout.warning.bg" color="callout.warning.accent"> {{ param.kind }} </Span> **{{ param.title }}**

<Span color="text.muted">{{ param.desc }}</Span>
</Box>
</Template>
```

在 Tooltip、任务书或手册里同一份复用：

```xml
<Include src="local:skill_block" kind="唯一被动" title="熔核过载" desc="连续工作 10 秒后输出提升至 32000 FE/t。" />
```

### 5.3 自定义主题（`themes/*.json`）

`config/mcmc/themes/industrial.json`：

```json
{
  "extends": "mcmc:dark_host",
  "colors": {
    "heading": "#F6C177",
    "callout.warning.bg": "#2B2114",
    "energy": "#FFD166"
  },
  "spacing": { "paragraph": 5, "section": 9 }
}
```

- `colors` 可覆盖内置色键（包括 `heading`、`link`、`callout.*.bg`、`syntax.*`）或新增自定义色名供 `color="..."` 引用。

### 5.4 静态全局变量（`data/globals.json`）

`config/mcmc/data/globals.json`：

```json
{
  "reactor": { "output": 24000, "maxTemperature": 900 }
}
```

文档里写 `{{ pack.reactor.output }}` 即可引用。

---

## 6. 宿主 Mod 集成与作者命令

| 宿主 Mod | 接入方式 | 专属能力 |
| --- | --- | --- |
| **FTB Quests** | `bindings/ftbquests.json` 或任务正文首行 `#!mcmc local:xxx` | 编辑态可视化文档选择器与“新建模板”、`<Link to="quest:<hex_id>">` 任务互跳、上下文变量 `quest.id/title/completed/progress` |
| **Patchouli** | `bindings/patchouli.json` 或自定义页型 `"type": "mcmc:document"` | 支持 `span="both"` 跨双页与页内滚动 |
| **GuideME** | `bindings/guideme.json` 或页面内 `<McmcDoc src="local:xxx" />` | 可与 GuideME 原生块混排 |
| **JEI / EMI** | 自动检测生效 | 配方渲染、悬停 `R`/`U`/收藏与 `Shift+左键` |
| **KubeJS** | 全局对象 `Mcmc` | 见 [KUBEJS.md](KUBEJS.md) |

### 常用客户端命令

- `/mcmc open local:showcase` — 打开指定文档预览屏
- `/mcmc check local:showcase` — 校验文档并输出诊断行列号
- `/mcmc tooltip` — 检查主手物品命中的 Tooltip 规则并预览卡片
- `/mcmc tooltip draft my_sword` — 在 `config/mcmc/` 生成一份新模板草稿

> *[效果图位：FTB Quests 任务内嵌文档 / `/mcmc open local:showcase` 预览屏截图]*
