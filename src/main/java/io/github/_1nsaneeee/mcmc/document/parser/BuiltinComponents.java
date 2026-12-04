package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.api.CompileContext;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.data.VariableResolver;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.semantic.SemanticToken;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Registers core built-in component tags following the orthogonal carrier + attachment model.
 */
public final class BuiltinComponents {
    private BuiltinComponents() {
    }

    public static ComponentRegistry createDefaultRegistry() {
        ComponentRegistry registry = new ComponentRegistry();
        registerAll(registry);
        return registry;
    }

    public static void registerAll(ComponentRegistry registry) {
        // Block-level components
        registry.registerBlock("Callout", BuiltinComponents::createCallout);
        registry.registerBlock("Recipe", BuiltinComponents::createBlockRecipe);
        registry.registerBlock("Tooltip", BuiltinComponents::createBlockTooltip);
        registry.registerBlock("Row", BuiltinComponents::createRow);
        registry.registerBlock("Column", BuiltinComponents::createColumn);
        registry.registerBlock("Grid", BuiltinComponents::createGrid);
        registry.registerBlock("Image", BuiltinComponents::createBlockImage);

        // Inline-level components
        registry.registerInline("Item", BuiltinComponents::createInlineItem);
        registry.registerInline("Recipe", BuiltinComponents::createInlineRecipe);
        registry.registerInline("Span", BuiltinComponents::createInlineSpan);
        registry.registerInline("Tooltip", BuiltinComponents::createInlineTooltip);
        registry.registerInline("Token", BuiltinComponents::createInlineToken);
        registry.registerInline("Stat", BuiltinComponents::createInlineStat);
        registry.registerInline("Image", BuiltinComponents::createInlineImage);
        registry.registerInline("Link", BuiltinComponents::createInlineLink);
    }

    private static Optional<BlockNode> createCallout(TagNode.Element el, CompileContext ctx) {
        String type = resolveStr(el.attr("type"), "info", el.span(), ctx).trim().toLowerCase();
        if (!type.equals("info") && !type.equals("tip") && !type.equals("warning") && !type.equals("danger")) {
            ctx.report(Diagnostic.warn("INVALID_CALLOUT_TYPE", "Unknown Callout type '" + type + "', defaulting to 'info'.", el.span()));
            type = "info";
        }
        List<BlockNode> inner = compileContainerBlocks(el, ctx);
        return Optional.of(new BlockNode.Callout(type, inner));
    }

    private static Optional<BlockNode> createRow(TagNode.Element el, CompileContext ctx) {
        int gap = clampInt(parsePositiveOrZeroInt(el.attr("gap"), 8, el.span(), ctx), 0, 32);
        List<BlockNode> children = compileContainerBlocks(el, ctx);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new BlockNode.RowBlock(gap, children));
    }

    private static Optional<BlockNode> createColumn(TagNode.Element el, CompileContext ctx) {
        int gap = clampInt(parsePositiveOrZeroInt(el.attr("gap"), 4, el.span(), ctx), 0, 32);
        List<BlockNode> children = compileContainerBlocks(el, ctx);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new BlockNode.ColumnBlock(gap, children));
    }

    private static Optional<BlockNode> createGrid(TagNode.Element el, CompileContext ctx) {
        int cols = clampInt(parsePositiveIntStrict(el.attr("cols"), 2, el.span(), ctx), 1, 6);
        int gap = clampInt(parsePositiveOrZeroInt(el.attr("gap"), 8, el.span(), ctx), 0, 32);
        List<BlockNode> children = compileContainerBlocks(el, ctx);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new BlockNode.GridBlock(cols, gap, children));
    }

    private static Optional<BlockNode> createBlockImage(TagNode.Element el, CompileContext ctx) {
        String src = resolveLocalTextureId(el.attr("src"), el.span(), ctx);
        if (src == null) {
            return Optional.empty();
        }
        int width = clampInt(parsePositiveIntStrict(el.attr("width"), 64, el.span(), ctx), 8, 512);
        int height = clampInt(parsePositiveIntStrict(el.attr("height"), width, el.span(), ctx), 8, 512);
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
        return Optional.of(new BlockNode.ImageBlock(src, width, height, hover));
    }

    private static Optional<BlockNode> createBlockRecipe(TagNode.Element el, CompileContext ctx) {
        String id = resolveResourceIdAttr(el.attr("id"), el.span(), ctx);
        if (id == null) {
            ctx.report(Diagnostic.warn("INVALID_RECIPE_ID", "<Recipe> requires a valid resource id.", el.span()));
            return Optional.empty();
        }
        float scale = parseScale(el.attr("scale"), 1.0f, 0.4f, 2.5f, el.span(), ctx);
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
        return Optional.of(new BlockNode.RecipeBlock(id, scale, hover));
    }

    private static Optional<BlockNode> createBlockTooltip(TagNode.Element el, CompileContext ctx) {
        Optional<InlineNode> inlineOpt = createInlineTooltip(el, TextStyle.PLAIN, ctx);
        return inlineOpt.map(inline -> new BlockNode.Paragraph(List.of(inline)));
    }

    private static Optional<InlineNode> createInlineItem(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String id = resolveResourceIdAttr(el.attr("id"), el.span(), ctx);
        if (id == null) {
            ctx.report(Diagnostic.warn("INVALID_ITEM_ID", "<Item> requires a valid resource id.", el.span()));
            return Optional.empty();
        }
        if (!ctx.isKnownItemId(id)) {
            ctx.report(Diagnostic.warn("UNKNOWN_ITEM_ID", "Item '" + id + "' is not registered.", el.span()));
            return Optional.empty();
        }

        int count = parsePositiveIntStrict(el.attr("count"), 1, el.span(), ctx);
        if (count <= 0) {
            return Optional.empty();
        }
        boolean slotFrame = "true".equalsIgnoreCase(resolveStr(el.attr("slot"), "false", el.span(), ctx));
        float scale = parseScale(el.attr("scale"), 1.0f, 0.5f, 3.0f, el.span(), ctx);

        // Pure carrier by default: hover is null unless explicitly attached via tooltip="..." or <Tooltip>.
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), id, count, el.span(), ctx);
        ClickAttachment click = parseClickAttr(resolveStr(el.attr("link"), null, el.span(), ctx));
        return Optional.of(new InlineNode.Item(id, count, slotFrame, scale, hover, click));
    }

    private static Optional<InlineNode> createInlineRecipe(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String id = resolveResourceIdAttr(el.attr("id"), el.span(), ctx);
        if (id == null) {
            ctx.report(Diagnostic.warn("INVALID_RECIPE_ID", "Inline <Recipe> requires a valid resource id.", el.span()));
            return Optional.empty();
        }
        float scale = parseScale(el.attr("scale"), 0.75f, 0.4f, 2.5f, el.span(), ctx);
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
        ClickAttachment click = parseClickAttr(resolveStr(el.attr("link"), null, el.span(), ctx));
        return Optional.of(new InlineNode.InlineRecipe(id, scale, hover, click));
    }

    private static Optional<InlineNode> createInlineSpan(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
        ClickAttachment click = parseClickAttr(resolveStr(el.attr("link"), null, el.span(), ctx));
        String underlineAttr = el.attr("underline");
        boolean underline = underlineAttr != null
                ? "true".equalsIgnoreCase(underlineAttr)
                : (hover != null || click != null);
        TextStyle style = inherited.withUnderline(underline || inherited.underline());
        List<InlineNode> children = ctx.compileTagChildrenAsInlines(stripFallbackChildren(el.children()), style);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new InlineNode.Group(children, hover, click));
    }

    private static Optional<InlineNode> createInlineLink(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String target = resolveStr(el.attr("to"), resolveStr(el.attr("href"), null, el.span(), ctx), el.span(), ctx);
        if (target == null || target.isBlank() || target.startsWith("http://") || target.startsWith("https://")) {
            ctx.report(Diagnostic.warn("INVALID_LINK_TARGET", "<Link> requires a local document id (external URLs disallowed).", el.span()));
            return Optional.empty();
        }
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
        ClickAttachment click = new ClickAttachment.DocumentLink(target.trim());
        TextStyle style = inherited.withUnderline(true);
        List<InlineNode> children = ctx.compileTagChildrenAsInlines(stripFallbackChildren(el.children()), style);
        if (children.isEmpty()) {
            children = List.of(new InlineNode.TextSpan(target.trim(), style));
        }
        return Optional.of(new InlineNode.Group(children, hover, click));
    }

    private static Optional<InlineNode> createInlineToken(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String tokenId = resolveStr(el.attr("id"), "", el.span(), ctx).trim();
        List<InlineNode> children = ctx.compileTagChildrenAsInlines(stripFallbackChildren(el.children()), inherited);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        Optional<SemanticToken> tokenOpt = ctx.resolveSemanticToken(tokenId);
        if (tokenOpt.isEmpty()) {
            ctx.report(Diagnostic.warn("UNKNOWN_SEMANTIC_TOKEN", "Semantic token '" + tokenId + "' is not defined; degrading to readable text.", el.span()));
            return Optional.of(new InlineNode.Group(children, null, null));
        }
        SemanticToken token = tokenOpt.get();
        HoverAttachment explicitHover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
        HoverAttachment hover = explicitHover != null
                ? explicitHover
                : (token.tooltip() != null && !token.tooltip().isBlank() ? new HoverAttachment.TextTooltip(token.tooltip()) : null);
        ClickAttachment click = parseClickAttr(resolveStr(el.attr("link"), null, el.span(), ctx));
        return Optional.of(new InlineNode.SemanticSpan(token.id(), token.style(), children, hover, click));
    }

    private static Optional<InlineNode> createInlineStat(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String tokenId = resolveStr(el.attr("token"), resolveStr(el.attr("id"), "", el.span(), ctx), el.span(), ctx).trim();
        String rawVal = el.attr("value");
        String displayValue;
        if (rawVal == null || rawVal.isBlank()) {
            displayValue = "?";
            ctx.report(Diagnostic.warn("MISSING_STAT_VALUE", "<Stat> requires a 'value' attribute.", el.span()));
        } else if (VariableResolver.isSinglePlaceholder(rawVal)) {
            Optional<TypedValue> tv = ctx.resolveTypedAttr(rawVal, el.span());
            displayValue = tv.map(TypedValue::asDisplayString).orElse("?");
        } else {
            displayValue = ctx.resolveStringAttr(rawVal, el.span());
        }

        Optional<SemanticToken> tokenOpt = ctx.resolveSemanticToken(tokenId);
        String styleName = "";
        String unit = resolveStr(el.attr("unit"), "", el.span(), ctx);
        String label = resolveStr(el.attr("label"), "", el.span(), ctx);
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);

        if (tokenOpt.isPresent()) {
            SemanticToken token = tokenOpt.get();
            styleName = token.style();
            if (unit.isBlank()) {
                unit = token.unit();
            }
            if (label.isBlank()) {
                label = token.label();
            }
            if (hover == null && token.tooltip() != null && !token.tooltip().isBlank()) {
                hover = new HoverAttachment.TextTooltip(token.tooltip());
            }
        } else if (!tokenId.isBlank()) {
            ctx.report(Diagnostic.warn("UNKNOWN_SEMANTIC_TOKEN", "Semantic token '" + tokenId + "' is not defined; rendering stat value plainly.", el.span()));
        }

        boolean showLabel = "true".equalsIgnoreCase(resolveStr(el.attr("showLabel"), "false", el.span(), ctx));
        ClickAttachment click = parseClickAttr(resolveStr(el.attr("link"), null, el.span(), ctx));
        return Optional.of(new InlineNode.StatBadge(tokenId, styleName, displayValue, unit, label, showLabel, hover, click));
    }

    private static Optional<InlineNode> createInlineImage(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String src = resolveLocalTextureId(el.attr("src"), el.span(), ctx);
        if (src == null) {
            return Optional.empty();
        }
        int width = clampInt(parsePositiveIntStrict(el.attr("width"), 16, el.span(), ctx), 8, 128);
        int height = clampInt(parsePositiveIntStrict(el.attr("height"), width, el.span(), ctx), 8, 128);
        HoverAttachment hover = parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
        ClickAttachment click = parseClickAttr(resolveStr(el.attr("link"), null, el.span(), ctx));
        return Optional.of(new InlineNode.InlineImage(src, width, height, hover, click));
    }

    private static Optional<InlineNode> createInlineTooltip(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        TagNode.Element triggerEl = el.findDirectChild("Trigger");
        TagNode.Element contentEl = el.findDirectChild("Content");

        HoverAttachment hover;
        List<TagNode> triggerNodes;
        if (triggerEl != null && contentEl != null) {
            triggerNodes = triggerEl.children();
            List<BlockNode> contentBlocks = contentEl.rawInnerText() != null && !contentEl.rawInnerText().isBlank()
                    ? ctx.parseBlocks(contentEl.rawInnerText(), contentEl.span().startLine())
                    : ctx.compileTagChildrenAsBlocks(contentEl.children());
            if (contentBlocks.isEmpty()) {
                return Optional.empty();
            }
            hover = new HoverAttachment.DocumentTooltip(contentBlocks);
        } else {
            triggerNodes = stripFallbackChildren(el.children());
            hover = parseTooltipShorthandAttrs(el, ctx);
        }

        if (hover == null) {
            ctx.report(Diagnostic.warn("EMPTY_TOOLTIP", "<Tooltip> has neither <Trigger>/<Content> nor shorthand attribute (item/recipe/text).", el.span()));
            return Optional.empty();
        }

        ClickAttachment click = parseClickAttr(resolveStr(el.attr("link"), null, el.span(), ctx));
        List<InlineNode> triggerInlines = ctx.compileTagChildrenAsInlines(triggerNodes, inherited);
        if (triggerInlines.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new InlineNode.Group(triggerInlines, hover, click));
    }

    private static List<BlockNode> compileContainerBlocks(TagNode.Element el, CompileContext ctx) {
        if (el.rawInnerText() != null && !el.rawInnerText().isBlank() && el.findDirectChild("Fallback") == null) {
            return ctx.parseBlocks(el.rawInnerText(), el.span().startLine());
        }
        return ctx.compileTagChildrenAsBlocks(stripFallbackChildren(el.children()));
    }

    private static HoverAttachment parseTooltipShorthandAttrs(TagNode.Element el, CompileContext ctx) {
        if (el.attr("recipe") != null) {
            String recipeId = resolveResourceIdAttr(el.attr("recipe"), el.span(), ctx);
            if (recipeId == null) {
                ctx.report(Diagnostic.warn("INVALID_RECIPE_ID", "Invalid recipe id in <Tooltip>.", el.span()));
                return null;
            }
            float scale = parseScale(el.attr("scale"), 0.85f, 0.4f, 2.5f, el.span(), ctx);
            return new HoverAttachment.RecipeTooltip(recipeId, scale);
        }
        if (el.attr("item") != null) {
            String itemId = resolveResourceIdAttr(el.attr("item"), el.span(), ctx);
            if (itemId == null) {
                ctx.report(Diagnostic.warn("INVALID_ITEM_ID", "Invalid item id in <Tooltip>.", el.span()));
                return null;
            }
            int count = parsePositiveIntStrict(el.attr("count"), 1, el.span(), ctx);
            return new HoverAttachment.ItemTooltip(itemId, Math.max(1, count));
        }
        if (el.attr("text") != null) {
            return new HoverAttachment.TextTooltip(ctx.resolveStringAttr(el.attr("text"), el.span()));
        }
        return parseTooltipAttr(resolveStr(el.attr("tooltip"), null, el.span(), ctx), null, 1, el.span(), ctx);
    }

    static HoverAttachment parseTooltipAttr(
            String raw,
            String selfItemId,
            int selfCount,
            SourceSpan span,
            CompileContext ctx
    ) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.equalsIgnoreCase("none") || trimmed.equalsIgnoreCase("false")) {
            return null;
        }
        if (trimmed.equalsIgnoreCase("item") || trimmed.equalsIgnoreCase("true")) {
            if (selfItemId != null) {
                return new HoverAttachment.ItemTooltip(selfItemId, selfCount);
            }
            ctx.report(Diagnostic.warn("INVALID_TOOLTIP_ATTR", "tooltip='item' requires an <Item> carrier or explicit 'item:<id>'.", span));
            return null;
        }
        if (trimmed.startsWith("item:")) {
            String target = trimmed.substring("item:".length()).trim();
            if (ctx.isValidResourceId(target)) {
                return new HoverAttachment.ItemTooltip(target, 1);
            }
            ctx.report(Diagnostic.warn("INVALID_TOOLTIP_ATTR", "Invalid item id in tooltip attribute: " + target, span));
            return null;
        }
        if (trimmed.startsWith("recipe:")) {
            String spec = trimmed.substring("recipe:".length()).trim();
            float scale = 0.85f;
            int atIdx = spec.lastIndexOf('@');
            if (atIdx > 0) {
                scale = parseScale(spec.substring(atIdx + 1), 0.85f, 0.4f, 2.5f, span, ctx);
                spec = spec.substring(0, atIdx).trim();
            }
            if (ctx.isValidResourceId(spec)) {
                return new HoverAttachment.RecipeTooltip(spec, scale);
            }
            ctx.report(Diagnostic.warn("INVALID_TOOLTIP_ATTR", "Invalid recipe id in tooltip attribute: " + spec, span));
            return null;
        }
        if (trimmed.startsWith("text:")) {
            return new HoverAttachment.TextTooltip(trimmed.substring("text:".length()));
        }
        return new HoverAttachment.TextTooltip(trimmed);
    }

    private static String resolveLocalTextureId(String raw, SourceSpan span, CompileContext ctx) {
        if (raw == null || raw.isBlank()) {
            ctx.report(Diagnostic.warn("INVALID_IMAGE_SRC", "<Image> requires a local resource pack texture id.", span));
            return null;
        }
        String resolved = resolveStr(raw, "", span, ctx).trim();
        if (resolved.startsWith("http://") || resolved.startsWith("https://") || resolved.startsWith("file://") || resolved.contains("..")) {
            ctx.report(Diagnostic.warn("SECURITY_DISALLOWED_IMAGE_SRC", "Disallowed external/traversal image src: " + resolved, span));
            return null;
        }
        if (!ctx.isValidResourceId(resolved)) {
            ctx.report(Diagnostic.warn("INVALID_IMAGE_SRC", "Invalid texture resource id: " + resolved, span));
            return null;
        }
        return resolved;
    }

    private static String resolveResourceIdAttr(String raw, SourceSpan span, CompileContext ctx) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String val;
        if (VariableResolver.isSinglePlaceholder(raw)) {
            Optional<TypedValue> tv = ctx.resolveTypedAttr(raw, span);
            if (tv.isEmpty() || !(tv.get() instanceof TypedValue.TextVal textVal)) {
                if (tv.isPresent()) {
                    ctx.report(Diagnostic.warn("VARIABLE_TYPE_MISMATCH", "Expected string resource id for variable '" + raw + "'.", span));
                }
                return null;
            }
            val = textVal.value().trim();
        } else {
            val = raw.trim();
        }
        return ctx.isValidResourceId(val) ? val : null;
    }

    private static String resolveStr(String raw, String fallback, SourceSpan span, CompileContext ctx) {
        if (raw == null) {
            return fallback;
        }
        return ctx.resolveStringAttr(raw, span);
    }

    private static ClickAttachment parseClickAttr(String link) {
        if (link == null || link.isBlank()) {
            return null;
        }
        return new ClickAttachment.DocumentLink(link.trim());
    }

    private static int parsePositiveIntStrict(String raw, int defaultVal, SourceSpan span, CompileContext ctx) {
        if (raw == null || raw.isBlank()) {
            return defaultVal;
        }
        if (VariableResolver.isSinglePlaceholder(raw)) {
            Optional<TypedValue> tv = ctx.resolveTypedAttr(raw, span);
            if (tv.isEmpty()) {
                return -1;
            }
            OptionalInt intOpt = tv.get().asInt();
            if (intOpt.isEmpty() || intOpt.getAsInt() <= 0) {
                ctx.report(Diagnostic.warn("VARIABLE_TYPE_MISMATCH", "Expected positive integer for variable '" + raw + "', got: " + tv.get().asDisplayString(), span));
                return -1;
            }
            return intOpt.getAsInt();
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                ctx.report(Diagnostic.warn("INVALID_INT_ATTR", "Expected positive integer, got: " + raw, span));
                return -1;
            }
            return val;
        } catch (NumberFormatException e) {
            ctx.report(Diagnostic.warn("INVALID_INT_ATTR", "Invalid integer attribute: " + raw, span));
            return -1;
        }
    }

    private static int parsePositiveOrZeroInt(String raw, int defaultVal, SourceSpan span, CompileContext ctx) {
        if (raw == null || raw.isBlank()) {
            return defaultVal;
        }
        try {
            return Math.max(0, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            ctx.report(Diagnostic.warn("INVALID_INT_ATTR", "Invalid integer attribute: " + raw, span));
            return defaultVal;
        }
    }

    private static float parseScale(String raw, float defaultVal, float min, float max, SourceSpan span, CompileContext ctx) {
        if (raw == null || raw.isBlank()) {
            return defaultVal;
        }
        if (VariableResolver.isSinglePlaceholder(raw)) {
            Optional<TypedValue> tv = ctx.resolveTypedAttr(raw, span);
            if (tv.isEmpty() || tv.get().asFloat().isEmpty()) {
                if (tv.isPresent()) {
                    ctx.report(Diagnostic.warn("VARIABLE_TYPE_MISMATCH", "Expected number for scale variable '" + raw + "'.", span));
                }
                return defaultVal;
            }
            float val = tv.get().asFloat().get();
            return Math.max(min, Math.min(max, val));
        }
        try {
            float val = Float.parseFloat(raw.trim());
            if (!Float.isFinite(val) || val < min || val > max) {
                ctx.report(Diagnostic.warn("OUT_OF_RANGE_SCALE", "Scale " + raw + " clamped to [" + min + ", " + max + "].", span));
                return Math.max(min, Math.min(max, Float.isFinite(val) ? val : defaultVal));
            }
            return val;
        } catch (NumberFormatException e) {
            ctx.report(Diagnostic.warn("INVALID_SCALE_ATTR", "Invalid scale attribute: " + raw, span));
            return defaultVal;
        }
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static List<TagNode> stripFallbackChildren(List<TagNode> children) {
        List<TagNode> result = new ArrayList<>(children.size());
        for (TagNode child : children) {
            if (child instanceof TagNode.Element el && el.name().equals("Fallback")) {
                continue;
            }
            result.add(child);
        }
        return result;
    }
}
