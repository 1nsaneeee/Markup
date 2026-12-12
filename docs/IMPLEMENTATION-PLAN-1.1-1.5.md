# Markup 1.1–1.5 实施计划

依据 [产品路线](PRODUCT-PLAN-1.1-1.5.md)。起点为 85da05d。按下列依赖顺序推进，保留现有公共构造方式、可选宿主隔离和资源优先级。功能与对应回归一起提交。无新增外部依赖，不修改版本号、绑定或存档格式。

## 1.1 · 复验预览基线

沿用 [既有实施计划](IMPLEMENTATION-PLAN-STABILITY-AND-LIVE-PREVIEW.md) 的宿主扩展。检查 client.json 缺省、F5、模板依赖、错误恢复、阅读位置与四个宿主会话。新增语法沿用 DocumentParser 与 PreviewDiagnostics，资源重载边界不变。

## 1.2 · 编译时复用

1. 通过 TagNode 的子节点范围隔离 Include 正文、具名 Fill 与 Fallback。Template 中的 Slot 在调用方命名空间与参数下展开传入的 Markdown，缺省正文在模板上下文编译。保留行号、嵌套限制和依赖跟踪。测试缺省、嵌套传递、错误、降级与作用域恢复。
2. class 按从左到右应用已有 tokens 预设的默认属性，要求目标组件相符，显式属性优先。保留 Include 参数和第三方标签约定。测试链式预设、覆盖、未知与不匹配。

## 1.3 · 通用布局与只读展开

1. 在 When 内支持直接子节点 Else。ForEach 只读取 item.modifiers 和 pack 数据数组，as 引入块级变量。限制长度、总次数和展开字符，检查别名、嵌套与空集合。复用现有 TypedValue、编译预算和 Fallback。
2. 在 Flex 和 DocumentLayoutEngine 增加 Row 的 align、justify、wrap 与 Column 的 grow、minWidth、maxWidth，保留默认排版路径和旧构造器。窄屏按行分配，绘制与命中范围同步。测试固定宽、伸缩、换行、窄宽度、点击区域。同步 components.json 与说明。

## 1.4 · 文档索引与锚点

1. 从已编译 IR 提取可见文本和顶层 Markdown 标题。统一生成中英文标题锚点与重复后缀。在独立阅读器支持 #标题、文档ID#标题，使用 DocumentView 布局位置与 DocumentNavigation 历史，验证返回和刷新。
2. 新增 /markup browse 独立入口，按客户端当前语言的可用文档列表构建索引，支持编号、标题、正文过滤与章节目录。检查键盘、滚轮、空结果、小窗口和返回，避免每帧重新编译。

## 1.5 · 全局检查

复用索引与解析诊断，新增 /markup check-all。按当前语言扫描已加载文档、模板结构和实际展开链，检查本地链接、锚点、物品、可核实的配方与主题、四类配置绑定目标。保留来源和行列或绑定键，区分动态上下文。聊天限量，完整问题写客户端日志。测试断链、缺失、循环、重复、正常样例和重载后复查。

## 验证与交付

各阶段执行 .\gradlew.bat --offline test --tests 指定相关测试，最终执行 .\gradlew.bat --offline build --no-daemon 与 git diff --check。隔离客户端使用内置样例检验浏览、跳转、查错和预览。记录实测范围和未覆盖的环境，不发版、不推送。
