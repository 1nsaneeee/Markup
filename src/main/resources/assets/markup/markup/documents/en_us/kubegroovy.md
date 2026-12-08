[← QuickStart](markup:quickstart) · [Quest bindings](markup:hosts)

# Scripting with KubeGroovy

Markup exposes `$Mcmc` to KubeGroovy scripts. For a first test, save this as `kubegroovy/client_scripts/markup_hello.groovy`:

```groovy
// requires markup
$Mcmc.registerDocument('local:groovy_hello', '''# Hello from Groovy

Sticks are used to craft <Item id="minecraft:torch" tooltip="item" /> torches.
''')
$Mcmc.bindItem('minecraft:stick', 'local:groovy_hello', 'append', 220)
```

Press **F3+T** and run `/markup open local:groovy_hello`. Hover over a stick in your inventory to see the appended card. Remove the script and reload again to remove both registrations.

Client scripts can register documents, templates, themes, and tooltip rules, bind FTB quests, and open documents. Before a client reload, Markup clears registrations owned by the previous KubeGroovy client scripts.

Startup and server scripts only receive the item methods: `tagInstance`, `untagInstance`, `attachDocument`, and `detachDocument`.
