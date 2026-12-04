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

### 3. 启动客户端（Core + 可选 FTB Quests 宿主集成）

```powershell
.\gradlew.bat runClient -PwithFtbQuests=true
```

在 FTB Quests 任务描述第一行写入以下任一头部即可启用 MCMC 渲染（未写 `#!mcmc` 或发生异常时自动回退原生描述）：
- 内联文档：`#!mcmc`（下方直接写 Markdown + 受控标签，默认自动将任务框放宽至 340px 适配排版）
- 外部资源包引用：`#!mcmc resource=mcmc:demo`（可选 `theme=mcmc:industrial`、`width=380`、`namespace=examplepack`）

> 本地代理配置：编辑项目根目录的 `local.properties`（已加入 `.gitignore`，模板见 `local.properties.example`），开启 `proxy.enabled=true` 并填写 `proxy.host` / `proxy.port` 后，直接运行 `.\gradlew.bat runClient` 等命令即自动生效。

## 包结构约定

根包名：`io.github._1nsaneeee.mcmc`（因 GitHub ID `1nsaneeee` 以数字开头，按 Java 标识符规范使用 `_1nsaneeee`）。

- `document/`：Markdown / 标签解析与 AST/IR
- `render/`：原生渲染与客户端配方探针
- `screen/`：独立阅读界面
- `client/`：客户端专属入口与命令注册（服务端隔离）
- `integration/`：条件 Mixin 插件与可选联动探测
  - `integration/ftbquests/`：FTB Quests 可选宿主适配（仅 `compileOnly`，无 FTB 时不加载）
