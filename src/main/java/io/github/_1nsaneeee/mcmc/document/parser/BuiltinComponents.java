package io.github._1nsaneeee.mcmc.document.parser;

import io.github._1nsaneeee.mcmc.api.CompileContext;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry;
import io.github._1nsaneeee.mcmc.api.ComponentRegistry.Attribute;
import io.github._1nsaneeee.mcmc.config.McmcClientConfig;
import io.github._1nsaneeee.mcmc.data.ItemContextData;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.data.VariableResolver;
import io.github._1nsaneeee.mcmc.document.diagnostic.Diagnostic;
import io.github._1nsaneeee.mcmc.document.diagnostic.SourceSpan;
import io.github._1nsaneeee.mcmc.document.ir.BlockNode;
import io.github._1nsaneeee.mcmc.document.ir.BoxStyle;
import io.github._1nsaneeee.mcmc.document.ir.ClickAttachment;
import io.github._1nsaneeee.mcmc.document.ir.HoverAttachment;
import io.github._1nsaneeee.mcmc.document.ir.InlineNode;
import io.github._1nsaneeee.mcmc.document.ir.NodeAttachments;
import io.github._1nsaneeee.mcmc.document.ir.TextStyle;
import io.github._1nsaneeee.mcmc.render.McmcImageManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.text.NumberFormat;
import java.math.BigDecimal;

import static io.github._1nsaneeee.mcmc.api.ComponentRegistry.Attribute.attr;
import static io.github._1nsaneeee.mcmc.api.ComponentRegistry.Attribute.derived;
import static io.github._1nsaneeee.mcmc.api.ComponentRegistry.Attribute.oneOf;

/**
 * Registers built-in atomic primitives, orthogonal property handlers, and higher-level components
 * lowered purely into compositions of atomic primitives.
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
        // Orthogonal property handlers (work on ANY tag)
        registry.registerProperty("tooltip", BuiltinComponents::handleTooltipProperty, "tooltip-spec");
        registry.registerProperty("link", BuiltinComponents::handleLinkProperty, "document-id");

        Attribute[] tooltip = {attr("recipe", "resource-id"), attr("scale", "number", "1"),
                attr("item", "resource-id"), attr("count", "integer", "1"), attr("text", "string")};
        Attribute[] stats = {attr("cols", "integer", "1"), derived("gap", "integer", "6 if cols > 1, otherwise 2")};

        // Block-level primitives & lowered components
        registry.registerBlock("Box", BuiltinComponents::createBox, attr("bg", "color"), attr("border", "color"),
                attr("accent", "color"), derived("accentWidth", "integer", "3 with accent, otherwise 0"),
                attr("pad", "integer", "6"), attr("minHeight", "integer", "0"), attr("width", "integer", "0"));
        registry.registerBlock("Callout", BuiltinComponents::createCallout,
                oneOf("type", "info", "info", "tip", "warning", "danger"));
        registry.registerBlock("Recipe", "none", BuiltinComponents::createBlockRecipe, attr("id", "resource-id"), attr("scale", "number", "1"));
        registry.registerBlock("Tooltip", "blocks", BuiltinComponents::createBlockTooltip, tooltip);
        registry.registerBlock("Row", "blocks", BuiltinComponents::createRow, attr("gap", "integer", "8"),
                oneOf("align", "start", "start", "center", "end"),
                oneOf("justify", "start", "start", "center", "end", "space-between"), attr("wrap", "boolean", "false"));
        registry.registerBlock("Column", "blocks", BuiltinComponents::createColumn,
                attr("gap", "integer", "4"), attr("width", "integer", "0"),
                attr("grow", "integer", "1"), attr("minWidth", "integer", "0"), attr("maxWidth", "integer", "0"));
        registry.registerBlock("Grid", "blocks", BuiltinComponents::createGrid, attr("cols", "integer", "2"), attr("gap", "integer", "8"));
        registry.registerBlock("StatList", "blocks", BuiltinComponents::createStatList, stats);
        registry.registerBlock("ItemModifiers", "none", BuiltinComponents::createItemModifiers,
                oneOf("slot", "mainhand", "any", "mainhand", "offhand", "hand", "feet", "legs", "chest", "head", "body", "armor"),
                attr("template", "resource-id", ""));
        registry.registerBlock("When", "blocks", BuiltinComponents::createWhen,
                attr("has", "variable", ""),
                attr("var", "variable", ""),
                attr("eq", "string", ""),
                attr("gt", "number", ""),
                attr("lt", "number", ""),
                attr("not", "boolean", "false"));
        registry.registerBlock("Stats", "blocks", BuiltinComponents::createStatList, stats);
        registry.registerBlock("Image", "none", BuiltinComponents::createBlockImage, attr("src", "texture-id"),
                attr("width", "integer", "64"), derived("height", "integer", "width"));
        registry.registerBlock("Separator", "none", BuiltinComponents::createSeparator,
                oneOf("direction", "horizontal", "horizontal", "vertical"),
                attr("color", "color", "divider.dark"),
                attr("thickness", "integer", "1"),
                attr("length", "integer", "16"),
                attr("label", "string", ""));

        // Inline-level primitives & lowered components
        registry.registerInline("Item", "none", BuiltinComponents::createInlineItem, attr("id", "item-id-or-self"),
                attr("self", "boolean", "false"), attr("count", "integer", "1"), attr("slot", "boolean", "false"),
                attr("scale", "number", "1"), attr("components", "snbt", ""), attr("nbt", "snbt", ""));
        registry.registerInline("Icon", "none", BuiltinComponents::createInlineIcon, derived("src", "icon-spec", "name"),
                attr("name", "icon-spec"), attr("size", "integer", "9"), attr("color", "color"));
        registry.registerInline("Recipe", "none", BuiltinComponents::createInlineRecipe, attr("id", "resource-id"), attr("scale", "number", "0.75"));
        registry.registerInline("Span", "inlines", BuiltinComponents::createInlineSpan,
                derived("underline", "boolean", "true with tooltip or link, otherwise false"),
                attr("color", "color", ""),
                attr("bg", "color", ""));
        registry.registerInline("Tooltip", "inlines", BuiltinComponents::createInlineTooltip, tooltip);
        registry.registerInline("Stat", "scalar", BuiltinComponents::createInlineStat, attr("value", "scalar"),
                attr("icon", "icon-spec", ""), attr("color", "color", ""), attr("bold", "boolean", "false"),
                oneOf("format", "plain", "plain", "number", "integer", "percent"),
                attr("unit", "string", ""), attr("label", "string", ""),
                attr("labelKey", "translation-key", ""), attr("showLabel", "boolean", "false"));
        registry.registerInline("Image", "none", BuiltinComponents::createInlineImage, attr("src", "texture-id"),
                attr("width", "integer", "16"), derived("height", "integer", "width"));
        registry.registerInline("Link", "inlines", BuiltinComponents::createInlineLink, derived("to", "document-id", "href"), attr("href", "document-id"));
    }

    private static NodeAttachments handleTooltipProperty(
            TagNode.Element el,
            String rawValue,
            NodeAttachments current,
            CompileContext ctx
    ) {
        String resolved = ctx.resolveStringAttr(rawValue, el.span());
        String selfItemId = null;
        int selfCount = 1;
        String selfComponents = null;
        if (el.name().equals("Item")) {
            selfItemId = resolveResourceIdAttr(isSelfItem(el) ? "{{ item.id }}" : el.attr("id"), el.span(), ctx);
            int c = parsePositiveIntStrict(el.attr("count"), 1, el.span(), ctx);
            if (c > 0) {
                selfCount = c;
            }
            String compRaw = resolveStr(el.attr("components"), resolveStr(el.attr("nbt"), "", el.span(), ctx), el.span(), ctx).trim();
            if (!compRaw.isEmpty()) {
                selfComponents = compRaw;
            }
        }
        HoverAttachment hover = parseTooltipAttr(resolved, selfItemId, selfCount, selfComponents, el.span(), ctx);
        return current.withHover(hover);
    }

    private static NodeAttachments handleLinkProperty(
            TagNode.Element el,
            String rawValue,
            NodeAttachments current,
            CompileContext ctx
    ) {
        String resolved = ctx.resolveStringAttr(rawValue, el.span());
        if (resolved == null || resolved.isBlank() || resolved.startsWith("http://") || resolved.startsWith("https://")) {
            return current;
        }
        return current.withClick(new ClickAttachment.DocumentLink(resolved.trim()));
    }

    private static Optional<BlockNode> createBox(TagNode.Element el, CompileContext ctx) {
        String bg = resolveStr(el.attr("bg"), null, el.span(), ctx);
        String border = resolveStr(el.attr("border"), null, el.span(), ctx);
        String accent = resolveStr(el.attr("accent"), null, el.span(), ctx);
        int accentW = accent != null ? clampInt(parsePositiveOrZeroInt(el.attr("accentWidth"), 3, el.span(), ctx), 1, 8) : 0;
        int pad = clampInt(parsePositiveOrZeroInt(el.attr("pad"), 6, el.span(), ctx), 0, 32);
        int padLeft = accentW > 0 ? pad + accentW + 1 : pad;
        int minH = clampInt(parsePositiveOrZeroInt(el.attr("minHeight"), 0, el.span(), ctx), 0, 512);
        int fixedW = clampInt(parsePositiveOrZeroInt(el.attr("width"), 0, el.span(), ctx), 0, 512);
        NodeAttachments att = ctx.resolveProperties(el);
        List<BlockNode> children = compileContainerBlocks(el, ctx);
        BoxStyle style = new BoxStyle(bg, border, accent, accentW, pad, pad, pad, padLeft, minH, fixedW);
        return Optional.of(new BlockNode.Box(style, children, att.hover(), att.click()));
    }

    /**
     * <Callout> lowers directly into an atomic Box primitive.
     */
    private static Optional<BlockNode> createCallout(TagNode.Element el, CompileContext ctx) {
        String type = resolveStr(el.attr("type"), "info", el.span(), ctx).trim().toLowerCase();
        if (!type.equals("info") && !type.equals("tip") && !type.equals("warning") && !type.equals("danger")) {
            ctx.report(Diagnostic.warn("INVALID_CALLOUT_TYPE", "Unknown Callout type '" + type + "', defaulting to 'info'.", el.span()));
            type = "info";
        }
        NodeAttachments att = ctx.resolveProperties(el);
        List<BlockNode> inner = compileContainerBlocks(el, ctx);
        return Optional.of(new BlockNode.Box(BoxStyle.callout(type), inner, att.hover(), att.click()));
    }

    private static Optional<BlockNode> createRow(TagNode.Element el, CompileContext ctx) {
        int gap = clampInt(parsePositiveOrZeroInt(el.attr("gap"), 8, el.span(), ctx), 0, 32);
        List<BlockNode> children = compileContainerBlocks(el, ctx);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        List<BlockNode.Flex.FlexChild> flexChildren = new ArrayList<>(children.size());
        for (BlockNode child : children) {
            int fixedW = child instanceof BlockNode.Box box ? Math.max(0, box.style().fixedWidth()) : 0;
            flexChildren.add(new BlockNode.Flex.FlexChild(child, fixedW));
        }
        BlockNode.Flex.RowOptions options = null;
        if (el.attr("align") != null || el.attr("justify") != null || el.attr("wrap") != null) {
            String align = resolveStr(el.attr("align"), "start", el.span(), ctx);
            String justify = resolveStr(el.attr("justify"), "start", el.span(), ctx);
            String wrap = resolveStr(el.attr("wrap"), "false", el.span(), ctx);
            if (!List.of("start", "center", "end").contains(align)
                    || !List.of("start", "center", "end", "space-between").contains(justify)
                    || !List.of("true", "false").contains(wrap)) {
                ctx.report(Diagnostic.warn("INVALID_ROW", "Invalid align, justify or wrap.", el.span()));
            } else {
                options = new BlockNode.Flex.RowOptions(BlockNode.Flex.Align.valueOf(align.toUpperCase(java.util.Locale.ROOT)),
                        BlockNode.Flex.Justify.valueOf(justify.replace('-', '_').toUpperCase(java.util.Locale.ROOT)),
                        Boolean.parseBoolean(wrap));
            }
        }
        BlockNode flex = new BlockNode.Flex(BlockNode.Flex.Axis.HORIZONTAL, gap, flexChildren, false, options, null);
        return Optional.of(withBlockProperties(flex, el, ctx));
    }

    private static Optional<BlockNode> createColumn(TagNode.Element el, CompileContext ctx) {
        int gap = clampInt(parsePositiveOrZeroInt(el.attr("gap"), 4, el.span(), ctx), 0, 32);
        int fixedW = clampInt(parsePositiveOrZeroInt(el.attr("width"), 0, el.span(), ctx), 0, 512);
        List<BlockNode> children = compileContainerBlocks(el, ctx);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        BlockNode.Flex col = BlockNode.Flex.column(gap, children);
        if (fixedW == 0 && (el.attr("grow") != null || el.attr("minWidth") != null || el.attr("maxWidth") != null)) {
            int grow = clampInt(parsePositiveOrZeroInt(el.attr("grow"), 1, el.span(), ctx), 0, 100);
            int min = clampInt(parsePositiveOrZeroInt(el.attr("minWidth"), 0, el.span(), ctx), 0, 512);
            int max = clampInt(parsePositiveOrZeroInt(el.attr("maxWidth"), 0, el.span(), ctx), 0, 512);
            if (max > 0 && min > max) {
                ctx.report(Diagnostic.warn("INVALID_WIDTH", "minWidth exceeds maxWidth.", el.span()));
                max = min;
            }
            col = new BlockNode.Flex(col.axis(), gap, col.children(), false, null, new BlockNode.Flex.Sizing(grow, min, max));
        }
        if (fixedW > 0) {
            NodeAttachments att = ctx.resolveProperties(el);
            BoxStyle wrapper = new BoxStyle(null, null, null, 0, 0, 0, 0, 0, 0, fixedW);
            return Optional.of(new BlockNode.Box(wrapper, List.of(col), att.hover(), att.click()));
        }
        return Optional.of(withBlockProperties(col, el, ctx));
    }

    private static Optional<BlockNode> createGrid(TagNode.Element el, CompileContext ctx) {
        int cols = clampInt(parsePositiveIntStrict(el.attr("cols"), 2, el.span(), ctx), 1, 6);
        int gap = clampInt(parsePositiveOrZeroInt(el.attr("gap"), 8, el.span(), ctx), 0, 32);
        List<BlockNode> children = compileContainerBlocks(el, ctx);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(withBlockProperties(BlockNode.Grid.simple(cols, gap, children), el, ctx));
    }

    /**
     * <StatList> / <Stats> lowers into a bullet-free compact vertical Flex (cols=1) or Grid (cols>=2),
     * turning each non-empty line into a clean RPG/LOL-style stat entry without Markdown list bullets.
     */
    private static Optional<BlockNode> createStatList(TagNode.Element el, CompileContext ctx) {
        int cols = clampInt(parsePositiveIntStrict(el.attr("cols"), 1, el.span(), ctx), 1, 4);
        int gap = clampInt(parsePositiveOrZeroInt(el.attr("gap"), cols > 1 ? 6 : 2, el.span(), ctx), 0, 24);
        String raw = el.bodyWithoutFallback();
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        List<BlockNode> items = new ArrayList<>();
        String[] lines = raw.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String trimmed = lines[i].trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                trimmed = trimmed.substring(2).trim();
            }
            if (trimmed.isEmpty()) {
                continue;
            }
            List<InlineNode> inlines = ctx.parseInlines(trimmed, el.bodyStartLine() + i, TextStyle.PLAIN);
            if (!inlines.isEmpty()) {
                items.add(BlockNode.Flow.paragraph(inlines));
            }
        }
        if (items.isEmpty()) {
            return Optional.empty();
        }
        BlockNode layout = cols > 1 ? BlockNode.Grid.simple(cols, gap, items) : BlockNode.Flex.column(gap, items);
        return Optional.of(withBlockProperties(layout, el, ctx));
    }

    private static BlockNode withBlockProperties(BlockNode node, TagNode.Element el, CompileContext ctx) {
        NodeAttachments attachments = ctx.resolveProperties(el);
        if (attachments.hover() == null && attachments.click() == null) {
            return node;
        }
        return new BlockNode.Box(BoxStyle.PLAIN, List.of(node), attachments.hover(), attachments.click());
    }

    private static Optional<BlockNode> createItemModifiers(TagNode.Element el, CompileContext ctx) {
        var modifiers = ctx.resolveTypedAttr("{{ item.modifiers }}", el.span()).orElse(null);
        if (!(modifiers instanceof ItemContextData.ModifierList list)) {
            return Optional.empty();
        }
        String slot = resolveStr(el.attr("slot"), "mainhand", el.span(), ctx);
        String templateRef = resolveStr(el.attr("template"), "", el.span(), ctx).trim();
        List<BlockNode> rows = new ArrayList<>();
        for (var entry : list.entries()) {
            if (!entry.appliesTo(slot)) {
                continue;
            }
            String label = entry.translationKey() ? ctx.translate(entry.displayKey()) : entry.displayKey();
            BigDecimal amount = BigDecimal.valueOf(entry.amount());
            String suffix = switch (entry.operation()) {
                case ADD_VALUE -> "";
                case ADD_MULTIPLIED_BASE -> "% " + ctx.translate("markup.modifier.of_base");
                case ADD_MULTIPLIED_TOTAL -> "% " + ctx.translate("markup.modifier.of_total");
            };
            if (entry.operation() != ItemContextData.Operation.ADD_VALUE) {
                amount = amount.movePointRight(2);
            }
            amount = amount.setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
            if (amount.signum() == 0) {
                amount = BigDecimal.ZERO;
            }
            String signed = (amount.signum() > 0 ? "+" : "") + amount.toPlainString();
            if (!templateRef.isEmpty()) {
                java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
                params.put("label", label);
                params.put("value", signed + suffix);
                params.put("rawAmount", amount.toPlainString());
                params.put("operation", entry.operation().name().toLowerCase());
                params.put("attributeId", entry.attributeId());
                params.put("slot", entry.slotGroup());
                params.put("positive", amount.signum() >= 0 ? "true" : "false");
                rows.addAll(ctx.expandTemplate(templateRef, params, el.span()));
                continue;
            }
            String colorRef = amount.signum() < 0 ? "callout.danger.accent" : "callout.info.accent";
            rows.add(BlockNode.Flow.paragraph(List.of(
                    new InlineNode.TextSpan(label + ": " + signed + suffix, TextStyle.PLAIN, colorRef, null, null)
            )));
        }
        return rows.isEmpty() ? Optional.empty() : Optional.of(withBlockProperties(BlockNode.Flex.column(2, rows), el, ctx));
    }

    /**
     * <When> conditionally renders its inner blocks based on read-only variable presence or simple comparison.
     * Non-Turing-complete: supports has, var + (eq | gt | lt), and not="true".
     */
    private static Optional<BlockNode> createWhen(TagNode.Element el, CompileContext ctx) {
        String hasVar = resolveStr(el.attr("has"), "", el.span(), ctx).trim();
        String targetVar = resolveStr(el.attr("var"), "", el.span(), ctx).trim();
        String eqVal = el.attr("eq") != null ? resolveStr(el.attr("eq"), "", el.span(), ctx) : null;
        String gtVal = el.attr("gt") != null ? resolveStr(el.attr("gt"), "", el.span(), ctx).trim() : null;
        String ltVal = el.attr("lt") != null ? resolveStr(el.attr("lt"), "", el.span(), ctx).trim() : null;
        boolean negate = "true".equalsIgnoreCase(resolveStr(el.attr("not"), "false", el.span(), ctx).trim());

        boolean matched = false;
        if (!hasVar.isEmpty()) {
            matched = isTruthy(ctx.lookupVariable(hasVar).orElse(null));
        } else if (!targetVar.isEmpty()) {
            TypedValue tv = ctx.lookupVariable(targetVar).orElse(null);
            if (tv != null) {
                if (eqVal != null) {
                    matched = eqVal.equals(tv.asDisplayString());
                } else if (gtVal != null || ltVal != null) {
                    Optional<Float> numOpt = tv.asFloat();
                    if (numOpt.isPresent()) {
                        double actual = numOpt.get();
                        boolean ok = true;
                        if (gtVal != null && !gtVal.isEmpty()) {
                            try {
                                ok = actual > Double.parseDouble(gtVal);
                            } catch (NumberFormatException ignored) {
                                ok = false;
                            }
                        }
                        if (ok && ltVal != null && !ltVal.isEmpty()) {
                            try {
                                ok = actual < Double.parseDouble(ltVal);
                            } catch (NumberFormatException ignored) {
                                ok = false;
                            }
                        }
                        matched = ok;
                    }
                } else {
                    matched = isTruthy(tv);
                }
            }
        }

        if (negate) {
            matched = !matched;
        }
        TagNode.Element alternative = el.findDirectChild("Else");
        if (!matched && alternative == null) return Optional.empty();
        List<BlockNode> children;
        if (alternative == null) {
            children = compileContainerBlocks(el, ctx);
        } else {
            if (el.children().stream().filter(n -> n instanceof TagNode.Element e && e.name().equals("Else")).count() > 1) {
                ctx.report(Diagnostic.warn("DUPLICATE_ELSE", "Only the first Else branch is used.", alternative.span()));
            }
            children = matched ? ctx.parseBlocks(dedentContainerBody(el.bodyWithout("Fallback", "Else")), el.bodyStartLine())
                    : compileContainerBlocks(alternative, ctx);
            if (children.isEmpty()) return Optional.of(BlockNode.Empty.INSTANCE);
        }
        if (children.isEmpty()) {
            return Optional.empty();
        }
        BlockNode result = children.size() == 1 ? children.getFirst() : BlockNode.Flex.column(2, children);
        return Optional.of(withBlockProperties(result, el, ctx));
    }

    private static boolean isTruthy(TypedValue value) {
        if (value == null) {
            return false;
        }
        if (value instanceof TypedValue.BoolVal b) {
            return b.value();
        }
        if (value instanceof TypedValue.IntVal i) {
            return i.value() != 0;
        }
        if (value instanceof TypedValue.DecimalVal d) {
            return d.value() != 0.0;
        }
        if (value instanceof TypedValue.TextVal t) {
            return !t.value().isBlank();
        }
        if (value instanceof TypedValue.Rows rows) {
            return !rows.entries().isEmpty();
        }
        if (value instanceof ItemContextData.ModifierList list) {
            return !list.entries().isEmpty();
        }
        return true;
    }

    private static Optional<BlockNode> createBlockImage(TagNode.Element el, CompileContext ctx) {
        String src = resolveImageSrc(el.attr("src"), el.span(), ctx);
        if (src == null) {
            return Optional.empty();
        }
        int width = clampInt(parsePositiveIntStrict(el.attr("width"), 64, el.span(), ctx), 8, 512);
        String rawH = el.attr("height");
        int height = (rawH == null || rawH.isBlank()) ? 0 : clampInt(parsePositiveIntStrict(rawH, width, el.span(), ctx), 8, 512);
        NodeAttachments att = ctx.resolveProperties(el);
        return Optional.of(BlockNode.Flow.paragraph(List.of(
                new InlineNode.Graphic(src, width, height, null, att.hover(), att.click())
        )));
    }

    /**
     * <Separator /> lowers into atomic Box / Flex primitives (zero new IR):
     *   - horizontal (default): full-width rule, optionally with a centered label.
     *   - vertical: fixed-width rule inside <Row> using leftAccentWidth as thickness and minHeight as length.
     */
    private static Optional<BlockNode> createSeparator(TagNode.Element el, CompileContext ctx) {
        String dir = resolveStr(el.attr("direction"), "horizontal", el.span(), ctx).trim().toLowerCase();
        String color = resolveStr(el.attr("color"), "divider.dark", el.span(), ctx).trim();
        if (color.isEmpty()) {
            color = "divider.dark";
        }
        int thickness = clampInt(parsePositiveIntStrict(el.attr("thickness"), 1, el.span(), ctx), 1, 6);
        int length = clampInt(parsePositiveIntStrict(el.attr("length"), 16, el.span(), ctx), 4, 256);
        String label = resolveStr(el.attr("label"), "", el.span(), ctx).trim();
        NodeAttachments att = ctx.resolveProperties(el);

        if ("vertical".equals(dir)) {
            BoxStyle style = new BoxStyle(null, null, color, thickness, 0, 0, 0, 0, length, thickness);
            return Optional.of(new BlockNode.Box(style, List.of(), att.hover(), att.click()));
        }

        BoxStyle lineStyle = new BoxStyle(color, null, null, 0, 0, 0, 0, 0, thickness);
        BlockNode line = new BlockNode.Box(lineStyle, List.of(), null, null);
        if (label.isEmpty()) {
            return Optional.of(new BlockNode.Box(lineStyle, List.of(), att.hover(), att.click()));
        }

        BlockNode paddedLine = new BlockNode.Box(new BoxStyle(null, null, null, 0, 4, 0, 0, 0, 0), List.of(line), null, null);
        BlockNode labelBlock = BlockNode.Flow.paragraph(List.of(
                new InlineNode.TextSpan(label, TextStyle.PLAIN, "text.muted", null, null)
        ));
        BlockNode flex = new BlockNode.Flex(
                BlockNode.Flex.Axis.HORIZONTAL,
                6,
                List.of(
                        new BlockNode.Flex.FlexChild(paddedLine, 0),
                        new BlockNode.Flex.FlexChild(labelBlock, BlockNode.Flex.FlexChild.FIT_CONTENT),
                        new BlockNode.Flex.FlexChild(paddedLine, 0)
                ),
                false
        );
        return Optional.of(withBlockProperties(flex, el, ctx));
    }

    private static Optional<BlockNode> createBlockRecipe(TagNode.Element el, CompileContext ctx) {
        String id = resolveResourceIdAttr(el.attr("id"), el.span(), ctx);
        if (id == null) {
            ctx.report(Diagnostic.warn("INVALID_RECIPE_ID", "<Recipe> requires a valid resource id.", el.span()));
            return Optional.empty();
        }
        float scale = parseScale(el.attr("scale"), 1.0f, 0.4f, 2.5f, el.span(), ctx);
        NodeAttachments att = ctx.resolveProperties(el);
        TagNode.Element fallback = el.findDirectChild("Fallback");
        List<BlockNode> fallbackBlocks = fallback == null ? List.of()
                : ctx.parseBlocks(fallback.rawInnerText(), fallback.bodyStartLine());
        if (fallback != null && fallbackBlocks.isEmpty()) {
            // An explicitly empty fallback still takes precedence over the layout's default.
            fallbackBlocks = List.of(BlockNode.Empty.INSTANCE);
        }
        return Optional.of(new BlockNode.External("recipe", id, scale, att.hover(), att.click(), fallbackBlocks));
    }

    private static Optional<BlockNode> createBlockTooltip(TagNode.Element el, CompileContext ctx) {
        Optional<InlineNode> inlineOpt = createInlineTooltip(el, TextStyle.PLAIN, ctx);
        return inlineOpt.map(inline -> BlockNode.Flow.paragraph(List.of(inline)));
    }

    private static Optional<InlineNode> createInlineItem(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        boolean self = isSelfItem(el);
        if (self && ctx.resolveTypedAttr("{{ item.id }}", el.span()).isEmpty()) {
            return Optional.empty();
        }
        String id = self ? InlineNode.Item.SELF : resolveResourceIdAttr(el.attr("id"), el.span(), ctx);
        if (id == null) {
            ctx.report(Diagnostic.warn("INVALID_ITEM_ID", "<Item> requires a valid resource id.", el.span()));
            return Optional.empty();
        }
        if (!self && !ctx.isKnownItemId(id)) {
            ctx.report(Diagnostic.warn("UNKNOWN_ITEM_ID", "Item '" + id + "' is not registered.", el.span()));
            return Optional.empty();
        }

        int count = parsePositiveIntStrict(el.attr("count"), 1, el.span(), ctx);
        if (count <= 0) {
            return Optional.empty();
        }
        boolean slotFrame = "true".equalsIgnoreCase(resolveStr(el.attr("slot"), "false", el.span(), ctx));
        float scale = parseScale(el.attr("scale"), 1.0f, 0.5f, 3.0f, el.span(), ctx);
        String compRaw = resolveStr(el.attr("components"), resolveStr(el.attr("nbt"), "", el.span(), ctx), el.span(), ctx).trim();
        String componentsSpec = compRaw.isEmpty() ? null : compRaw;

        // Pure carrier by default: attachments come exclusively from TagPropertyHandlers.
        NodeAttachments att = ctx.resolveProperties(el);
        return Optional.of(new InlineNode.Item(id, count, slotFrame, scale, componentsSpec, att.hover(), att.click()));
    }

    private static boolean isSelfItem(TagNode.Element el) {
        return "true".equalsIgnoreCase(el.attr("self")) || InlineNode.Item.SELF.equals(el.attr("id"));
    }

    private static Optional<InlineNode> createInlineIcon(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String src = resolveStr(el.attr("src"), resolveStr(el.attr("name"), "", el.span(), ctx), el.span(), ctx).trim();
        if (src.isBlank()) {
            ctx.report(Diagnostic.warn("INVALID_ICON_SRC", "<Icon> requires a 'src' or 'name' attribute.", el.span()));
            return Optional.empty();
        }
        if (!src.startsWith("icon:") && !src.startsWith("item:") && !src.startsWith("theme:") && !src.contains(":")) {
            src = "icon:" + src;
        }
        if (src.startsWith("http://") || src.startsWith("https://") || src.contains("..")) {
            ctx.report(Diagnostic.warn("SECURITY_DISALLOWED_ICON_SRC", "Disallowed icon src: " + src, el.span()));
            return Optional.empty();
        }
        int size = clampInt(parsePositiveIntStrict(el.attr("size"), 9, el.span(), ctx), 6, 32);
        String colorRef = resolveStr(el.attr("color"), null, el.span(), ctx);
        NodeAttachments att = ctx.resolveProperties(el);
        return Optional.of(new InlineNode.Graphic(src, size, size, colorRef, att.hover(), att.click()));
    }

    private static Optional<InlineNode> createInlineRecipe(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String id = resolveResourceIdAttr(el.attr("id"), el.span(), ctx);
        if (id == null) {
            ctx.report(Diagnostic.warn("INVALID_RECIPE_ID", "Inline <Recipe> requires a valid resource id.", el.span()));
            return Optional.empty();
        }
        float scale = parseScale(el.attr("scale"), 0.75f, 0.4f, 2.5f, el.span(), ctx);
        NodeAttachments att = ctx.resolveProperties(el);
        TagNode.Element fallback = el.findDirectChild("Fallback");
        List<InlineNode> fallbackInlines = fallback == null ? List.of()
                : ctx.parseInlines(fallback.rawInnerText(), fallback.bodyStartLine(), inherited);
        if (fallback != null && fallbackInlines.isEmpty()) {
            fallbackInlines = List.of(new InlineNode.TextSpan("", inherited));
        }
        return Optional.of(new InlineNode.External("recipe", id, scale, att.hover(), att.click(), fallbackInlines));
    }

    private static Optional<InlineNode> createInlineSpan(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        NodeAttachments att = ctx.resolveProperties(el);
        String underlineAttr = el.attr("underline");
        boolean underline = underlineAttr != null
                ? "true".equalsIgnoreCase(underlineAttr)
                : (att.hover() != null || att.click() != null);
        String colorRef = resolveStr(el.attr("color"), "", el.span(), ctx).trim();
        String bgRef = resolveStr(el.attr("bg"), "", el.span(), ctx).trim();
        TextStyle style = inherited.withUnderline(underline || inherited.underline());
        List<InlineNode> children = ctx.compileTagChildrenAsInlines(stripFallbackChildren(el.children()), style);
        if (children.isEmpty()) {
            return Optional.empty();
        }
        if (!colorRef.isEmpty() || !bgRef.isEmpty()) {
            children = applySpanColors(children, colorRef.isEmpty() ? null : colorRef, bgRef.isEmpty() ? null : bgRef);
        }
        return Optional.of(new InlineNode.Group(children, att.hover(), att.click()));
    }

    private static List<InlineNode> applySpanColors(List<InlineNode> nodes, String colorRef, String bgColorRef) {
        List<InlineNode> out = new ArrayList<>(nodes.size());
        for (InlineNode node : nodes) {
            if (node instanceof InlineNode.TextSpan ts) {
                out.add(new InlineNode.TextSpan(
                        ts.text(),
                        ts.style(),
                        ts.colorRef() != null ? ts.colorRef() : colorRef,
                        ts.bgColorRef() != null ? ts.bgColorRef() : bgColorRef,
                        ts.hover(),
                        ts.click()
                ));
            } else if (node instanceof InlineNode.Group g) {
                out.add(new InlineNode.Group(
                        applySpanColors(g.children(), colorRef, bgColorRef),
                        g.hover(),
                        g.click()
                ));
            } else {
                out.add(node);
            }
        }
        return out;
    }

    private static Optional<InlineNode> createInlineLink(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String target = resolveStr(el.attr("to"), resolveStr(el.attr("href"), null, el.span(), ctx), el.span(), ctx);
        if (target == null || target.isBlank() || target.startsWith("http://") || target.startsWith("https://")) {
            ctx.report(Diagnostic.warn("INVALID_LINK_TARGET", "<Link> requires a local document id (external URLs disallowed).", el.span()));
            return Optional.empty();
        }
        NodeAttachments att = ctx.resolveProperties(el).withClick(new ClickAttachment.DocumentLink(target.trim()));
        TextStyle style = inherited.withUnderline(true);
        List<InlineNode> children = ctx.compileTagChildrenAsInlines(stripFallbackChildren(el.children()), style);
        if (children.isEmpty()) {
            children = List.of(new InlineNode.TextSpan(target.trim(), style));
        }
        return Optional.of(new InlineNode.Group(children, att.hover(), att.click()));
    }

    /**
     * <Stat> formats a numeric/scalar value with optional icon, color, unit, and label.
     */
    private static Optional<InlineNode> createInlineStat(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String rawVal = el.attr("value");
        if (rawVal == null || rawVal.isBlank()) {
            String body = el.bodyWithoutFallback();
            if (body != null && !body.isBlank()) {
                rawVal = body.trim();
            }
        }
        String displayValue;
        TypedValue value = null;
        if (rawVal == null || rawVal.isBlank()) {
            displayValue = "?";
            ctx.report(Diagnostic.warn("MISSING_STAT_VALUE", "<Stat> requires a 'value' attribute.", el.span()));
        } else if (VariableResolver.isSinglePlaceholder(rawVal)) {
            value = ctx.resolveTypedAttr(rawVal, el.span()).orElse(null);
            displayValue = value == null ? "?" : value.asDisplayString();
        } else {
            displayValue = ctx.resolveStringAttr(rawVal, el.span());
        }
        String format = resolveStr(el.attr("format"), "plain", el.span(), ctx);
        if (!format.equals("plain")) {
            displayValue = formatStat(displayValue, value, format, el, ctx);
            if (displayValue == null) {
                return Optional.empty();
            }
        }

        String iconSpec = resolveStr(el.attr("icon"), "", el.span(), ctx).trim();
        if (!iconSpec.isBlank() && !iconSpec.startsWith("icon:") && !iconSpec.startsWith("item:") && !iconSpec.contains(":")) {
            iconSpec = "icon:" + iconSpec;
        }
        String colorRef = resolveStr(el.attr("color"), "", el.span(), ctx).trim();
        String effColor = colorRef.isBlank() ? null : colorRef;
        boolean bold = "true".equalsIgnoreCase(resolveStr(el.attr("bold"), "false", el.span(), ctx));
        String unit = resolveStr(el.attr("unit"), "", el.span(), ctx);
        String label = resolveStr(el.attr("label"), "", el.span(), ctx);
        String labelKey = resolveStr(el.attr("labelKey"), "", el.span(), ctx);
        NodeAttachments att = ctx.resolveProperties(el);

        if (!labelKey.isBlank()) {
            String translated = ctx.translate(labelKey);
            if (!translated.equals(labelKey) || label.isBlank()) {
                label = translated;
            }
        }

        boolean showLabel = "true".equalsIgnoreCase(resolveStr(el.attr("showLabel"), "false", el.span(), ctx));
        StringBuilder sb = new StringBuilder();
        if (showLabel && !label.isBlank()) {
            sb.append(label).append(' ');
        }
        sb.append(displayValue);
        if (!unit.isBlank()) {
            sb.append(' ').append(unit);
        }

        List<InlineNode> composed = new ArrayList<>(2);
        if (!iconSpec.isBlank()) {
            composed.add(new InlineNode.Graphic(iconSpec, 9, 9, effColor, null, null));
        }
        composed.add(new InlineNode.TextSpan(sb.toString(), bold ? inherited.withBold(true) : inherited, effColor, null, null));
        return Optional.of(new InlineNode.Group(composed, att.hover(), att.click()));
    }

    private static String formatStat(String literal, TypedValue value, String format, TagNode.Element el, CompileContext ctx) {
        NumberFormat formatter = switch (format) {
            case "number" -> NumberFormat.getNumberInstance(ctx.locale());
            case "integer" -> NumberFormat.getIntegerInstance(ctx.locale());
            case "percent" -> NumberFormat.getPercentInstance(ctx.locale());
            default -> null;
        };
        if (formatter == null) {
            ctx.report(Diagnostic.warn("INVALID_STAT_FORMAT", "Unknown Stat format '" + format + "'.", el.span()));
            return null;
        }
        try {
            if (value instanceof TypedValue.IntVal integer) {
                return formatter.format(integer.value());
            }
            double number = value instanceof TypedValue.DecimalVal decimal ? decimal.value()
                    : value == null ? Double.parseDouble(literal.trim()) : Double.NaN;
            if (Double.isFinite(number)) {
                return formatter.format(number);
            }
        } catch (NumberFormatException ignored) {
            // Non-numeric values use the component's fallback.
        }
        ctx.report(Diagnostic.warn("INVALID_STAT_NUMBER", "Stat format '" + format + "' requires a number.", el.span()));
        return null;
    }

    private static Optional<InlineNode> createInlineImage(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        String src = resolveImageSrc(el.attr("src"), el.span(), ctx);
        if (src == null) {
            return Optional.empty();
        }
        int width = clampInt(parsePositiveIntStrict(el.attr("width"), 16, el.span(), ctx), 8, 128);
        String rawH = el.attr("height");
        int height = (rawH == null || rawH.isBlank()) ? 0 : clampInt(parsePositiveIntStrict(rawH, width, el.span(), ctx), 8, 128);
        NodeAttachments att = ctx.resolveProperties(el);
        return Optional.of(new InlineNode.Graphic(src, width, height, null, att.hover(), att.click()));
    }

    private static Optional<InlineNode> createInlineTooltip(TagNode.Element el, TextStyle inherited, CompileContext ctx) {
        TagNode.Element triggerEl = el.findDirectChild("Trigger");
        TagNode.Element contentEl = el.findDirectChild("Content");

        HoverAttachment hover;
        List<TagNode> triggerNodes;
        if (triggerEl != null && contentEl != null) {
            triggerNodes = triggerEl.children();
            List<BlockNode> contentBlocks = contentEl.rawInnerText() != null && !contentEl.rawInnerText().isBlank()
                    ? ctx.parseBlocks(contentEl.rawInnerText(), contentEl.bodyStartLine())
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

        NodeAttachments att = ctx.resolveProperties(el);
        List<InlineNode> triggerInlines = ctx.compileTagChildrenAsInlines(triggerNodes, inherited);
        if (triggerInlines.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new InlineNode.Group(triggerInlines, hover, att.click()));
    }

    private static List<BlockNode> compileContainerBlocks(TagNode.Element el, CompileContext ctx) {
        String body = el.bodyWithoutFallback();
        if (body != null) {
            return ctx.parseBlocks(dedentContainerBody(body), el.bodyStartLine());
        }
        return ctx.compileTagChildrenAsBlocks(stripFallbackChildren(el.children()));
    }

    /**
     * Strips common leading whitespace across non-blank lines inside XML container bodies
     * so nested indentation (4+ spaces) is not misinterpreted as a CommonMark indented code block.
     */
    static String dedentContainerBody(String body) {
        String[] lines = body.split("\n", -1);
        int minIndent = Integer.MAX_VALUE;
        for (String line : lines) {
            int i = 0;
            while (i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) {
                i++;
            }
            if (i < line.length()) {
                minIndent = Math.min(minIndent, i);
                if (minIndent == 0) {
                    return body;
                }
            }
        }
        if (minIndent == Integer.MAX_VALUE || minIndent == 0) {
            return body;
        }
        StringBuilder sb = new StringBuilder(body.length());
        for (int idx = 0; idx < lines.length; idx++) {
            if (idx > 0) {
                sb.append('\n');
            }
            String line = lines[idx];
            if (line.length() >= minIndent && line.substring(0, minIndent).isBlank()) {
                sb.append(line.substring(minIndent));
            } else {
                sb.append(line.stripLeading());
            }
        }
        return sb.toString();
    }

    private static HoverAttachment parseTooltipShorthandAttrs(TagNode.Element el, CompileContext ctx) {
        if (el.attr("recipe") != null) {
            String recipeId = resolveResourceIdAttr(el.attr("recipe"), el.span(), ctx);
            if (recipeId == null) {
                ctx.report(Diagnostic.warn("INVALID_RECIPE_ID", "Invalid recipe id in <Tooltip>.", el.span()));
                return null;
            }
            float scale = parseScale(el.attr("scale"), 1.0f, 0.4f, 2.5f, el.span(), ctx);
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
        return parseTooltipAttr(raw, selfItemId, selfCount, null, span, ctx);
    }

    static HoverAttachment parseTooltipAttr(
            String raw,
            String selfItemId,
            int selfCount,
            String selfComponentsSpec,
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
                return new HoverAttachment.ItemTooltip(selfItemId, selfCount, selfComponentsSpec);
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
            float scale = 1.0f;
            int atIdx = spec.lastIndexOf('@');
            if (atIdx > 0) {
                scale = parseScale(spec.substring(atIdx + 1), 1.0f, 0.4f, 2.5f, span, ctx);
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

    public static String resolveImageSrc(String raw, SourceSpan span, CompileContext ctx) {
        if (raw == null || raw.isBlank()) {
            ctx.report(Diagnostic.warn("INVALID_IMAGE_SRC", "<Image> requires a texture id, local:<path>, or allowed https:// URL.", span));
            return null;
        }
        String resolved = resolveStr(raw, "", span, ctx).trim();
        if (resolved.contains("..") || resolved.startsWith("file://") || resolved.startsWith("http://")) {
            ctx.report(Diagnostic.warn("SECURITY_DISALLOWED_IMAGE_SRC", "Disallowed external/traversal image src: " + resolved, span));
            return null;
        }
        if (McmcImageManager.isLocalImageSpec(resolved)) {
            return resolved;
        }
        if (McmcImageManager.isRemoteImageSpec(resolved)) {
            if (McmcClientConfig.active().isRemoteImageUrlAllowed(resolved)) {
                return resolved;
            }
            ctx.report(Diagnostic.warn("SECURITY_DISALLOWED_IMAGE_SRC",
                    "Remote image blocked by client.json policy (enable allowRemoteImages + allowedImageHosts): " + resolved, span));
            return null;
        }
        if (!ctx.isValidResourceId(resolved)) {
            ctx.report(Diagnostic.warn("INVALID_IMAGE_SRC", "Invalid image src: " + resolved, span));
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
