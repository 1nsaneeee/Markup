package io.github._1nsaneeee.mcmc.render;

import com.mojang.brigadier.StringReader;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared native recipe renderer for both embedded document blocks/inlines and hover tooltip cards.
 * Supports pluggable RecipeRenderProvider backends (Core vanilla crafting/smelting by default;
 * optional JEI integration can register a higher-priority provider to render all modded recipes).
 */
public final class RecipeRenderer {
    // Tight content bounds with zero wasted margin (outer container supplies padding)
    private static final int CRAFTING_BASE_WIDTH = 102;
    private static final int CRAFTING_BASE_HEIGHT = 54;
    private static final int SMELTING_BASE_WIDTH = 68;
    private static final int SMELTING_BASE_HEIGHT = 38;
    private static final int MISSING_BASE_WIDTH = 104;
    private static final int MISSING_BASE_HEIGHT = 18;

    private static volatile List<RecipeRenderProvider> providers = List.of();
    private static final Map<String, ItemStack> COMPONENT_ITEM_CACHE = new ConcurrentHashMap<>();
    private static final int MAX_COMPONENT_CACHE = 256;

    static {
        registerProvider(new VanillaRecipeRenderProvider());
    }

    private RecipeRenderer() {
    }

    public record Size(int width, int height) {
    }

    public record SlotHit(int x, int y, int width, int height, ItemStack stack) {
    }

    public static synchronized void registerProvider(RecipeRenderProvider provider) {
        if (provider != null) {
            List<RecipeRenderProvider> updated = new ArrayList<>(providers);
            updated.add(provider);
            updated.sort(Comparator.comparingInt(RecipeRenderProvider::priority).reversed());
            providers = List.copyOf(updated);
            ExternalContent.invalidate();
        }
    }

    public static Optional<ClientRecipeProbe.RecipePreview> lookup(String recipeId) {
        ResourceLocation rl = ResourceLocation.tryParse(recipeId);
        if (rl == null) {
            return Optional.empty();
        }
        return ClientRecipeProbe.lookup(rl);
    }

    public static ItemStack resolveItemStack(String itemId, int count) {
        return resolveItemStack(itemId, count, null);
    }

    /**
     * Resolves an ItemStack by registry ID and optional 1.21.1 SNBT Data Components string
     * (e.g. "[damage=900,enchantments={levels:{\"minecraft:sharpness\":5}}]" or without outer brackets).
     */
    public static ItemStack resolveItemStack(String itemId, int count, String componentsSpec) {
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) {
            return ItemStack.EMPTY;
        }
        Optional<Item> itemOpt = BuiltInRegistries.ITEM.getOptional(rl);
        if (itemOpt.isEmpty() || itemOpt.get() == Items.AIR) {
            return ItemStack.EMPTY;
        }
        int safeCount = Math.max(1, count);
        if (componentsSpec == null || componentsSpec.isBlank()) {
            return new ItemStack(itemOpt.get(), safeCount);
        }

        String normalized = normalizeComponentsSpec(componentsSpec);
        String cacheKey = rl + "|" + safeCount + "|" + normalized;
        ItemStack cached = COMPONENT_ITEM_CACHE.get(cacheKey);
        if (cached != null) {
            return cached.copy();
        }

        ItemStack parsed = parseItemWithComponents(rl.toString(), safeCount, normalized)
                .orElseGet(() -> new ItemStack(itemOpt.get(), safeCount));
        if (COMPONENT_ITEM_CACHE.size() >= MAX_COMPONENT_CACHE) {
            COMPONENT_ITEM_CACHE.clear();
        }
        COMPONENT_ITEM_CACHE.put(cacheKey, parsed.copy());
        return parsed;
    }

    private static String normalizeComponentsSpec(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            return trimmed;
        }
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return "[" + trimmed.substring(1, trimmed.length() - 1).trim() + "]";
        }
        return "[" + trimmed + "]";
    }

    private static Optional<ItemStack> parseItemWithComponents(String itemId, int count, String bracketedComponents) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return Optional.empty();
        }
        try {
            ItemParser parser = new ItemParser(mc.level.registryAccess());
            ItemParser.ItemResult result = parser.parse(new StringReader(itemId + bracketedComponents));
            return Optional.of(new ItemStack(result.item(), count, result.components()));
        } catch (Exception ex) {
            McmcMod.LOGGER.warn("Invalid Markup <Item> components '{}' for {}: {}", bracketedComponents, itemId, ex.getMessage());
            return Optional.empty();
        }
    }

    public static boolean isRegisteredItem(String itemId) {
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null) {
            return false;
        }
        Optional<Item> itemOpt = BuiltInRegistries.ITEM.getOptional(rl);
        return itemOpt.isPresent() && itemOpt.get() != Items.AIR;
    }

    public static Size measure(String recipeId, float scale) {
        for (RecipeRenderProvider provider : providers) {
            Optional<Size> measured = provider.measure(recipeId, scale);
            if (measured.isPresent()) {
                return measured.get();
            }
        }
        return new Size(
                Math.max(24, Math.round(MISSING_BASE_WIDTH * scale)),
                Math.max(12, Math.round(MISSING_BASE_HEIGHT * scale))
        );
    }

    static Optional<ExternalContent> prepare(String recipeId, float scale, int maxWidth) {
        for (RecipeRenderProvider provider : providers) {
            Optional<Size> measured = provider.measure(recipeId, scale);
            if (measured.isEmpty()) {
                continue;
            }
            Size size = measured.get();
            float fittedScale = scale;
            if (size.width() > maxWidth) {
                fittedScale = scale * maxWidth / size.width();
                measured = provider.measure(recipeId, fittedScale);
                if (measured.isEmpty() || measured.get().width() > maxWidth) {
                    continue;
                }
                size = measured.get();
            }
            float drawScale = fittedScale;
            return Optional.of(new ExternalContent(size.width(), size.height(), (graphics, font, theme, x, y, hits) ->
                    provider.render(graphics, font, theme, recipeId, x, y, drawScale, hits)));
        }
        return Optional.empty();
    }

    public static void render(
            GuiGraphics graphics,
            Font font,
            DocumentTheme theme,
            String recipeId,
            int x,
            int y,
            float scale,
            List<SlotHit> outSlotHits
    ) {
        for (RecipeRenderProvider provider : providers) {
            if (provider.render(graphics, font, theme, recipeId, x, y, scale, outSlotHits)) {
                return;
            }
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1.0f);
        drawVanillaSlot(graphics, theme, 0, 0, MISSING_BASE_WIDTH, MISSING_BASE_HEIGHT);
        graphics.drawString(font, "Recipe? " + recipeId, 4, 5, 0xFFCC4444, false);
        graphics.pose().popPose();
    }

    public static void drawVanillaSlot(GuiGraphics graphics, DocumentTheme theme, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, theme.slotBg());
        graphics.fill(x, y, x + w - 1, y + 1, theme.slotBorderDark());
        graphics.fill(x, y, x + 1, y + h - 1, theme.slotBorderDark());
        graphics.fill(x + 1, y + h - 1, x + w, y + h, theme.slotBorderLight());
        graphics.fill(x + w - 1, y + 1, x + w, y + h, theme.slotBorderLight());
    }

    private static final class VanillaRecipeRenderProvider implements RecipeRenderProvider {
        @Override
        public int priority() {
            return 0;
        }

        @Override
        public Optional<Size> measure(String recipeId, float scale) {
            Optional<ClientRecipeProbe.RecipePreview> opt = lookup(recipeId);
            if (opt.isEmpty()) {
                return Optional.empty();
            }
            ClientRecipeProbe.RecipePreview preview = opt.get();
            if ("smelting".equals(preview.kind())) {
                return Optional.of(new Size(Math.round(SMELTING_BASE_WIDTH * scale), Math.round(SMELTING_BASE_HEIGHT * scale)));
            }
            if ("crafting_shaped".equals(preview.kind()) || "crafting_shapeless".equals(preview.kind())) {
                return Optional.of(new Size(Math.round(CRAFTING_BASE_WIDTH * scale), Math.round(CRAFTING_BASE_HEIGHT * scale)));
            }
            return Optional.empty();
        }

        @Override
        public boolean render(
                GuiGraphics graphics,
                Font font,
                DocumentTheme theme,
                String recipeId,
                int x,
                int y,
                float scale,
                List<SlotHit> outSlotHits
        ) {
            Optional<ClientRecipeProbe.RecipePreview> opt = lookup(recipeId);
            if (opt.isEmpty()) {
                return false;
            }
            ClientRecipeProbe.RecipePreview preview = opt.get();
            boolean isSmelting = "smelting".equals(preview.kind());
            boolean isCrafting = "crafting_shaped".equals(preview.kind()) || "crafting_shapeless".equals(preview.kind());
            if (!isSmelting && !isCrafting) {
                return false;
            }

            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            graphics.pose().scale(scale, scale, 1.0f);
            if (isSmelting) {
                renderSmelting(graphics, font, theme, preview, x, y, scale, outSlotHits);
            } else {
                renderCrafting3x3(graphics, font, theme, preview, x, y, scale, outSlotHits);
            }
            graphics.pose().popPose();
            return true;
        }
    }

    private static void renderCrafting3x3(
            GuiGraphics graphics,
            Font font,
            DocumentTheme theme,
            ClientRecipeProbe.RecipePreview preview,
            int originX,
            int originY,
            float scale,
            List<SlotHit> outSlotHits
    ) {
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < 9; i++) {
            grid[i] = ItemStack.EMPTY;
        }

        List<ItemStack> inputs = preview.sampleInputs();
        if ("crafting_shaped".equals(preview.kind()) && preview.gridWidth() > 0 && preview.gridHeight() > 0) {
            int w = Math.min(3, preview.gridWidth());
            int h = Math.min(3, preview.gridHeight());
            for (int row = 0; row < h; row++) {
                for (int col = 0; col < w; col++) {
                    int srcIdx = row * preview.gridWidth() + col;
                    if (srcIdx < inputs.size()) {
                        grid[row * 3 + col] = inputs.get(srcIdx);
                    }
                }
            }
        } else {
            for (int i = 0; i < Math.min(9, inputs.size()); i++) {
                grid[i] = inputs.get(i);
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int sx = col * 18;
                int sy = row * 18;
                drawVanillaSlot(graphics, theme, sx, sy, 18, 18);
                ItemStack stack = grid[row * 3 + col];
                if (!stack.isEmpty()) {
                    graphics.renderItem(stack, sx + 1, sy + 1);
                    graphics.renderItemDecorations(font, stack, sx + 1, sy + 1);
                    recordHit(outSlotHits, originX, originY, sx, sy, 18, 18, scale, stack);
                }
            }
        }

        // Pixel arrow pointing to output
        drawPixelArrow(graphics, 58, 22, theme);

        // Output slot (vanilla larger 24x24 result slot)
        int outX = 78;
        int outY = 15;
        drawVanillaSlot(graphics, theme, outX, outY, 24, 24);
        ItemStack result = preview.result();
        if (!result.isEmpty()) {
            graphics.renderItem(result, outX + 4, outY + 4);
            graphics.renderItemDecorations(font, result, outX + 4, outY + 4);
            recordHit(outSlotHits, originX, originY, outX, outY, 24, 24, scale, result);
        }
    }

    private static void renderSmelting(
            GuiGraphics graphics,
            Font font,
            DocumentTheme theme,
            ClientRecipeProbe.RecipePreview preview,
            int originX,
            int originY,
            float scale,
            List<SlotHit> outSlotHits
    ) {
        // Input slot
        drawVanillaSlot(graphics, theme, 0, 0, 18, 18);
        ItemStack input = preview.sampleInputs().isEmpty() ? ItemStack.EMPTY : preview.sampleInputs().getFirst();
        if (!input.isEmpty()) {
            graphics.renderItem(input, 1, 1);
            graphics.renderItemDecorations(font, input, 1, 1);
            recordHit(outSlotHits, originX, originY, 0, 0, 18, 18, scale, input);
        }

        // Crisp pixel furnace flame below input
        drawPixelFlame(graphics, 2, 22);

        // Arrow
        drawPixelArrow(graphics, 24, 14, theme);

        // Output slot
        int outX = 44;
        int outY = 7;
        drawVanillaSlot(graphics, theme, outX, outY, 24, 24);
        ItemStack result = preview.result();
        if (!result.isEmpty()) {
            graphics.renderItem(result, outX + 4, outY + 4);
            graphics.renderItemDecorations(font, result, outX + 4, outY + 4);
            recordHit(outSlotHits, originX, originY, outX, outY, 24, 24, scale, result);
        }
    }

    private static void drawPixelArrow(GuiGraphics graphics, int x, int y, DocumentTheme theme) {
        int col = theme.textDropShadow() ? 0xFFAAB4C4 : 0xFF555555;
        graphics.fill(x, y + 4, x + 11, y + 7, col);
        graphics.fill(x + 9, y + 1, x + 11, y + 10, col);
        graphics.fill(x + 11, y + 2, x + 13, y + 9, col);
        graphics.fill(x + 13, y + 3, x + 14, y + 8, col);
        graphics.fill(x + 14, y + 4, x + 15, y + 7, col);
        graphics.fill(x + 15, y + 5, x + 16, y + 6, col);
    }

    private static void drawPixelFlame(GuiGraphics graphics, int x, int y) {
        int outer = 0xFFE65C1C;
        int mid = 0xFFF5A623;
        int core = 0xFFFFE77A;
        graphics.fill(x + 5, y + 1, x + 7, y + 3, outer);
        graphics.fill(x + 9, y + 2, x + 11, y + 4, outer);
        graphics.fill(x + 3, y + 4, x + 11, y + 12, outer);
        graphics.fill(x + 2, y + 6, x + 12, y + 11, outer);
        graphics.fill(x + 4, y + 5, x + 10, y + 11, mid);
        graphics.fill(x + 5, y + 3, x + 7, y + 6, mid);
        graphics.fill(x + 5, y + 7, x + 9, y + 11, core);
        graphics.fill(x + 6, y + 6, x + 8, y + 9, core);
    }

    private static void recordHit(
            List<SlotHit> outSlotHits,
            int originX,
            int originY,
            int localX,
            int localY,
            int localW,
            int localH,
            float scale,
            ItemStack stack
    ) {
        if (outSlotHits == null) {
            return;
        }
        int sx = originX + Math.round(localX * scale);
        int sy = originY + Math.round(localY * scale);
        int sw = Math.max(1, Math.round(localW * scale));
        int sh = Math.max(1, Math.round(localH * scale));
        outSlotHits.add(new SlotHit(sx, sy, sw, sh, stack));
    }

    public static Font clientFont() {
        return Minecraft.getInstance().font;
    }
}
