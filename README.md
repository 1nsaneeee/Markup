# MinecraftMarkCapability (`mcmc`)

Minecraft 原生、可扩展、数据驱动的声明式文档引擎。

- 立项文档：[docs/IDEA-v1.0.md](docs/IDEA-v1.0.md)
- 当前阶段：**P0 技术探针**（Minecraft 1.21.1 / NeoForge `21.1.268` / Java 21 / ModDevGradle `2.0.149`）
- 开源协议：MIT

## 快速命令

### 1. 构建与单元测试（纯 Core）

```powershell
.\gradlew.bat build --no-daemon
```

### 2. 启动客户端（纯 Core，无任何第三方 Mod）

```powershell
.\gradlew.bat runClient --no-daemon
```

进入世界后执行 `/mcmc` 或 `/mcmc probe` 打开 P0 独立阅读界面，验证：
- 中英文混排与自动换行
- 原生 `ItemStack` 渲染与 Hover Tooltip
- 内置 `commonmark-java` (GFM Tables / Strikethrough) 解析
- 不依赖 JEI 的客户端 `RecipeManager` 原版工作台 / 熔炉配方读取

### 3. 启动客户端（可选联动：FTB Quests / JEI）

```powershell
# Core + FTB Quests + JEI 全联动
.\gradlew.bat runClient -PwithFtbQuests=true -PwithJei=true
```

- **JEI 可选联动**：安装 JEI 后，`<Recipe>` 自动切换为 JEI 原生渲染（支持所有 Mod 自定义机器配方），悬停文档内任意 `<Item>` 或配方槽位支持按 **`R`（配方）/ `U`（用途）/ `A` 或 `Shift+左键`（快捷书签）**（尊重 JEI 改键）。
- **FTB Quests 可选宿主**（均支持 `config/mcmc/documents/*.md` 直读与资源包，按 `F3+T` 热重载）：
  - **可视化选择器（推荐）**：编辑模式下点开任务，点击右上角 `📖` 按钮直接搜索并绑定文档（可选主题/宽度、一键复制 Quest ID 或解绑）。
  - **零侵入映射表**：在 `config/mcmc/bindings/ftbquests.json` 按 Quest ID 批量绑定，不改动 FTB 存档。
  - **手写头部**：任务描述首行写 `#!mcmc`（内联）或 `#!mcmc resource=local:guide theme=mcmc:industrial width=380`。

> 本地代理配置：编辑项目根目录的 `local.properties`（已加入 `.gitignore`，模板见 `local.properties.example`），开启 `proxy.enabled=true` 并填写 `proxy.host` / `proxy.port` 后，直接运行 `.\gradlew.bat runClient` 等命令即自动生效。

## 包结构约定

根包名：`io.github._1nsaneeee.mcmc`（因 GitHub ID `1nsaneeee` 以数字开头，按 Java 标识符规范使用 `_1nsaneeee`）。

- `document/`：Markdown / 标签解析与 AST/IR
- `render/`：原生渲染与客户端配方探针
- `screen/`：独立阅读界面
- `client/`：客户端专属入口与命令注册（服务端隔离）
- `integration/`：条件 Mixin 插件与可选联动探测
  - `integration/ftbquests/`：FTB Quests 可选宿主适配（仅 `compileOnly`，无 FTB 时不加载）
