[← 组件目录](markup:components) · [卡片与布局](markup:components/layout)

# 行内组件、图片与交互

## 行内组件

### `<Span>` 行内着色与胶囊徽章
给局部文字上色、加背景块或下划线。常用属性：`color`、`bg`、`underline`。

```xml
<Span bg="#3A2610" color="#FFB84D"> ✦ 传奇 </Span> <Span color="#6BC5FF" underline="true">高亮文字</Span> <Span color="text.muted">次要说明</Span>
```

<Span bg="#3A2610" color="#FFB84D"> ✦ 传奇 </Span> <Span color="#6BC5FF" underline="true">高亮文字</Span> <Span color="text.muted">次要说明</Span>

### `<Icon>` 图标
行内小图标（默认 `size="9"`），支持三种来源：
- `name="..."`：12 个内置 9×9 可着色点阵（`energy` `heat` `danger` `material` `fluid` `stress` `time` `tip` `info` `heart` `check` `star`）及自定义 JSON/KJS 点阵，配合 `color` 自动着色；
- `src="item:<物品ID>"`：把任意物品缩绘为小图标；
- `src="<命名空间>:<贴图路径>"`：加载资源包贴图。

```xml
<Icon name="star" color="#FFB84D" /> <Icon name="energy" color="energy" /> <Icon src="item:minecraft:blaze_powder" size="9" />
```

<Icon name="star" color="#FFB84D" /> <Icon name="energy" color="energy" /> <Icon src="item:minecraft:blaze_powder" size="9" />

### `<Stat>` 数值指标
带图标、颜色、单位与数字格式化的行内数值。常用属性：`icon`、`color`、`bold`、`value`（或写在标签体内）、`unit`、`format`（`plain` / `number` / `integer` / `percent`）。

```xml
<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" /> <Stat icon="energy" color="#FFD166" value="0.35" format="percent" /> <Stat icon="time" color="#6BC5FF" value="1.6" unit="s" />
```

<Stat icon="energy" color="energy" bold="true" value="24000" unit="FE/t" /> <Stat icon="energy" color="#FFD166" value="0.35" format="percent" /> <Stat icon="time" color="#6BC5FF" value="1.6" unit="s" />

### `<Item>` 物品图标
渲染游戏内真实物品。常用属性：`id`、`count`、`slot="true"`（显示槽框）、`scale`、`components`（物品数据组件，如耐久和附魔光效）、`tooltip="item"`（悬停显示物品提示框，装 JEI 后可按 `R`/`U` 查配方）。
- 当文档绑到物品悬浮提示框（Tooltip）时，写 `<Item self="true" />` 会自动渲染**鼠标当前指着的物品自身**（带附魔与耐久），无需写死 `id`。

```xml
<Item id="minecraft:blast_furnace" slot="true" scale="1.2" tooltip="item" /> <Item id="minecraft:diamond_sword" components='[damage=420,enchantments={levels:{"minecraft:sharpness":5}}]' slot="true" tooltip="item" />
```

<Item id="minecraft:blast_furnace" slot="true" scale="1.2" tooltip="item" /> <Item id="minecraft:diamond_sword" components='[damage=420,enchantments={levels:{"minecraft:sharpness":5}}]' slot="true" tooltip="item" />

### `<Tooltip>` 与 `<Link>` · 对比悬停和点击

把鼠标移到前两项，比较原版物品提示与富文本气泡。点击最后一项会跳到 QuickStart；按 **Backspace** 或 **鼠标返回键** 回到本页。

<Tooltip item="minecraft:enchanted_golden_apple"><Span underline="true">物品提示</Span></Tooltip>

<Tooltip>
<Trigger><Span underline="true">工作参数</Span></Trigger>
<Content>
<Stat icon="energy" value="24000" unit="FE/t" />
</Content>
</Tooltip>

<Link to="markup:quickstart">打开 QuickStart</Link>

```xml
<Tooltip item="minecraft:enchanted_golden_apple"><Span underline="true">物品提示</Span></Tooltip>

<Tooltip>
<Trigger><Span underline="true">工作参数</Span></Trigger>
<Content>
<Stat icon="energy" value="24000" unit="FE/t" />
</Content>
</Tooltip>

<Link to="markup:quickstart">打开 QuickStart</Link>
```

`<Tooltip>` 的简写还支持 `text` 和 `recipe`；跳转也可用 Markdown `[文字](文档ID)`。物品背包提示卡只做悬停展示，交互链接用在可点击的文档页。

---

## 图片与配方

### `<Image>` 图片（也支持 Markdown `![说明](src)`）
- `markup:textures/gui/markup_icon.png`：资源包贴图，始终可用；
- `local:xxx.png`：读取 `config/markup/images/` 下 `.png`/`.jpg`/`.jpeg`（禁止 `..` 路径穿越）；
- `https://...`：默认关闭，需在 `config/markup/client.json` 开启 `allowRemoteImages` 并配 `allowedImageHosts`。
- **缩放原理**：省略 `height` 时自动按原图宽高比计算高度；宽度超限时自动钳制到容器宽度。

```xml
<Image src="markup:textures/gui/markup_icon.png" width="32" />
```

<Image src="markup:textures/gui/markup_icon.png" width="32" />

### `<Recipe>` 合成配方
按**配方 ID**嵌入配方，悬停槽位可查看物品。JEI 联动可以扩展可展示的配方类型，例如机器配方。未安装 JEI 时，需要服务器通过 NeoForge 同步配方。若配方可能不可用，可添加 `<Fallback>`。

```xml
<Recipe id="minecraft:furnace" scale="1.0" />
```

<Recipe id="minecraft:furnace" scale="1.0" />
