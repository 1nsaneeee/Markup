package io.github._1nsaneeee.mcmc.render;

import io.github._1nsaneeee.mcmc.theme.DocumentTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.Optional;

/**
 * Pluggable recipe rendering backend.
 * Core registers the lightweight vanilla crafting/smelting provider;
 * optional JEI/EMI integrations can register higher-priority providers to render any modded machine recipe.
 */
public interface RecipeRenderProvider {
    int priority();

    Optional<RecipeRenderer.Size> measure(String recipeId, float scale);

    boolean render(
            GuiGraphicsExtractor graphics,
            Font font,
            DocumentTheme theme,
            String recipeId,
            int x,
            int y,
            float scale,
            List<RecipeRenderer.SlotHit> outSlotHits
    );
}
