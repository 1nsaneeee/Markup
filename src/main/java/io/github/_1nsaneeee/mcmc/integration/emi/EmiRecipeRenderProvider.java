package io.github._1nsaneeee.mcmc.integration.emi;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.api.widget.WidgetHolder;
import io.github._1nsaneeee.mcmc.render.RecipeRenderProvider;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class EmiRecipeRenderProvider implements RecipeRenderProvider {
    private static final int CARD_PADDING = 4;

    @Override
    public int priority() {
        return 110;
    }

    @Override
    public Optional<RecipeRenderer.Size> measure(String recipeId, float scale) {
        return Optional.ofNullable(resolveRecipe(recipeId)).map(recipe -> cardSize(recipe, scale));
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
            List<RecipeRenderer.SlotHit> outSlotHits
    ) {
        EmiRecipe recipe = resolveRecipe(recipeId);
        if (recipe == null) {
            return false;
        }

        ListWidgetHolder holder = new ListWidgetHolder(recipe.getDisplayWidth(), recipe.getDisplayHeight());
        recipe.addWidgets(holder);
        RecipeRenderer.Size size = cardSize(recipe, scale);
        drawEmiPanelBackground(graphics, x, y, size.width(), size.height());

        int widgetX = x + CARD_PADDING;
        int widgetY = y + CARD_PADDING;
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(widgetX, widgetY, 0);
            graphics.pose().scale(scale, scale, 1.0F);
            for (Widget widget : holder.widgets) {
                widget.render(graphics, -10000, -10000, partialTick);
                if (outSlotHits != null && widget instanceof SlotWidget slot) {
                    addSlotHit(outSlotHits, slot, widgetX, widgetY, scale);
                }
            }
        } finally {
            graphics.pose().popPose();
        }
        return true;
    }

    private static EmiRecipe resolveRecipe(String recipeId) {
        if (recipeId == null || recipeId.isBlank()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(recipeId.trim());
        EmiRecipeManager manager = EmiApi.getRecipeManager();
        return id == null || manager == null ? null : manager.getRecipe(id);
    }

    private static void drawEmiPanelBackground(GuiGraphics graphics, int x, int y, int w, int h) {
        // Match EMI's native vanilla light-stone recipe panel (#C6C6C6) so baked EMI widgets
        // (arrows, flame gauges, slot frames) blend seamlessly in both light and dark themes.
        graphics.fill(x, y, x + w, y + h, 0xFF373737);
        if (w > 2 && h > 2) {
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
            graphics.fill(x + 1, y + 1, x + w - 2, y + 2, 0xFFFFFFFF);
            graphics.fill(x + 1, y + 1, x + 2, y + h - 2, 0xFFFFFFFF);
            graphics.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0xFF555555);
            graphics.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, 0xFF555555);
        }
    }

    private static RecipeRenderer.Size cardSize(EmiRecipe recipe, float scale) {
        return new RecipeRenderer.Size(
                Math.round(recipe.getDisplayWidth() * scale) + 2 * CARD_PADDING,
                Math.round(recipe.getDisplayHeight() * scale) + 2 * CARD_PADDING
        );
    }

    private static void addSlotHit(
            List<RecipeRenderer.SlotHit> outSlotHits, SlotWidget slot, int x, int y, float scale
    ) {
        for (EmiStack emiStack : slot.getStack().getEmiStacks()) {
            ItemStack stack = emiStack.getItemStack();
            if (!stack.isEmpty()) {
                Bounds bounds = slot.getBounds();
                int left = Math.round(bounds.x() * scale);
                int top = Math.round(bounds.y() * scale);
                int right = Math.round((bounds.x() + bounds.width()) * scale);
                int bottom = Math.round((bounds.y() + bounds.height()) * scale);
                outSlotHits.add(new RecipeRenderer.SlotHit(
                        x + left, y + top, Math.max(1, right - left), Math.max(1, bottom - top), stack.copy()
                ));
                return;
            }
        }
    }

    private static final class ListWidgetHolder implements WidgetHolder {
        private final int width;
        private final int height;
        private final List<Widget> widgets = new ArrayList<>();

        private ListWidgetHolder(int width, int height) {
            this.width = width;
            this.height = height;
        }

        @Override
        public int getWidth() {
            return this.width;
        }

        @Override
        public int getHeight() {
            return this.height;
        }

        @Override
        public <T extends Widget> T add(T widget) {
            this.widgets.add(widget);
            return widget;
        }
    }
}
