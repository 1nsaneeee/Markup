package io.github._1nsaneeee.mcmc.integration.guideme;

import guideme.compiler.PageCompiler;
import guideme.compiler.TagCompiler;
import guideme.document.block.LytBlockContainer;
import guideme.libs.mdast.mdx.model.MdxJsxFlowElement;

import java.util.Set;

/**
 * GuideME TagCompiler supporting <McmcDoc src="..." theme="..." /> and <McmcDocument ... />
 * inside any GuideME markdown page.
 */
public final class McmcDocTagCompiler implements TagCompiler {
    public static final McmcDocTagCompiler INSTANCE = new McmcDocTagCompiler();
    private static final Set<String> TAG_NAMES = Set.of("McmcDoc", "McmcDocument", "mcmcdoc");

    private McmcDocTagCompiler() {
    }

    @Override
    public Set<String> getTagNames() {
        return TAG_NAMES;
    }

    @Override
    public void compileBlockContext(PageCompiler compiler, LytBlockContainer parent, MdxJsxFlowElement el) {
        String src = el.getAttributeString("src", "");
        if (src.isBlank()) {
            src = el.getAttributeString("resource", "");
        }
        if (src.isBlank()) {
            src = el.getAttributeString("document", "");
        }
        String theme = el.getAttributeString("theme", "");
        String namespace = el.getAttributeString("namespace", "markup");
        String markdown = el.getAttributeString("markdown", "");

        if (src.isBlank() && markdown.isBlank()) {
            parent.append(compiler.createErrorBlock("McmcDoc requires a 'src' (or 'resource'/'document') attribute", el));
            return;
        }

        parent.append(new LytMcmcDocument(
                src.isBlank() ? null : src.trim(),
                markdown,
                theme.isBlank() ? null : theme.trim(),
                namespace
        ));
    }
}
