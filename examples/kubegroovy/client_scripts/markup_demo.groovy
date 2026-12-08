// requires markup
// Copy to kubegroovy/client_scripts/markup_demo.groovy.
// Open the guide with /markup open groovy_demo:welcome, or hover over a stick.
// Press F3+T to reload the client script.

$Mcmc.registerTheme('groovy_demo:ice', [
    'extends': 'markup:dark_host',
    colors: [heading: '#7AD7FF']
])

$Mcmc.registerDocument('groovy_demo:stick', '''
**Markup Test Stick**

This tooltip was registered by a KubeGroovy client script.
'''.stripIndent())

$Mcmc.bindItem('minecraft:stick', [
    resource: 'groovy_demo:stick',
    mode: 'append',
    theme: 'groovy_demo:ice',
    width: 236
])

$Mcmc.registerDocument('groovy_demo:welcome', '''
# KubeGroovy Demo

Hover over a stick to see a custom tooltip, or [test the link handler](groovy_demo:ping).
'''.stripIndent())

$Mcmc.onDocLink('groovy_demo:welcome', 'groovy_demo:ping', { target ->
    console.info('Clicked Markup demo link: ' + target)
})
