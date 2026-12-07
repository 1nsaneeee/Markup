package io.github._1nsaneeee.mcmc.integration.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import io.github._1nsaneeee.mcmc.McmcMod;
import io.github._1nsaneeee.mcmc.interaction.ItemInteractionHandler;
import io.github._1nsaneeee.mcmc.render.RecipeRenderer;
import io.github._1nsaneeee.mcmc.render.ExternalContent;
import net.minecraft.client.Minecraft;

@EmiEntrypoint
public final class McmcEmiPlugin implements EmiPlugin {
    private static boolean registered;

    @Override
    public void register(EmiRegistry registry) {
        // EMI registers plugins on its reload worker; the renderer registry is used on the client thread.
        Minecraft.getInstance().execute(() -> {
            if (!registered) {
                RecipeRenderer.registerProvider(new EmiRecipeRenderProvider());
                ItemInteractionHandler.register(new EmiItemInteractionHandler());
                registered = true;
                McmcMod.LOGGER.info("Markup EMI integration active (R/U/Favorite + EMI recipe renderer enabled).");
            }
            ExternalContent.invalidate();
        });
    }
}
