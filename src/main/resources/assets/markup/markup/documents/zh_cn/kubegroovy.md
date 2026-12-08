[← 快速上手](markup:quickstart) · [绑定任务书](markup:hosts)

# 在 KubeGroovy 中使用脚本

Markup 向 KubeGroovy 脚本提供 `$Mcmc`。把下面这段存为 `kubegroovy/client_scripts/markup_hello.groovy`：

```groovy
// requires markup
$Mcmc.registerDocument('local:groovy_hello', '''# 来自 Groovy 的问候

木棍可以用来合成 <Item id="minecraft:torch" tooltip="item" /> 火把。
''')
$Mcmc.bindItem('minecraft:stick', 'local:groovy_hello', 'append', 220)
```

按 **F3+T**，再运行 `/markup open local:groovy_hello`。把鼠标移到背包里的木棍上，就能看到附加的卡片。移除脚本并再次重载，两项注册都会移除。

客户端脚本可注册文档、模板、主题及提示卡规则，还可绑定 FTB 任务或打开文档。每次客户端脚本重载前，Markup 会清理上一轮 KubeGroovy 客户端脚本的注册项。

启动和服务端脚本只提供四个物品方法：`tagInstance`、`untagInstance`、`attachDocument` 和 `detachDocument`。
