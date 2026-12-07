package io.github._1nsaneeee.mcmc.api;

import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.data.TypedValue;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.BindingEntry;
import io.github._1nsaneeee.mcmc.resource.ItemTooltipBindings.Mode;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Public, script-friendly (KubeJS / Java mod) API for runtime item tooltip bindings,
 * single-instance {@code minecraft:custom_data} tagging, and dynamic template variable injection.
 */
public final class McmcTooltipApi {
    public static final String KEY_DOC = "mcmc_doc";
    public static final String KEY_ID = "mcmc_id";
    public static final String KEY_MODE = "mcmc_mode";
    public static final String KEY_WIDTH = "mcmc_width";
    public static final String KEY_THEME = "mcmc_theme";
    public static final String KEY_SHIFT = "mcmc_shift";
    public static final String KEY_SHIFT_HINT = "mcmc_shift_hint";

    private static final String DEFAULT_THEME = "markup:dark_host";
    private static final String DEFAULT_NAMESPACE = "local";

    private static final AtomicLong NEXT_TOKEN = new AtomicLong(1);
    private static final List<PredicateRule> PREDICATE_RULES = new CopyOnWriteArrayList<>();
    private static final Map<String, StampedEntry> RUNTIME_BY_INSTANCE = new ConcurrentHashMap<>();
    private static final Map<String, StampedEntry> RUNTIME_BY_ITEM = new ConcurrentHashMap<>();
    private static final Map<String, StampedEntry> RUNTIME_BY_TAG = new ConcurrentSkipListMap<>();
    private static final List<ContextProvider> CONTEXT_PROVIDERS = new CopyOnWriteArrayList<>();

    private record StampedEntry(long token, BindingEntry entry) {
    }

    private record PredicateRule(long token, Predicate<ItemStack> matcher, BindingEntry entry) {
    }

    private record ContextProvider(long token, Function<ItemStack, Map<String, Object>> callback) {
    }

    private McmcTooltipApi() {
    }

    public record TooltipSpec(
            String resourceId,
            String mode,
            int width,
            String themeId,
            boolean requireShift,
            String shiftHint
    ) {
        public static TooltipSpec replace(String documentId) {
            return replace(documentId, ItemTooltipBindings.DEFAULT_WIDTH);
        }

        public static TooltipSpec replace(String documentId, int width) {
            return new TooltipSpec(documentId, "replace", width, DEFAULT_THEME, false, null);
        }

        public static TooltipSpec append(String documentId) {
            return new TooltipSpec(documentId, "append", ItemTooltipBindings.DEFAULT_WIDTH, DEFAULT_THEME, false, null);
        }

        public static TooltipSpec replaceAttributes(String documentId) {
            return new TooltipSpec(documentId, "replace_attributes", ItemTooltipBindings.DEFAULT_WIDTH, DEFAULT_THEME, false, null);
        }

        public static TooltipSpec fromMap(Map<String, Object> opts) {
            return fromMap(opts, "replace");
        }

        public static TooltipSpec fromMap(Map<String, Object> opts, String defaultMode) {
            if (opts == null || opts.isEmpty()) {
                return new TooltipSpec("", defaultMode, ItemTooltipBindings.DEFAULT_WIDTH, DEFAULT_THEME, false, null);
            }
            String doc = firstString(opts, "resource", "document", "doc");
            String mode = firstString(opts, "mode");
            int width = opts.get("width") instanceof Number n ? n.intValue() : ItemTooltipBindings.DEFAULT_WIDTH;
            String theme = firstString(opts, "theme");
            boolean shift = opts.get("requireShift") instanceof Boolean b ? b
                    : (opts.get("shift") instanceof Boolean b2 && b2);
            String shiftHint = firstString(opts, "shiftHint");
            return new TooltipSpec(
                    doc == null ? "" : doc,
                    mode == null ? defaultMode : mode,
                    width,
                    theme == null ? DEFAULT_THEME : theme,
                    shift,
                    shiftHint
            );
        }

        private static String firstString(Map<String, Object> opts, String... keys) {
            for (String k : keys) {
                Object v = opts.get(k);
                if (v != null) {
                    String s = String.valueOf(v).trim();
                    if (!s.isEmpty()) {
                        return s;
                    }
                }
            }
            return null;
        }

        public BindingEntry toBindingEntry(String source) {
            String normDoc = McmcDocumentApi.normalizeId(resourceId);
            String doc = normDoc == null ? "" : normDoc;
            String theme = (themeId == null || themeId.isBlank()) ? DEFAULT_THEME : themeId.trim();
            Mode parsedMode = Mode.parse(mode, Mode.APPEND);
            int clampedWidth = Math.max(120, Math.min(360, width <= 0 ? ItemTooltipBindings.DEFAULT_WIDTH : width));
            return new BindingEntry(doc, theme, DEFAULT_NAMESPACE, parsedMode, clampedWidth, requireShift, shiftHint, !doc.isEmpty(), source);
        }
    }

    // ---- Runtime registration (identity-safe Runnable undo handles) ----

    public static Runnable bindInstanceId(String instanceId, String docId, String mode, int width) {
        return bindInstanceId(instanceId, new TooltipSpec(docId, mode, width, DEFAULT_THEME, false, null));
    }

    public static Runnable bindInstanceId(String instanceId, TooltipSpec spec) {
        if (instanceId == null || instanceId.isBlank() || spec == null) {
            return () -> { };
        }
        String key = normalizeInstanceId(instanceId);
        return registerBinding(RUNTIME_BY_INSTANCE, key, spec.toBindingEntry("runtime:id:" + key));
    }

    public static void unbindInstanceId(String instanceId) {
        if (instanceId != null && !instanceId.isBlank()) {
            RUNTIME_BY_INSTANCE.remove(normalizeInstanceId(instanceId));
        }
    }

    public static Runnable bindItem(String itemId, String docId, String mode, int width) {
        return bindItem(itemId, new TooltipSpec(docId, mode, width, DEFAULT_THEME, false, null));
    }

    public static Runnable bindItem(String itemId, TooltipSpec spec) {
        if (itemId == null || itemId.isBlank() || spec == null) {
            return () -> { };
        }
        String key = itemId.trim().toLowerCase(Locale.ROOT);
        return registerBinding(RUNTIME_BY_ITEM, key, spec.toBindingEntry("runtime:item:" + key));
    }

    public static void unbindItem(String itemId) {
        if (itemId != null && !itemId.isBlank()) {
            RUNTIME_BY_ITEM.remove(itemId.trim().toLowerCase(Locale.ROOT));
        }
    }

    public static Runnable bindTag(String tagId, String docId, String mode, int width) {
        return bindTag(tagId, new TooltipSpec(docId, mode, width, DEFAULT_THEME, false, null));
    }

    public static Runnable bindTag(String tagId, TooltipSpec spec) {
        if (tagId == null || tagId.isBlank() || spec == null) {
            return () -> { };
        }
        String norm = tagId.trim().toLowerCase(Locale.ROOT);
        String key = norm.startsWith("#") ? norm.substring(1) : norm;
        return registerBinding(RUNTIME_BY_TAG, key, spec.toBindingEntry("runtime:tag:#" + key));
    }

    public static void unbindTag(String tagId) {
        if (tagId != null && !tagId.isBlank()) {
            String norm = tagId.trim().toLowerCase(Locale.ROOT);
            RUNTIME_BY_TAG.remove(norm.startsWith("#") ? norm.substring(1) : norm);
        }
    }

    public static Runnable bindPredicate(Predicate<ItemStack> matcher, String docId, String mode, int width) {
        return bindPredicate(matcher, new TooltipSpec(docId, mode, width, DEFAULT_THEME, false, null));
    }

    public static Runnable bindPredicate(Predicate<ItemStack> matcher, TooltipSpec spec) {
        if (matcher == null || spec == null) {
            return () -> { };
        }
        BindingEntry entry = spec.toBindingEntry("runtime:predicate");
        if (!canRegister(entry)) {
            return () -> { };
        }
        PredicateRule rule = new PredicateRule(NEXT_TOKEN.getAndIncrement(), matcher, entry);
        PREDICATE_RULES.add(rule);
        return () -> PREDICATE_RULES.remove(rule);
    }

    public static Runnable registerContextProvider(Function<ItemStack, Map<String, Object>> provider) {
        if (provider == null) {
            return () -> { };
        }
        ContextProvider registration = new ContextProvider(NEXT_TOKEN.getAndIncrement(), provider);
        CONTEXT_PROVIDERS.add(registration);
        return () -> CONTEXT_PROVIDERS.remove(registration);
    }

    private static Runnable registerBinding(Map<String, StampedEntry> bindings, String key, BindingEntry binding) {
        if (key.isBlank() || !canRegister(binding)) {
            return () -> { };
        }
        StampedEntry entry = new StampedEntry(NEXT_TOKEN.getAndIncrement(), binding);
        bindings.put(key, entry);
        return () -> bindings.remove(key, entry);
    }

    private static boolean canRegister(BindingEntry binding) {
        if (!binding.enabled()) {
            McmcMod.LOGGER.warn("Ignoring Markup tooltip binding without a document ({})", binding.source());
        }
        return binding.enabled();
    }

    public static void clearRuntimeRegistrations() {
        PREDICATE_RULES.clear();
        RUNTIME_BY_INSTANCE.clear();
        RUNTIME_BY_ITEM.clear();
        RUNTIME_BY_TAG.clear();
        CONTEXT_PROVIDERS.clear();
    }

    // ---- Single-instance ItemStack tagging helpers ----

    public static ItemStack tagInstance(ItemStack stack, String instanceId) {
        if (stack == null || stack.isEmpty() || instanceId == null || instanceId.isBlank()) {
            return stack;
        }
        String norm = normalizeInstanceId(instanceId);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(KEY_ID, norm));
        return stack;
    }

    public static ItemStack untagInstance(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return stack;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY_ID));
        return stack;
    }

    public static ItemStack attachDocument(ItemStack stack, String documentId, String mode, int width) {
        String normDoc = McmcDocumentApi.normalizeId(documentId);
        if (stack == null || stack.isEmpty() || normDoc == null) {
            return stack;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(KEY_DOC, normDoc);
            if (mode != null && !mode.isBlank()) {
                tag.putString(KEY_MODE, mode.trim());
            }
            if (width > 0) {
                tag.putInt(KEY_WIDTH, Math.max(120, Math.min(360, width)));
            }
        });
        return stack;
    }

    public static ItemStack attachDocument(ItemStack stack, Map<String, Object> options) {
        if (stack == null || stack.isEmpty() || options == null || options.isEmpty()) {
            return stack;
        }
        BindingEntry binding = TooltipSpec.fromMap(options).toBindingEntry("custom_data");
        if (!binding.enabled()) {
            return stack;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(KEY_DOC, binding.resourceId());
            tag.putString(KEY_MODE, binding.mode().name().toLowerCase(Locale.ROOT));
            tag.putInt(KEY_WIDTH, binding.width());
            tag.putString(KEY_THEME, binding.themeId());
            tag.putBoolean(KEY_SHIFT, binding.requireShift());
            if (binding.shiftHint() != null && !binding.shiftHint().isBlank()) {
                tag.putString(KEY_SHIFT_HINT, binding.shiftHint());
            } else {
                tag.remove(KEY_SHIFT_HINT);
            }
        });
        return stack;
    }

    public static ItemStack detachDocument(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return stack;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove(KEY_DOC);
            tag.remove(KEY_MODE);
            tag.remove(KEY_WIDTH);
            tag.remove(KEY_THEME);
            tag.remove(KEY_SHIFT);
            tag.remove(KEY_SHIFT_HINT);
        });
        return stack;
    }

    // ---- Internal resolution used by ItemTooltipTakeoverHandler ----

    public static Optional<BindingEntry> resolveBinding(
            ItemStack stack,
            String itemId,
            Predicate<String> hasTag,
            ItemTooltipBindings jsonBindings
    ) {
        // Tier 1: Single-instance inline custom_data.mcmc_doc
        Optional<BindingEntry> inlineDoc = resolveInlineCustomData(stack);
        if (inlineDoc.isPresent()) {
            return inlineDoc;
        }

        // Tier 2: Runtime predicate matchers (isolated against broken scripts)
        if (stack != null && !stack.isEmpty()) {
            for (PredicateRule rule : PREDICATE_RULES) {
                try {
                    if (rule.matcher().test(stack)) {
                        return Optional.of(rule.entry()).filter(BindingEntry::enabled);
                    }
                } catch (RuntimeException ex) {
                    McmcMod.LOGGER.warn("Markup tooltip predicate failed for {}: {}", itemId, ex.getMessage());
                }
            }
        }

        // Tier 3: Single-instance ID
        String instanceId = readInstanceId(stack);
        if (instanceId != null) {
            StampedEntry runtimeInstance = RUNTIME_BY_INSTANCE.get(instanceId);
            if (runtimeInstance != null) {
                return Optional.of(runtimeInstance.entry()).filter(BindingEntry::enabled);
            }
            Optional<BindingEntry> jsonInstance = jsonBindings.inspectInstance(instanceId);
            if (jsonInstance.isPresent()) {
                return jsonInstance.filter(BindingEntry::enabled);
            }
        }

        // Tier 4: Exact item ID
        String normItem = itemId == null ? "" : itemId.trim().toLowerCase(Locale.ROOT);
        StampedEntry runtimeItem = RUNTIME_BY_ITEM.get(normItem);
        if (runtimeItem != null) {
            return Optional.of(runtimeItem.entry()).filter(BindingEntry::enabled);
        }
        Optional<BindingEntry> jsonItem = jsonBindings.inspect(normItem);
        if (jsonItem.isPresent()) {
            return jsonItem.filter(BindingEntry::enabled);
        }

        // Tier 5: Item tag
        if (hasTag != null) {
            for (Map.Entry<String, StampedEntry> entry : RUNTIME_BY_TAG.entrySet()) {
                if (hasTag.test(entry.getKey())) {
                    return Optional.of(entry.getValue().entry()).filter(BindingEntry::enabled);
                }
            }
            return jsonBindings.resolve(normItem, null, hasTag);
        }
        return Optional.empty();
    }

    public static String readInstanceId(ItemStack stack) {
        CompoundTag tag = readCustomDataTag(stack);
        if (tag == null || !tag.contains(KEY_ID)) {
            return null;
        }
        String raw = tag.getString(KEY_ID);
        return raw.isBlank() ? null : normalizeInstanceId(raw);
    }

    public static Optional<BindingEntry> resolveInlineCustomData(ItemStack stack) {
        CompoundTag tag = readCustomDataTag(stack);
        if (tag == null || !tag.contains(KEY_DOC)) {
            return Optional.empty();
        }
        String doc = McmcDocumentApi.normalizeId(tag.getString(KEY_DOC));
        if (doc == null) {
            return Optional.empty();
        }
        String modeStr = tag.contains(KEY_MODE) ? tag.getString(KEY_MODE) : "replace";
        int width = tag.contains(KEY_WIDTH) ? tag.getInt(KEY_WIDTH) : ItemTooltipBindings.DEFAULT_WIDTH;
        String theme = tag.contains(KEY_THEME) ? tag.getString(KEY_THEME) : DEFAULT_THEME;
        boolean shift = tag.contains(KEY_SHIFT) && tag.getBoolean(KEY_SHIFT);
        String shiftHint = tag.contains(KEY_SHIFT_HINT) ? tag.getString(KEY_SHIFT_HINT) : null;
        return Optional.of(new TooltipSpec(doc, modeStr, width, theme, shift, shiftHint).toBindingEntry("custom_data:" + doc));
    }

    public static Map<String, TypedValue> collectExtraVariables(ItemStack stack) {
        if (CONTEXT_PROVIDERS.isEmpty() || stack == null || stack.isEmpty()) {
            return Map.of();
        }
        Map<String, TypedValue> out = new LinkedHashMap<>();
        for (ContextProvider provider : CONTEXT_PROVIDERS) {
            try {
                Map<String, Object> supplied = provider.callback().apply(stack);
                if (supplied == null || supplied.isEmpty()) {
                    continue;
                }
                supplied.forEach((k, v) -> {
                    if (k != null && !k.isBlank() && v != null) {
                        out.put(k, toTypedValue(v));
                    }
                });
            } catch (RuntimeException ex) {
                McmcMod.LOGGER.warn("Markup item variable provider failed: {}", ex.getMessage());
            }
        }
        return out;
    }

    public static TypedValue toTypedValue(Object value) {
        if (value instanceof TypedValue tv) {
            return tv;
        }
        if (value instanceof Boolean b) {
            return new TypedValue.BoolVal(b);
        }
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return new TypedValue.IntVal(((Number) value).longValue());
        }
        if (value instanceof Number n) {
            double number = n.doubleValue();
            // Script numbers can arrive as doubles even when they represent integer arguments.
            if ((n instanceof Double || n instanceof Float) && number == Math.rint(number)
                    && number >= Long.MIN_VALUE && number < 0x1.0p63) {
                return new TypedValue.IntVal((long) number);
            }
            return new TypedValue.DecimalVal(number);
        }
        return new TypedValue.TextVal(String.valueOf(value));
    }

    private static CompoundTag readCustomDataTag(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        return customData == null || customData.isEmpty() ? null : customData.copyTag();
    }

    private static String normalizeInstanceId(String raw) {
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        return norm.startsWith(ItemTooltipBindings.INSTANCE_PREFIX)
                ? norm.substring(ItemTooltipBindings.INSTANCE_PREFIX.length())
                : norm;
    }
}
