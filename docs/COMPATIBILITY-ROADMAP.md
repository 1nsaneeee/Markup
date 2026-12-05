# MinecraftMarkCapability (`mcmc`) 后续兼容计划

本文档记录 `mcmc`（MC 1.21.1 / NeoForge）在完成 **Core + FTB Quests 基础宿主 + JEI 兼容** 之后的第三方 Mod 兼容与生态扩展路线图。

---

## 1. 当前兼容基线（已完成）

| 模块 / Mod | 状态 | 已落地能力 | 代码入口 |
| :--- | :--- | :--- | :--- |
| **Pure Core** | 已完成 | 独立声明式 Markdown+Tag 引擎、最小原子 IR、变量/语义 Token/主题、`config/mcmc` 热重载、原版工作台/熔炉配方渲染、`/mcmc` 预览屏 | `document/`, `render/`, `theme/`, `resource/` |
| **FTB Quests** (`2101.1.39`) | 基础完成 | `#!mcmc` 头部接管、条件 Mixin 面板宽度自适应、`config/mcmc/ftbquests_bindings.json` 声明式绑定、编辑态可视化文档选择器、悬停气泡前景层 | `integration/ftbquests/`, `mixin/ftbquests/` |
| **JEI** (`19.76.1.484`) | 基础完成 | 任意原版/Mod 配方渲染（含外框、游戏刻动画与默认 1.0 缩放）、悬停 `R`/`U`/`A`（跟随 JEI 按键配置）与 `Shift+左键` 快捷书签 | `integration/jei/` |
| **Patchouli** (`1.21.1-93`) | 基础完成 | 按需侵入接管 `GuiBookEntry` / `GuiBook`：支持 `mcmc:document` 自定义页型、`config/mcmc/bindings/patchouli.json` 零侵入覆盖、`#!mcmc` 文本标头、`span="both"` 跨双页、页内滚动、前景气泡与 JEI 联动 | `integration/patchouli/`, `mixin/patchouli/` |
| **GuideME** (`21.1.22`) | 基础完成 | 按需侵入接管 `DocumentScreen` / `GuideScreen` / `PageCompiler`：支持 `<McmcDoc>` / `<McmcDocument>` 组件级嵌入（`LytMcmcDocument` 保留 `<GameScene>`）、`config/mcmc/bindings/guideme.json` 整页接管、前景气泡、`guideme:` 双向跳转与 JEI 快捷键 | `integration/guideme/`, `mixin/guideme/` |

---

## 2. 统一兼容架构约束

所有后续兼容模块必须遵守以下约束，确保 **纯 Core 零外部强依赖**：

1. **物理与类加载隔离**：第三方 Mod 适配代码仅存放于 `integration/<modid>/` 与 `mixin/<modid>/`，通过 `ModList.get().isLoaded("<modid>")` 和 `McmcMixinPlugin` 条件加载；缺省 Mod 时绝不触发 `ClassNotFoundException`。
2. **复用既有扩展点，不污染 IR**：
   - 配方渲染：`RecipeRenderProvider`（按优先级路由）
   - 物品交互：`ItemInteractionHandler`（点击 / 按键查配方、查用途、加书签）
   - 文本排版：`TextRenderBackend`
   - 提示框容器：`TooltipSurfaceRenderer`
   - 扩展标签：`ComponentRegistry`（配合 `<Fallback>` 优雅降级）
   - 宿主嵌入：`DocumentView.renderEmbedded(...)` + `renderHoveredOverlay(...)`
3. **不新增 Mod 专用标签语法**：同一 `<Item>` / `<Recipe>` 在纯 Core 下正常显示，安装 JEI / EMI 后自动获得增强能力，不引入 `<JEIItem>` 或 `<EMIRecipe>`。

---

## 3. 分阶段兼容路线图

### P1 · 生态核心增强（高优先级）

#### 1.1 EMI 兼容 (`integration/emi`)
- **目标**：支持纯 EMI 或 JEI+EMI 并存环境，与 JEI 保持一致的作者写法与玩家交互体验。
- **能力范围**：
  - 实现 `EmiRecipeRenderProvider`（接入 `RecipeRenderProvider`，通过 EMI 配方 API 渲染原版及 Mod 机器配方，支持低 `scale` 离屏 FBO 缩放）。
  - 实现 `EmiItemInteractionHandler`（对接 EMI 的配方查询、用途查询、收藏与合成树快捷键）。
  - 处理与 JEI 共存时的优先级与事件去重（避免按一次 `R`/`U` 触发两次界面）。
- **验证点**：纯 EMI 环境、JEI+EMI 共存环境、无 EMI 环境均可正常启动与交互。

#### 1.2 FTB Quests 深度联动 (`integration/ftbquests`)
- **目标**：在现有“文档嵌入宿主”基础上，打通任务体系本身的上下文与导航。
- **能力范围**：
  - **任务内跳转**：支持 `<Link to="quest:<quest_id>">` 直接定位并打开对应任务面板。
  - **任务状态与进度绑定**：通过只读变量/上下文暴露当前任务或指定任务的完成状态、进度百分比与奖励概要，支持文档按状态高亮或提示。
  - **编辑体验补强**：文档选择器增加按命名空间筛选、快速预览与“新建本地模板文件”快捷入口。

#### 1.3 JEI 进阶增强 (`integration/jei`)
- **目标**：补齐高频整合包文档场景下的配方与收藏能力。
- **能力范围**：
  - **流体 / 能量等非物品槽位**：补全 `IFluidStack` 等非 `ItemStack` 槽位的悬停 Tooltip 与 `R`/`U` 查配方支持。
  - **多配方与按产物查询**：支持按物品 ID 展示/翻页切换多个配方（如 `<Recipe output="minecraft:iron_ingot" />`），不仅限于精确 `recipeId`。
  - **一键批量书签**：支持把一个配方所需材料或一组清单通过单个动作批量加入 JEI 书签。

---

### P2 · 渲染品质与 3D 场景（中优先级）

#### 2.1 光影与渲染优化 Mod 兼容校验（Sodium / Iris / ImmediatelyFast）
- **目标**：确保离屏 FBO 缩绘、裁剪区域（Scissor）与文字批量渲染在主流性能优化/光影组合下无黑屏、重影或状态泄漏。
- **重点排查**：
  - **Iris**：光影管线激活状态下 `TextureTarget` 的绑帧、深度清理与 `GameRenderer::getPositionTexShader` 兼容性。
  - **Sodium / ImmediatelyFast**：`GuiGraphics.flush()` 时机与 HUD 批处理缓冲是否出现错序或文字丢失。

#### 2.2 ModernUI 与高分字体适配 (`TextRenderBackend`)
- **目标**：在安装 ModernUI 或启用高清字体的环境中，保证中文/混排基线、粗体宽度测量、行内图标光学对齐与低缩放清晰度稳定。
- **能力范围**：
  - 验证 `VanillaTextRenderBackend` 在 ModernUI 替换 `Font` 渲染管线后的行宽、行高与基线行为；必要时提供专用后端微调参数。

#### 2.3 Tooltip 外观生态兼容 (`TooltipSurfaceRenderer`)
- **目标**：让 `<Tooltip>` 气泡容器与常见 UI 美化 Mod 视觉协调且不冲突。
- **能力范围**：
  - 核查与 Legendary Tooltips / Obscure Tooltips / Jade 的层级（Z-index）与样式覆盖。
  - 扩展 `DocumentTheme` 对气泡九宫格贴图、边框圆角与阴影的完整配置能力。

#### 2.4 Ponder 3D 多方块场景 (`integration/ponder`)
- **目标**：落地 `IDEA-v1.0.md` 第 8 节规划的 3D 虚拟世界嵌入能力。
- **能力范围**：
  - 优先通过可选依赖调用 Ponder / Flywheel 现有虚拟世界与场景能力（`PonderLevel` / `SchematicLevel`）。
  - 支持在文档中嵌入多方块结构（`.nbt`）、鼠标拖拽旋转/缩放、方块射线拾取与 Tooltip、以及视口裁剪。
  - 复用离屏 FBO 机制隔离 3D 渲染管线；未安装 Ponder 时自动触发 `<Fallback>`。

---

### P3 · 整合包脚本与内容互通（中低优先级）

#### 3.1 KubeJS 联动 (`integration/kubejs`)
- **目标**：让整合包作者无需写 Java Mod 即可通过 JS 扩展文档能力。
- **能力范围**：
  - 允许 KubeJS 启动脚本注册自定义 Tag 组件与语义 Token。
  - 允许客户端脚本注入动态变量数据源，以及监听 `<Link>` / 自定义交互点击事件。

#### 1.4 GuideME / Patchouli 进阶打磨（按需）
- **目标**：在现有按需侵入接管基础上，视整合包反馈继续补强。
- **能力范围**：
  - 支持在 GuideME `.md` 中通过 `#!mcmc` 标头整页切换。
  - 为 Patchouli / GuideME 补充可视化绑定辅助入口或离线迁移脚本。

---

### P4 · 扩展宿主支持（按需）

- **其他任务/引导宿主**（如 Heracles 等 1.21.1 生态活跃宿主）：直接复用 `DocumentView.renderEmbedded(...)` 宿主协议，保持“核心文档引擎无宿主耦合”。

---

## 4. 兼容验证矩阵

每新增一项第三方 Mod 兼容，均需按以下最小矩阵回归验证：

| 测试组合 | 验证重点 |
| :--- | :--- |
| **Pure Core**（无任何可选 Mod） | 零类加载错误、`/mcmc` 预览、原版配方与 `<Fallback>` 正常 |
| **Core + FTB Quests** | 任务描述接管、面板宽度自适应、选择器绑定、普通任务零回归 |
| **Core + JEI**（及 **Core + EMI**） | 配方渲染、低 `scale` FBO 清晰度、悬停 `R`/`U`/书签、`Shift+左键` |
| **Core + FTB Quests + JEI** | 滚动区域 Scissor 与离屏 FBO 不冲突、气泡不被任务面板裁切 |
| **Core + FTB Quests + JEI + Sodium/Iris** | 光影开关切换下离屏 FBO 配方与 3D 物品渲染无黑屏或花屏 |
